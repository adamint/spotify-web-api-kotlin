// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.auth.pkce

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.addCallback
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.adamratzman.spotify.R
import com.adamratzman.spotify.SpotifyApiOptions
import com.adamratzman.spotify.SpotifyClientApi
import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.SpotifyUserAuthorization
import com.adamratzman.spotify.auth.SpotifyDefaultCredentialStore
import com.adamratzman.spotify.auth.getDefaultCredentialStore
import com.adamratzman.spotify.getSpotifyAuthorizationState
import com.adamratzman.spotify.getSpotifyPkceAuthorizationUrl
import com.adamratzman.spotify.getSpotifyPkceCodeChallenge
import com.adamratzman.spotify.getSpotifyPkceCodeVerifier
import com.adamratzman.spotify.spotifyClientPkceApi
import com.spotify.sdk.android.auth.AuthorizationResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * This class hooks into spotify-web-api-kotlin to provide PKCE authorization for Android application. Paired with [SpotifyDefaultCredentialStore] to easily store credentials.
 * To use, you must extend this class and follow the instructions in the spotify-web-api-kotlin README.
 *
 * Back during the callback exchange finishes the activity without reporting success or failure.
 *
 * @property state The state to use to verify the login request. Use a unique value for each login.
 * @property clientId Your application's Spotify client id.
 * @property redirectUri Your application's Spotify redirect id - NOTE that this should be an android scheme (such as spotifyapp://authback)
 * and that this must be registered in your manifest.
 * @property scopes the scopes that you are going to request from the user here.
 * @property pkceCodeVerifier The code verifier generated that the client will be authenticated with (using its code challenge).
 * Must be between 43-128 alphanumeric characters
 * @property options Provide if you would like to customize the returned [SpotifyClientApi].
 */
@RequiresApi(Build.VERSION_CODES.M)
public abstract class AbstractSpotifyPkceLoginActivity : AppCompatActivity() {
    public abstract val clientId: String
    public abstract val redirectUri: String
    public abstract val scopes: List<SpotifyScope>
    public open val pkceCodeVerifier: String = getSpotifyPkceCodeVerifier()
    public open val state: String = getSpotifyAuthorizationState()
    public open val options: ((SpotifyApiOptions).() -> Unit)? = null

    /**
     * Custom logic to invoke when loading begins ([isLoading] is true) or ends ([isLoading] is false).
     * You can update the view here.
     */
    public open fun setLoadingContent(isLoading: Boolean): () -> Unit = {}

    private lateinit var credentialStore: SpotifyDefaultCredentialStore
    private val exchange by lazy { ViewModelProvider(this)[PkceExchangeViewModel::class.java] }
    private var restoredExchange = false

    /**
     * Get the code challenge for the [pkceCodeVerifier] that will be used to confirm token identity.
     */
    public fun getPkceCodeChallenge(): String = getSpotifyPkceCodeChallenge(pkceCodeVerifier)

    /**
     * Get the authorization url that the client will be redirected to during PKCE authorization.
     */
    public fun getAuthorizationUrl(): Uri = getAuthorizationUrl(pkceCodeVerifier, state)

    private fun getAuthorizationUrl(
        verifier: String,
        loginState: String,
    ): Uri =
        getSpotifyPkceAuthorizationUrl(
            *scopes.toTypedArray(),
            clientId = clientId,
            redirectUri = redirectUri,
            codeChallenge = getSpotifyPkceCodeChallenge(verifier),
            state = loginState,
        ).let { Uri.parse(it) }

    /**
     * The callback that will be executed after successful PKCE authorization.
     *
     * @param api The built [SpotifyClientApi] corresponding to the retrieved token from PKCE auth.
     */
    public abstract fun onSuccess(api: SpotifyClientApi)

    /**
     * The callback that will be executed after unsuccessful PKCE authorization.
     *
     * @param exception The root cause of the auth failure.
     */
    public abstract fun onFailure(exception: Exception)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.spotify_pkce_auth_layout)

        credentialStore = application.getDefaultCredentialStore(clientId, redirectUri)
        restoredExchange = savedInstanceState?.getBoolean("spotifyPkceExchangeStarted") == true

        if (!restoredExchange && !intent.isSpotifyPkceAuthIntent(redirectUri)) {
            val verifier = pkceCodeVerifier
            val loginState = state
            val authorizationIntent = Intent(Intent.ACTION_VIEW, getAuthorizationUrl(verifier, loginState))
            credentialStore.saveSpotifyPkceAttempt(verifier, loginState)
            startActivity(authorizationIntent)
            finish()
            return
        }

        onBackPressedDispatcher.addCallback(this) { finish() }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                exchange.state.collect { state ->
                    if (!canDeliverResult()) return@collect
                    when (state) {
                        PkceExchangeViewModel.State.Running -> setLoadingContent(true)
                        is PkceExchangeViewModel.State.Finished -> exchange.takeResult()?.let(::deliverResult)
                        PkceExchangeViewModel.State.Idle, PkceExchangeViewModel.State.Delivered -> Unit
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (isFinishing || (!restoredExchange && !intent.isSpotifyPkceAuthIntent(redirectUri))) return
        if (exchange.state.value != PkceExchangeViewModel.State.Idle) return

        val action: suspend () -> SpotifyClientApi =
            try {
                check(!restoredExchange) { "Spotify login was interrupted. Start Spotify login again." }
                prepareExchange(AuthorizationResponse.fromUri(intent.data))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                { throw exception }
            }
        exchange.start(action)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.isSpotifyPkceAuthIntent(redirectUri)) setIntent(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val exchangeStarted = restoredExchange || exchange.state.value != PkceExchangeViewModel.State.Idle
        outState.putBoolean("spotifyPkceExchangeStarted", exchangeStarted)
    }

    private fun prepareExchange(response: AuthorizationResponse): suspend () -> SpotifyClientApi {
        check(response.type == AuthorizationResponse.Type.CODE) {
            "Received response type ${response.type} which is not code."
        }
        val code = response.code
        check(!code.isNullOrBlank()) { "Authorization code was null or blank." }
        val callbackState = response.state
        val store = credentialStore
        val authorization = SpotifyUserAuthorization(authorizationCode = code)
        val builder = spotifyClientPkceApi(clientId, redirectUri, authorization, options ?: {})
        return {
            val verifier = withContext(Dispatchers.IO) { store.consumeSpotifyPkceCodeVerifier(callbackState) }
            authorization.pkceCodeVerifier =
                checkNotNull(verifier) {
                    "No pending Spotify PKCE verifier matched the callback state. Start Spotify login again."
                }
            builder.build().also { require(it.token.accessToken.isNotBlank()) { "API token was blank" } }
        }
    }

    private fun canDeliverResult(): Boolean = !isFinishing && !isDestroyed && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)

    private fun deliverResult(result: Result<SpotifyClientApi>) {
        try {
            setLoadingContent(false)
            if (!canDeliverResult()) return
            val outcome =
                result.mapCatching { api ->
                    credentialStore.spotifyToken = api.token
                    api
                }
            outcome.fold(::onSuccess) { exception ->
                if (exception is Exception && exception !is CancellationException) {
                    onFailure(exception)
                } else {
                    throw exception
                }
            }
        } finally {
            finish()
        }
    }
}
