import com.adamratzman.spotify.SpotifyClientApi
import com.adamratzman.spotify.SpotifyException
import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.getSpotifyPkceAuthorizationUrl
import com.adamratzman.spotify.getSpotifyPkceCodeChallenge
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.spotifyClientPkceApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Clock

private const val REDIRECT_URI = "http://127.0.0.1:8765/callback"
private const val CLIENT_ID = "spotify-sample.client-id"
private const val STATE = "spotify-sample.state"
private const val VERIFIER = "spotify-sample.verifier"
private const val ACCESS_TOKEN = "spotify-sample.access-token"
private const val EXPIRES_AT = "spotify-sample.expires-at"

internal interface LoginBrowser {
    val origin: String
    val isCallback: Boolean
    // Missing parameters are null; repeated parameters are treated as empty.
    fun query(name: String): String?
    fun read(key: String): String?
    fun store(key: String, value: String?)
    fun randomHex(): String
    fun navigate(url: String)
    fun clearCallbackUrl()
    fun mount(html: String, signIn: () -> Unit, signOut: () -> Unit)
    fun render(message: String, canSignIn: Boolean, canSignOut: Boolean)
}

internal sealed interface LoginCallback {
    data class Code(val value: String) : LoginCallback
    data class Error(val message: String) : LoginCallback
}

internal fun parseLoginCallback(
    expectedState: String?,
    query: (String) -> String?
): LoginCallback {
    if (expectedState.isNullOrBlank() || query("state") != expectedState) {
        return LoginCallback.Error("Spotify sign-in failed: state mismatch. Sign in again.")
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

internal fun setupBrowserLogin(browser: LoginBrowser, scope: CoroutineScope) {
    var session: Job? = null
    fun clearPending() {
        browser.store(STATE, null)
        browser.store(VERIFIER, null)
    }
    fun signedOut(message: String) {
        browser.store(ACCESS_TOKEN, null)
        browser.store(EXPIRES_AT, null)
        browser.render(message, canSignIn = true, canSignOut = false)
    }
    fun showAccount(load: suspend () -> SpotifyClientApi) {
        browser.render("Loading Spotify account…", canSignIn = false, canSignOut = true)
        session = scope.launch {
            try {
                val api = load()
                val profile = api.users.getClientProfile()
                val name = profile.displayName ?: profile.id
                val tracks = api.library.getSavedTracks(limit = 20).items
                val trackList = tracks.joinToString("\n") { it.track.name }
                browser.render(
                    "Signed in as $name\n${if (trackList.isEmpty()) "No saved tracks." else "Saved tracks:\n$trackList"}",
                    canSignIn = false,
                    canSignOut = true
                )
                val expiresAt = checkNotNull(api.token.expiresAtOrNull)
                delay((expiresAt - Clock.System.now().toEpochMilliseconds()).coerceAtLeast(0L))
                signedOut("Spotify session expired. Sign in again.")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: SpotifyException.ReAuthenticationNeededException) {
                signedOut("Spotify session expired. Sign in again.")
            } catch (error: SpotifyException.BadRequestException) {
                if (error.statusCode == 401) {
                    signedOut("Spotify session expired or was rejected. Sign in again.")
                } else {
                    signedOut("Could not load your Spotify account${error.statusCode?.let { " (HTTP $it)" }.orEmpty()}.")
                }
            } catch (_: Exception) {
                signedOut("Could not sign in or load your Spotify account. Try signing in again.")
            }
        }
    }
    browser.mount(
        """
        <section aria-labelledby="spotify-account">
            <h2 id="spotify-account">Spotify account</h2>
            <button id="spotify-sign-in" type="button">Sign in with Spotify</button>
            <button id="spotify-sign-out" type="button" hidden>Sign out</button>
            <p id="spotify-login-status" role="status" aria-live="polite" style="white-space: pre-line"></p>
        </section>
        """.trimIndent(),
        signIn = {
            val clientId = browser.query("clientId")?.trim() ?: browser.read(CLIENT_ID)
            if (clientId.isNullOrEmpty()) {
                browser.render("Open this page with ?clientId=YOUR_CLIENT_ID to sign in.", true, false)
            } else if ("${browser.origin}/callback" != REDIRECT_URI) {
                browser.render("Open http://127.0.0.1:8765 to sign in.", true, false)
            } else {
                try {
                    val verifier = browser.randomHex()
                    val state = browser.randomHex()
                    val url = getSpotifyPkceAuthorizationUrl(
                        SpotifyScope.UserLibraryRead,
                        clientId = clientId,
                        redirectUri = REDIRECT_URI,
                        codeChallenge = getSpotifyPkceCodeChallenge(verifier),
                        state = state
                    )
                    browser.store(CLIENT_ID, clientId)
                    browser.store(STATE, state)
                    browser.store(VERIFIER, verifier)
                    browser.render("Opening Spotify…", canSignIn = false, canSignOut = false)
                    browser.navigate(url)
                } catch (_: Exception) {
                    clearPending()
                    signedOut("Could not start Spotify sign-in. Try again.")
                }
            }
        },
        signOut = {
            session?.cancel()
            clearPending()
            signedOut("Signed out.")
        }
    )
    val clientId = browser.read(CLIENT_ID)
    if (browser.isCallback) {
        val callback = parseLoginCallback(browser.read(STATE), browser::query)
        val verifier = browser.read(VERIFIER)
        clearPending()
        browser.clearCallbackUrl()
        when (callback) {
            is LoginCallback.Error -> signedOut(callback.message)
            is LoginCallback.Code -> if (clientId.isNullOrBlank() || verifier.isNullOrBlank()) {
                signedOut("Spotify sign-in failed: no pending sign-in. Sign in again.")
            } else {
                showAccount {
                    spotifyClientPkceApi(clientId, REDIRECT_URI, callback.value, verifier) {
                        automaticRefresh = false
                    }.build().also { api ->
                        browser.store(ACCESS_TOKEN, api.token.accessToken)
                        browser.store(EXPIRES_AT, api.token.expiresAtOrNull?.toString())
                    }
                }
            }
        }
    } else {
        val accessToken = browser.read(ACCESS_TOKEN)
        val expiresAt = browser.read(EXPIRES_AT)?.toLongOrNull()
        if (clientId != null && accessToken != null && expiresAt != null) {
            val token = Token.restore(accessToken, expiresAt)
            if (token.shouldRefresh()) {
                signedOut("Spotify session expired. Sign in again.")
            } else {
                showAccount {
                    spotifyClientPkceApi(clientId, REDIRECT_URI, token) { automaticRefresh = false }.build()
                }
            }
        } else {
            signedOut("Not signed in.")
        }
    }
}
