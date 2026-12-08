package sample

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SpotifyPlaylistTest {
    @Test
    fun createsPrivatePlaylistAndAddsTopTracksUsingCurrentRoutes() = runTest {
        val requests = mutableListOf<Pair<String, String>>()
        var creationBody = ""
        val client = HttpClient(MockEngine { request ->
            requests += request.method.value to request.url.encodedPath
            when (request.url.encodedPath) {
                "/v1/me/top/tracks" -> respond(
                    """{"items":[{"uri":"spotify:track:first"},{"uri":"spotify:track:second"}]}""",
                    HttpStatusCode.OK
                )
                "/v1/me/playlists" -> {
                    creationBody = (request.body as TextContent).text
                    respond("""{"id":"private-id"}""", HttpStatusCode.Created)
                }
                "/v1/playlists/private-id/items" -> respond("", HttpStatusCode.Created)
                else -> error("Unexpected request: ${request.method.value} ${request.url}")
            }
        }) {
            expectSuccess = true
        }
        try {
            val id = SpotifyPlaylist(client, "test-token")
                .createPrivatePlaylistFromTopTracks("Offline test")

            assertEquals("private-id", id)
            assertTrue(creationBody.contains("\"public\":false"))
            assertEquals(
                listOf(
                    "GET" to "/v1/me/top/tracks",
                    "POST" to "/v1/me/playlists",
                    "POST" to "/v1/playlists/private-id/items"
                ),
                requests
            )
        } finally {
            client.close()
        }
    }
}
