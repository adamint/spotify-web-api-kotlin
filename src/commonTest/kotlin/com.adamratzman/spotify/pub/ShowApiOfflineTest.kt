/* Spotify Web API, Kotlin Wrapper; MIT License, 2017-2023; Original author: Adam Ratzman */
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
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class ShowApiOfflineTest {
    @Test
    fun getShowEpisodesUsesShowEpisodesEndpointAndParsesPaging(): TestResult = runTestOnDefaultDispatcher {
        val requests = mutableListOf<RequestedShowEpisodesEndpoint>()
        val previousHttpClient = HttpRequest.httpClient
        val mockHttpClient = HttpClient(MockEngine { request ->
            requests += RequestedShowEpisodesEndpoint(
                path = request.url.encodedPath,
                market = request.url.parameters["market"],
                limit = request.url.parameters["limit"],
                offset = request.url.parameters["offset"]
            )
            respond(showEpisodesResponse, HttpStatusCode.OK)
        }) {
            expectSuccess = false
        }

        HttpRequest.httpClient = mockHttpClient
        try {
            val api = spotifyClientApi {
                authorization {
                    token = Token("test-token", "Bearer", 3600)
                }
                options {
                    proxyBaseUrl = "https://api.spotify.com/v1"
                    useCache = false
                    automaticRefresh = false
                }
            }.build()

            val episodes = api.shows.getShowEpisodes(
                id = "spotify:show:show-1",
                limit = 2,
                offset = 4,
                market = Market.US
            )

            assertEquals(
                listOf(
                    RequestedShowEpisodesEndpoint(
                        path = "/v1/shows/show-1/episodes",
                        market = "US",
                        limit = "2",
                        offset = "4"
                    )
                ),
                requests
            )
            assertEquals("https://api.spotify.com/v1/shows/show-1/episodes?market=US&limit=2&offset=4", episodes.href)
            assertEquals(2, episodes.limit)
            assertEquals(4, episodes.offset)
            assertEquals(6, episodes.total)
            assertEquals("https://api.spotify.com/v1/shows/show-1/episodes?market=US&limit=2&offset=6", episodes.next)
            assertEquals("https://api.spotify.com/v1/shows/show-1/episodes?market=US&limit=2&offset=2", episodes.previous)
            assertContentEquals(listOf("episode-1", "episode-2"), episodes.items.map { it.id })
            assertContentEquals(listOf("Episode one", "Episode two"), episodes.items.map { it.name })
        } finally {
            HttpRequest.httpClient = previousHttpClient
            mockHttpClient.close()
        }
    }

    private data class RequestedShowEpisodesEndpoint(
        val path: String,
        val market: String?,
        val limit: String?,
        val offset: String?
    )

    private val showEpisodesResponse =
        """
            {
                "href": "https://api.spotify.com/v1/shows/show-1/episodes?market=US&limit=2&offset=4",
                "items": [
                    ${simpleEpisodeResponse("episode-1", "Episode one")},
                    ${simpleEpisodeResponse("episode-2", "Episode two")}
                ],
                "limit": 2,
                "next": "https://api.spotify.com/v1/shows/show-1/episodes?market=US&limit=2&offset=6",
                "offset": 4,
                "previous": "https://api.spotify.com/v1/shows/show-1/episodes?market=US&limit=2&offset=2",
                "total": 6
            }
        """.trimIndent()

    private fun simpleEpisodeResponse(id: String, name: String): String =
        """
            {
                "audio_preview_url": null,
                "description": "$name description",
                "duration_ms": 1800000,
                "explicit": false,
                "external_urls": {},
                "href": "https://api.spotify.com/v1/episodes/$id",
                "id": "$id",
                "images": [],
                "is_externally_hosted": false,
                "is_playable": true,
                "languages": ["en"],
                "name": "$name",
                "release_date": "2023-01-01",
                "release_date_precision": "day",
                "type": "episode",
                "uri": "spotify:episode:$id"
            }
        """.trimIndent()
}
