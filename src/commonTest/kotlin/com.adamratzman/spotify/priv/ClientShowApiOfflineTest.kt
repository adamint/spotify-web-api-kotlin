// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.priv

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

class ClientShowApiOfflineTest {
    @Test
    fun clientShowEndpointsUseClientApiAndParseResponses(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<RequestedEndpoint>()
            val previousHttpClient = HttpRequest.httpClient
            val mockHttpClient =
                HttpClient(
                    MockEngine { request ->
                        val path = request.url.encodedPath
                        requests +=
                            RequestedEndpoint(
                                path = path,
                                ids = request.url.parameters["ids"],
                                limit = request.url.parameters["limit"],
                                offset = request.url.parameters["offset"],
                            )
                        val response =
                            when (path) {
                                "/v1/shows/show-1" -> {
                                    fullShowResponse
                                }

                                "/v1/shows" -> {
                                    """
                                    {"shows":[
                                        ${simpleShowResponse("show-1", "First show")},
                                        ${simpleShowResponse("show-2", "Second show")}
                                    ]}
                                    """.trimIndent()
                                }

                                "/v1/shows/show-1/episodes" -> {
                                    showEpisodesResponse
                                }

                                else -> {
                                    error("Unexpected client show endpoint: $path")
                                }
                            }
                        respond(response, HttpStatusCode.OK)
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

                val show = api.shows.getShow("show-1")
                assertEquals("show-1", show?.id)
                assertEquals("First show", show?.name)

                val shows = api.shows.getShows("spotify:show:show-1", "show-2")
                assertEquals(listOf("show-1", "show-2"), shows.map { it?.id })
                assertEquals(listOf("First show", "Second show"), shows.map { it?.name })

                val episodes = api.shows.getShowEpisodes("spotify:show:show-1", limit = 3, offset = 6)
                assertEquals("episode-1", episodes.items.single().id)
                assertEquals("Episode one", episodes.items.single().name)

                assertEquals(
                    listOf(
                        RequestedEndpoint("/v1/shows/show-1"),
                        RequestedEndpoint("/v1/shows", ids = "show-1,show-2"),
                        RequestedEndpoint(
                            "/v1/shows/show-1/episodes",
                            limit = "3",
                            offset = "6",
                        ),
                    ),
                    requests,
                )
            } finally {
                HttpRequest.httpClient = previousHttpClient
                mockHttpClient.close()
            }
        }

    private data class RequestedEndpoint(
        val path: String,
        val ids: String? = null,
        val limit: String? = null,
        val offset: String? = null,
    )

    private fun simpleShowResponse(
        id: String,
        name: String,
    ): String =
        """
        {
            "external_urls": {},
            "copyrights": [],
            "explicit": false,
            "href": "https://api.spotify.com/v1/shows/$id",
            "id": "$id",
            "images": [],
            "languages": [],
            "media_type": "audio",
            "name": "$name",
            "publisher": "Test publisher",
            "type": "show",
            "uri": "spotify:show:$id"
        }
        """.trimIndent()

    private val fullShowResponse =
        """
        {
            "available_markets": [],
            "copyrights": [],
            "explicit": false,
            "episodes": {
                "href": "https://api.spotify.com/v1/shows/show-1/episodes",
                "items": [],
                "limit": 0,
                "offset": 0,
                "total": 0
            },
            "external_urls": {},
            "href": "https://api.spotify.com/v1/shows/show-1",
            "id": "show-1",
            "images": [],
            "languages": [],
            "media_type": "audio",
            "name": "First show",
            "publisher": "Test publisher",
            "type": "show",
            "uri": "spotify:show:show-1"
        }
        """.trimIndent()

    private val showEpisodesResponse =
        """
        {
            "href": "https://api.spotify.com/v1/shows/show-1/episodes?limit=3&offset=6",
            "items": [
                {
                    "duration_ms": 1000,
                    "explicit": false,
                    "external_urls": {},
                    "href": "https://api.spotify.com/v1/episodes/episode-1",
                    "id": "episode-1",
                    "images": [],
                    "is_externally_hosted": false,
                    "is_playable": true,
                    "languages": [],
                    "name": "Episode one",
                    "type": "episode",
                    "uri": "spotify:episode:episode-1"
                }
            ],
            "limit": 3,
            "offset": 6,
            "total": 1
        }
        """.trimIndent()
}
