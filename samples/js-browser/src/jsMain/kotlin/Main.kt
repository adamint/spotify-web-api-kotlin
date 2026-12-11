import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.spotifyClientApi
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import org.w3c.dom.HTMLButtonElement
import kotlin.js.console

fun main() {
    setupSample("${window.location.origin}/v1")
}

fun setupSample(apiBaseUrl: String) {
    val body = checkNotNull(document.body)
    body.innerHTML = """
        <h1>Spotify SDK offline sample</h1>
        <p>Uses a local HTTP fixture, not a live Spotify account.</p>
        <button id="run-sample">Load artist</button>
        <p id="result" role="status" aria-live="polite">Ready</p>
    """.trimIndent()
    val button = document.getElementById("run-sample") as HTMLButtonElement
    val result = checkNotNull(document.getElementById("result"))
    val scope = MainScope()
    button.addEventListener("click", {
        button.disabled = true
        result.textContent = "Loading..."
        scope.launch {
            try {
                val api = spotifyClientApi {
                    authorization {
                        token = Token("offline-sample-token", "Bearer", 3600)
                    }
                    options {
                        proxyBaseUrl = apiBaseUrl
                        automaticRefresh = false
                    }
                }.build()
                val artist = checkNotNull(api.artists.getArtist("sample-artist"))
                check(artist.id == "sample-artist")
                check(artist.name == "Offline Sample Artist")
                result.textContent = "PASS: browser offline sample; ${artist.name}"
                result.setAttribute("data-status", "passed")
            } catch (exception: Exception) {
                result.textContent = "FAIL: ${exception.message}"
                result.setAttribute("data-status", "failed")
                console.error(exception)
            } finally {
                button.disabled = false
            }
        }
    })
}
