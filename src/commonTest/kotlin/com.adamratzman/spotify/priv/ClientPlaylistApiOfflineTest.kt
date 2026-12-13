// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.priv

import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.pub.catalogClient
import com.adamratzman.spotify.pub.withMockCatalogApi
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import kotlinx.coroutines.test.TestResult
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class ClientPlaylistApiOfflineTest {
    @Test
    fun playlistCreationDefaultsToCurrentUser(): TestResult =
        runTestOnDefaultDispatcher {
            withMockCatalogApi(
                MockEngine { request ->
                    assertEquals(HttpMethod.Post, request.method)
                    assertEquals("/v1/me/playlists", request.url.encodedPath)
                    assertEquals(
                        Json.parseToJsonElement("""{"name":"Mix","description":"Notes","public":false}"""),
                        Json.parseToJsonElement((request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()),
                    )
                    respond(
                        """{
                    "external_urls": {}, "href": "", "id": "mix", "uri": "spotify:playlist:mix",
                    "collaborative": false, "followers": {"total": 0}, "name": "Mix", "public": false,
                    "owner": {"external_urls": {}, "href": "", "id": "alice", "uri": "spotify:user:alice", "type": "user"},
                    "snapshot_id": "snapshot", "type": "playlist"
                }""",
                        HttpStatusCode.Created,
                    )
                },
            ) {
                val playlists = catalogClient(SpotifyScope.PlaylistModifyPrivate).playlists
                assertEquals("mix", playlists.createClientPlaylist("Mix", "Notes", public = false).id)
            }
        }
}
