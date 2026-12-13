// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
import kotlinx.browser.document
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.promise
import kotlinx.coroutines.withTimeout
import org.w3c.dom.HTMLButtonElement
import org.w3c.dom.HTMLInputElement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SampleTest {
    @Test
    fun searchesCatalogAndRendersResultsEmptyStateAndFailure() =
        MainScope().promise {
            setupSample("http://127.0.0.1:8765/v1")
            val result = checkNotNull(document.getElementById("result"))
            val button = document.getElementById("run-sample") as HTMLButtonElement
            val query = document.getElementById("artist-query") as HTMLInputElement

            suspend fun search(
                value: String,
                status: String,
                text: String,
            ) {
                query.value = value
                button.click()
                withTimeout(15_000) {
                    while (button.disabled) delay(20)
                }
                assertEquals(status, result.getAttribute("data-status"), result.textContent)
                assertTrue(result.textContent.orEmpty().contains(text), result.textContent)
            }
            search("sample", "passed", "Offline Sample Artist, Offline Second Artist. Genres: sample")
            search("no results", "empty", "No artists found.")
            search("unavailable", "failed", "Could not load catalog")
            search("sample", "passed", "Offline Second Artist")
        }
}
