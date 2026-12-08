package sample

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SpotifyPlayerTest {
    @Test
    fun readsCurrentlyPlayingFromMockEngine() = runTest {
        val client = HttpClient(MockEngine {
            respond(
                """{"item":{"name":"Sample Track","artists":[{"name":"Sample Artist"}]}}""",
                HttpStatusCode.OK
            )
        })
        try {
            assertEquals(
                CurrentlyPlaying("Sample Track", "Sample Artist"),
                SpotifyPlayer(client, "test-token").currentlyPlaying()
            )
        } finally {
            client.close()
        }
    }

    @Test
    fun noContentMeansNothingIsPlaying() = runTest {
        val client = HttpClient(MockEngine { respond("", HttpStatusCode.NoContent) })
        try {
            assertNull(SpotifyPlayer(client, "test-token").currentlyPlaying())
        } finally {
            client.close()
        }
    }
}
