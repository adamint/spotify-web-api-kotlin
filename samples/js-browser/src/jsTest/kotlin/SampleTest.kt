import kotlinx.browser.document
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.promise
import kotlinx.coroutines.withTimeout
import org.w3c.dom.HTMLButtonElement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SampleTest {
    @Test
    fun clickingLoadArtistUsesTheRealSdkAndRendersTheResponse() = MainScope().promise {
        setupSample("http://127.0.0.1:8765/v1")
        val result = checkNotNull(document.getElementById("result"))
        val button = document.getElementById("run-sample") as HTMLButtonElement
        button.click()
        withTimeout(15_000) {
            while (result.getAttribute("data-status") == null) delay(20)
        }
        assertEquals("passed", result.getAttribute("data-status"), result.textContent)
        assertTrue(result.textContent.orEmpty().contains("Offline Sample Artist"))
        assertEquals(false, button.disabled)
    }
}
