package sample.mobile

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlaylistControllerTest {
    @Test
    fun sharedPlaylistLogicUsesCurrentPrivatePlaylistRoutesOffline() = runTest {
        val paths = mutableListOf<String>()
        var creationBody = ""
        val client = HttpClient(MockEngine { request ->
            paths += request.url.encodedPath
            when (request.url.encodedPath) {
                "/v1/me/top/tracks" -> respond(
                    """{"items":[{"uri":"spotify:track:one"},{"uri":"spotify:track:two"}]}""",
                    HttpStatusCode.OK
                )
                "/v1/me/playlists" -> {
                    creationBody = (request.body as TextContent).text
                    respond("""{"id":"mobile-test-id"}""", HttpStatusCode.Created)
                }
                "/v1/playlists/mobile-test-id/items" -> respond("", HttpStatusCode.Created)
                else -> error("Unexpected request: ${request.url}")
            }
        }) {
            expectSuccess = true
        }
        try {
            assertEquals(
                "https://open.spotify.com/playlist/mobile-test-id",
                createPrivatePlaylistFromTopTracks(client, Json, "offline-token", "Offline")
            )
            assertEquals(
                listOf("/v1/me/top/tracks", "/v1/me/playlists", "/v1/playlists/mobile-test-id/items"),
                paths
            )
            assertTrue(creationBody.contains("\"public\":false"))
        } finally {
            client.close()
        }
    }
}
