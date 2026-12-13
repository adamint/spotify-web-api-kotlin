// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import org.w3c.dom.HTMLButtonElement
import org.w3c.dom.HTMLInputElement
import kotlin.js.console

fun main() {
    setupSample("${window.location.origin}/v1")
}

fun setupSample(apiBaseUrl: String) {
    val body = checkNotNull(document.body)
    body.innerHTML =
        """
        <h1>Spotify catalog sample</h1>
        <p>Uses a local HTTP fixture, not a live Spotify account.</p>
        <label for="artist-query">Artist name</label>
        <input id="artist-query" value="sample">
        <button id="run-sample" type="button">Search</button>
        <p id="result" role="status" aria-live="polite">Ready</p>
        """.trimIndent()
    val button = document.getElementById("run-sample") as HTMLButtonElement
    val input = document.getElementById("artist-query") as HTMLInputElement
    val result = checkNotNull(document.getElementById("result"))
    val scope = MainScope()
    button.addEventListener("click", {
        val query = input.value.trim()
        button.disabled = true
        result.textContent = "Loading..."
        result.removeAttribute("data-status")
        scope.launch {
            try {
                val summary = if (query.isBlank()) null else browseCatalog(apiBaseUrl, query)
                result.textContent = summary ?: "No artists found."
                result.setAttribute("data-status", if (summary == null) "empty" else "passed")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                result.textContent = "Could not load catalog: ${exception.message}"
                result.setAttribute("data-status", "failed")
                console.error(exception)
            } finally {
                button.disabled = false
            }
        }
    })
}
