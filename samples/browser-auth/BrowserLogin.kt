// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
import com.adamratzman.spotify.SpotifyApiOptions
import com.adamratzman.spotify.SpotifyClientApi
import com.adamratzman.spotify.SpotifyException
import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.getSpotifyAuthorizationState
import com.adamratzman.spotify.getSpotifyPkceAuthorizationUrl
import com.adamratzman.spotify.getSpotifyPkceCodeChallenge
import com.adamratzman.spotify.getSpotifyPkceCodeVerifier
import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.http.HttpRequestMethod
import com.adamratzman.spotify.models.AuthenticationError
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.spotifyClientPkceApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlin.time.Instant

private const val REDIRECT_URI = "http://127.0.0.1:8765/callback"
private const val CLIENT_ID = "spotify-sample.client-id"
private const val STATE = "spotify-sample.state"
private const val VERIFIER = "spotify-sample.verifier"
private const val LIVE_TOKEN = "spotify-sample.live-token"
private const val FIXTURE_TOKEN = "spotify-sample.fixture-token"
private const val FIXTURE_SIGNED_OUT = "spotify-sample.fixture-signed-out"
private val json = Json { ignoreUnknownKeys = true }
private val scopes =
    arrayOf(
        SpotifyScope.UserLibraryRead,
        SpotifyScope.UserTopRead,
        SpotifyScope.PlaylistReadPrivate,
        SpotifyScope.UserReadPlaybackState,
        SpotifyScope.UserModifyPlaybackState,
        SpotifyScope.UserReadCurrentlyPlaying,
    )

internal interface LoginBrowser {
    val origin: String
    val isCallback: Boolean

    // Missing parameters are null; repeated parameters are treated as empty.
    fun query(name: String): String?

    fun read(key: String): String?

    fun store(
        key: String,
        value: String?,
    )

    fun navigate(url: String)

    fun clearCallbackUrl()

    fun mount(html: String)

    fun onClick(
        id: String,
        action: () -> Unit,
    )

    fun input(id: String): String

    fun text(
        id: String,
        message: String,
    )

    fun visible(
        id: String,
        visible: Boolean,
    )

    fun disabled(
        id: String,
        disabled: Boolean,
    )

    fun appendItem(
        id: String,
        text: String,
    )

    fun image(
        id: String,
        url: String?,
    )
}

internal sealed interface LoginCallback {
    data class Code(
        val value: String,
    ) : LoginCallback

    data class Error(
        val message: String,
    ) : LoginCallback

    data object StateMismatch : LoginCallback
}

internal fun parseLoginCallback(
    expectedState: String?,
    query: (String) -> String?,
): LoginCallback {
    if (expectedState.isNullOrBlank() || query("state") != expectedState) {
        return LoginCallback.StateMismatch
    }
    val code = query("code")
    val error = query("error")
    return when {
        error == "access_denied" && code == null -> LoginCallback.Error("Spotify sign-in was cancelled.")
        !error.isNullOrBlank() && code == null -> LoginCallback.Error("Spotify sign-in did not complete.")
        error == null && !code.isNullOrBlank() -> LoginCallback.Code(code)
        else -> LoginCallback.Error("Spotify sign-in failed: invalid callback. Sign in again.")
    }
}

internal class BrowserLogin(
    private val browser: LoginBrowser,
    private val scope: CoroutineScope,
) {
    private val storedClientId = browser.read(CLIENT_ID)
    private val clientId =
        if (browser.isCallback) {
            storedClientId
        } else {
            browser.query("clientId")?.trim()?.takeIf { it.isNotEmpty() } ?: storedClientId
        }
    private val fixture = clientId == null && !browser.isCallback
    private val tokenKey = if (fixture) FIXTURE_TOKEN else LIVE_TOKEN
    private var session: Job? = null

    fun start() {
        browser.mount(dashboardHtml)
        browser.visible("fixture-mode", fixture)
        browser.onClick("spotify-sign-in", ::signIn)
        browser.onClick("spotify-sign-out") { signedOut("Signed out.") }
        browser.onClick("retry-fixture") { startSession() }
        if (browser.isCallback) {
            val callback = parseLoginCallback(browser.read(STATE), browser::query)
            browser.clearCallbackUrl()
            when (callback) {
                LoginCallback.StateMismatch -> {
                    showCallbackError("Spotify sign-in failed: state mismatch.")
                }

                is LoginCallback.Error -> {
                    clearPending()
                    showCallbackError(callback.message)
                }

                is LoginCallback.Code -> {
                    val verifier = browser.read(VERIFIER)
                    clearPending()
                    if (storedClientId.isNullOrBlank() || verifier.isNullOrBlank()) {
                        showCallbackError("Spotify sign-in failed: no pending sign-in. Sign in again.")
                    } else {
                        startSession(callback.value, verifier)
                    }
                }
            }
        } else if ((fixture && browser.read(FIXTURE_SIGNED_OUT) == null) ||
            (!fixture && clientId == storedClientId && browser.read(LIVE_TOKEN) != null)
        ) {
            startSession()
        } else {
            showSignedOut("Not signed in.")
        }
    }

    private fun clearPending() {
        browser.store(STATE, null)
        browser.store(VERIFIER, null)
    }

    private fun showCallbackError(message: String) {
        if (storedClientId != null && browser.read(LIVE_TOKEN) != null) {
            startSession(callbackError = message)
        } else {
            showSignedOut(message)
        }
    }

    private fun showSignedOut(message: String) {
        browser.text("spotify-login-status", message)
        browser.visible("dashboard", false)
        browser.visible("spotify-sign-out", false)
        browser.visible("spotify-sign-in", true)
        browser.visible("retry-fixture", fixture)
    }

    private fun signedOut(message: String) {
        session?.cancel()
        clearPending()
        browser.store(tokenKey, null)
        // Remove the pre-refresh sample's token format when signing out.
        if (fixture) {
            browser.store(FIXTURE_SIGNED_OUT, "true")
        } else {
            browser.store("spotify-sample.access-token", null)
            browser.store("spotify-sample.expires-at", null)
        }
        showSignedOut(message)
    }

    private fun signIn() {
        if (clientId == null) {
            browser.text("spotify-login-status", "Open this page with ?clientId=YOUR_CLIENT_ID to sign in.")
            return
        }
        if ("${browser.origin}/callback" != REDIRECT_URI) {
            browser.text("spotify-login-status", "Open http://127.0.0.1:8765 to sign in.")
            return
        }
        try {
            val verifier = getSpotifyPkceCodeVerifier()
            val state = getSpotifyAuthorizationState()
            val url =
                getSpotifyPkceAuthorizationUrl(
                    *scopes,
                    clientId = clientId,
                    redirectUri = REDIRECT_URI,
                    codeChallenge = getSpotifyPkceCodeChallenge(verifier),
                    state = state,
                )
            browser.store(LIVE_TOKEN, null)
            browser.store(CLIENT_ID, clientId)
            browser.store(STATE, state)
            browser.store(VERIFIER, verifier)
            browser.visible("spotify-sign-in", false)
            browser.text("spotify-login-status", "Opening Spotify…")
            browser.navigate(url)
        } catch (_: Exception) {
            signedOut("Could not start Spotify sign-in. Try again.")
        }
    }

    private fun save(token: Token) {
        browser.store(tokenKey, json.encodeToString(token))
        showExpiry(token)
    }

    private fun showExpiry(token: Token) {
        val expiry = token.expiresAtOrNull?.let(Instant::fromEpochMilliseconds)?.toString() ?: "unknown"
        browser.text("token-expiry", "Token expires: $expiry")
    }

    private suspend fun connect(
        code: String?,
        verifier: String?,
    ): SpotifyClientApi {
        val configure: SpotifyApiOptions.() -> Unit = {
            useCache = false
            requestTimeoutMillis = 15_000
            onTokenRefresh = { save(it.token) }
            if (fixture) {
                proxyBaseUrl = "${browser.origin}/v1"
                refreshTokenProducer = { refreshFixtureToken(it.token.refreshToken) }
            }
        }
        if (code != null && verifier != null) {
            return spotifyClientPkceApi(storedClientId, REDIRECT_URI, code, verifier, configure).build()
        }
        val token =
            browser.read(tokenKey)?.let { json.decodeFromString<Token>(it) }
                ?: if (fixture) {
                    Token.from("offline-sample-token", "fixture-refresh", scopes.toList(), 3600)
                } else {
                    error("No Spotify session")
                }
        return spotifyClientPkceApi(clientId ?: "offline-sample", REDIRECT_URI, token, configure).build()
    }

    private suspend fun refreshFixtureToken(grant: String?): Token {
        require(grant == "fixture-refresh" || grant == "fixture-invalid-grant") { "Unknown fixture grant" }
        val response =
            HttpRequest(
                "${browser.origin}/fixture/token",
                HttpRequestMethod.POST,
                mapOf("grant_type" to "refresh_token", "refresh_token" to grant),
                null,
                "application/x-www-form-urlencoded",
            ).execute()
        if (response.responseCode !in 200..299) {
            throw SpotifyException.BadRequestException(
                json.decodeFromString<AuthenticationError>(response.body),
                response.responseCode,
            )
        }
        return json.decodeFromString<Token>(response.body)
    }

    private fun startSession(
        code: String? = null,
        verifier: String? = null,
        callbackError: String? = null,
    ) {
        session?.cancel()
        if (fixture) browser.store(FIXTURE_SIGNED_OUT, null)
        browser.visible("retry-fixture", false)
        browser.visible("spotify-sign-in", fixture)
        browser.visible("spotify-sign-out", true)
        browser.text("spotify-login-status", callbackError ?: "Loading Spotify account…")
        session =
            scope.launch {
                try {
                    val api = connect(code, verifier)
                    if (fixture || code != null) save(api.token) else showExpiry(api.token)
                    browser.text("spotify-login-status", callbackError ?: if (fixture) "Fixture session" else "Signed in.")
                    browser.visible("dashboard", true)
                    BrowserDashboard(browser, api, this, ::signedOut).start()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    signedOut("Could not sign in. Try again.")
                }
            }
    }
}
