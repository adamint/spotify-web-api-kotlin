// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.priv

import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.endpoints.client.ClientPersonalizationApi
import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import com.adamratzman.spotify.spotifyClientApi
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals

class ClientPersonalizationApiOfflineTest {
    @Test
    fun topItemEndpointsUseCurrentRoutesAndDecodePaging(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<RecordedTopItemsRequest>()
            val previousHttpClient = HttpRequest.httpClient
            val mockHttpClient =
                HttpClient(
                    MockEngine { request ->
                        requests +=
                            RecordedTopItemsRequest(
                                path = request.url.encodedPath,
                                limit = request.url.parameters["limit"],
                                timeRange = request.url.parameters["time_range"],
                            )
                        when (request.url.encodedPath) {
                            "/v1/me/top/artists" -> respond(topArtistsResponse, HttpStatusCode.OK)
                            "/v1/me/top/tracks" -> respond(topTracksResponse, HttpStatusCode.OK)
                            else -> error("Unexpected top-items endpoint: ${request.url.encodedPath}")
                        }
                    },
                ) {
                    expectSuccess = false
                }

            HttpRequest.httpClient = mockHttpClient
            try {
                val api =
                    spotifyClientApi {
                        authorization {
                            token = Token.from("test-token", null, listOf(SpotifyScope.UserTopRead), 3600)
                        }
                        options {
                            proxyBaseUrl = "https://api.spotify.com/v1"
                            useCache = false
                            automaticRefresh = false
                        }
                    }.build()

                val topArtists =
                    api.personalization.getTopArtists(
                        limit = 3,
                        timeRange = ClientPersonalizationApi.TimeRange.ShortTerm,
                    )
                val topTracks =
                    api.personalization.getTopTracks(
                        limit = 2,
                        timeRange = ClientPersonalizationApi.TimeRange.LongTerm,
                    )

                assertEquals(
                    listOf(
                        RecordedTopItemsRequest("/v1/me/top/artists", "3", "short_term"),
                        RecordedTopItemsRequest("/v1/me/top/tracks", "2", "long_term"),
                    ),
                    requests,
                )

                assertEquals(1, topArtists.items.size)
                assertEquals("artist-1", topArtists.items.single().id)
                assertEquals("Artist One", topArtists.items.single().name)
                assertEquals(3, topArtists.limit)
                assertEquals(1, topArtists.total)

                assertEquals(1, topTracks.items.size)
                assertEquals("track-1", topTracks.items.single().id)
                assertEquals("Track One", topTracks.items.single().name)
                assertEquals(2, topTracks.limit)
                assertEquals(1, topTracks.total)
            } finally {
                HttpRequest.httpClient = previousHttpClient
                mockHttpClient.close()
            }
        }

    private data class RecordedTopItemsRequest(
        val path: String,
        val limit: String?,
        val timeRange: String?,
    )

    private val topArtistsResponse =
        """
        {
            "href": "https://api.spotify.com/v1/me/top/artists?limit=3&time_range=short_term",
            "items": [
                {
                    "external_urls": {},
                    "genres": [],
                    "href": "https://api.spotify.com/v1/artists/artist-1",
                    "id": "artist-1",
                    "images": [],
                    "name": "Artist One",
                    "type": "artist",
                    "uri": "spotify:artist:artist-1"
                }
            ],
            "limit": 3,
            "next": null,
            "offset": 0,
            "previous": null,
            "total": 1
        }
        """.trimIndent()

    private val topTracksResponse =
        """
        {
            "href": "https://api.spotify.com/v1/me/top/tracks?limit=2&time_range=long_term",
            "items": [
                {
                    "album": {
                        "album_type": "album",
                        "artists": [],
                        "available_markets": ["US"],
                        "external_urls": {},
                        "href": "https://api.spotify.com/v1/albums/album-1",
                        "id": "album-1",
                        "images": [],
                        "name": "Album One",
                        "release_date": "2026",
                        "release_date_precision": "year",
                        "total_tracks": 1,
                        "type": "album",
                        "uri": "spotify:album:album-1"
                    },
                    "artists": [],
                    "disc_number": 1,
                    "duration_ms": 180000,
                    "explicit": false,
                    "external_ids": {"isrc": "TEST"},
                    "external_urls": {},
                    "href": "https://api.spotify.com/v1/tracks/track-1",
                    "id": "track-1",
                    "is_local": false,
                    "name": "Track One",
                    "track_number": 1,
                    "type": "track",
                    "uri": "spotify:track:track-1"
                }
            ],
            "limit": 2,
            "next": null,
            "offset": 0,
            "previous": null,
            "total": 1
        }
        """.trimIndent()
}
