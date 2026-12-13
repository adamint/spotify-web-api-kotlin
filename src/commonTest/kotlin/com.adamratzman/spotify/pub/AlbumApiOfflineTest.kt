// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.pub

import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import com.adamratzman.spotify.spotifyClientApi
import com.adamratzman.spotify.utils.Market
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals

class AlbumApiOfflineTest {
    @Test
    fun getAlbumTracksUsesEndpointAndParsesPagingAndTrackData(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<RequestedEndpoint>()
            val previousHttpClient = HttpRequest.httpClient
            val mockHttpClient =
                HttpClient(
                    MockEngine { request ->
                        requests +=
                            RequestedEndpoint(
                                path = request.url.encodedPath,
                                limit = request.url.parameters["limit"],
                                offset = request.url.parameters["offset"],
                                market = request.url.parameters["market"],
                            )
                        respond(albumTracksResponse, HttpStatusCode.OK)
                    },
                ) {
                    expectSuccess = false
                }

            HttpRequest.httpClient = mockHttpClient
            try {
                val api =
                    spotifyClientApi {
                        authorization {
                            token = Token("test-token", "Bearer", 3600)
                        }
                        options {
                            proxyBaseUrl = "https://api.spotify.com/v1"
                            useCache = false
                            automaticRefresh = false
                        }
                    }.build()

                val tracks = api.albums.getAlbumTracks("spotify:album:album-1", limit = 4, offset = 6, market = Market.US)

                assertEquals(
                    listOf(RequestedEndpoint("/v1/albums/album-1/tracks", limit = "4", offset = "6", market = "US")),
                    requests,
                )
                assertEquals("https://api.spotify.com/v1/albums/album-1/tracks?limit=4&offset=6&market=US", tracks.href)
                assertEquals(4, tracks.limit)
                assertEquals(6, tracks.offset)
                assertEquals(11, tracks.total)
                assertEquals("https://api.spotify.com/v1/albums/album-1/tracks?limit=4&offset=10", tracks.next)
                assertEquals(1, tracks.items.size)
                assertEquals("track-1", tracks.items.single().id)
                assertEquals("First track", tracks.items.single().name)
                assertEquals(213000, tracks.items.single().durationMs)
                assertEquals(2, tracks.items.single().discNumber)
                assertEquals(3, tracks.items.single().trackNumber)
            } finally {
                HttpRequest.httpClient = previousHttpClient
                mockHttpClient.close()
            }
        }

    private data class RequestedEndpoint(
        val path: String,
        val limit: String?,
        val offset: String?,
        val market: String?,
    )

    private val albumTracksResponse =
        """
        {
            "href": "https://api.spotify.com/v1/albums/album-1/tracks?limit=4&offset=6&market=US",
            "items": [
                {
                    "external_urls": {},
                    "href": "https://api.spotify.com/v1/tracks/track-1",
                    "id": "track-1",
                    "uri": "spotify:track:track-1",
                    "artists": [],
                    "disc_number": 2,
                    "duration_ms": 213000,
                    "explicit": false,
                    "name": "First track",
                    "track_number": 3,
                    "type": "track"
                }
            ],
            "limit": 4,
            "next": "https://api.spotify.com/v1/albums/album-1/tracks?limit=4&offset=10",
            "offset": 6,
            "previous": null,
            "total": 11
        }
        """.trimIndent()
}
