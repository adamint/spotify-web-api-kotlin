// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

import com.adamratzman.spotify.getSpotifyPkceCodeChallenge
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

@JsFun("() => location.origin")
private external fun origin(): String

@JsFun(
    "(run) => { const button = document.getElementById('run-sample'); button.addEventListener('click', () => run(document.getElementById('artist-query').value)); button.disabled = false; }",
)
private external fun onSearch(run: (String) -> Unit)

@JsFun(
    "(text, status, busy) => { const result = document.getElementById('result'); result.textContent = text; result.dataset.status = status; document.getElementById('run-sample').disabled = busy; }",
)
private external fun render(
    text: String,
    status: String,
    busy: Boolean,
)

fun main() {
    check(
        getSpotifyPkceCodeChallenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk") ==
            "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
    ) { "PKCE challenge did not match the RFC 7636 test vector" }

    val scope = MainScope()
    onSearch { value ->
        render("Loading...", "", true)
        scope.launch {
            try {
                val summary =
                    withTimeout(15_000) {
                        if (value.isBlank()) null else browseCatalog("${origin()}/v1", value.trim())
                    }
                render(summary ?: "No artists found.", if (summary == null) "empty" else "passed", false)
            } catch (exception: TimeoutCancellationException) {
                render("Could not load catalog: request timed out", "failed", false)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                render("Could not load catalog: ${exception.message}", "failed", false)
            }
        }
    }
}
