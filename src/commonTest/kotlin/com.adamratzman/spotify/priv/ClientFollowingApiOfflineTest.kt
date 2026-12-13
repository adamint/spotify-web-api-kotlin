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
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClientFollowingApiOfflineTest {
    @Test
    fun followOperationsUseLibraryUris(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<Triple<HttpMethod, String, String?>>()
            withMockCatalogApi(
                MockEngine { request ->
                    requests += Triple(request.method, request.url.encodedPath, request.url.parameters["uris"])
                    assertNull(request.url.parameters["ids"])
                    assertTrue((request.body.contentLength ?: 0) == 0L)
                    if (request.method == HttpMethod.Get) {
                        respond(if (request.url.parameters["uris"]?.contains(',') == true) "[true,false]" else "[true]")
                    } else {
                        respond("", HttpStatusCode.NoContent)
                    }
                },
            ) {
                val following =
                    catalogClient(
                        SpotifyScope.UserFollowModify,
                        SpotifyScope.UserFollowRead,
                        SpotifyScope.PlaylistModifyPublic,
                        SpotifyScope.PlaylistReadPrivate,
                    ).following
                following.followUsers("alice", "spotify:user:bob")
                following.followArtists("first", "spotify:artist:second")
                assertEquals("", following.followPlaylist("mix"))
                following.unfollowUsers("alice", "spotify:user:bob")
                following.unfollowArtists("first", "spotify:artist:second")
                assertEquals("", following.unfollowPlaylist("mix"))
                assertEquals(listOf(true, false), following.isFollowingUsers("alice", "spotify:user:bob"))
                assertEquals(listOf(true, false), following.isFollowingArtists("first", "spotify:artist:second"))
                assertTrue(following.isFollowingPlaylist("mix"))
            }
            val uris = listOf("spotify:user:alice,spotify:user:bob", "spotify:artist:first,spotify:artist:second", "spotify:playlist:mix")
            assertEquals<List<Triple<HttpMethod, String, String?>>>(
                uris.map { Triple(HttpMethod.Put, "/v1/me/library", it) } +
                    uris.map { Triple(HttpMethod.Delete, "/v1/me/library", it) } +
                    uris.map { Triple(HttpMethod.Get, "/v1/me/library/contains", it) },
                requests,
            )
        }
}
