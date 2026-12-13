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
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class EpisodeApiOfflineTest {
    @Test
    fun getEpisodesUsesEpisodesEndpointAndPreservesNullSlotsAndOrdering(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<RequestedEpisodesEndpoint>()
            val previousHttpClient = HttpRequest.httpClient
            val mockHttpClient =
                HttpClient(
                    MockEngine { request ->
                        requests +=
                            RequestedEpisodesEndpoint(
                                path = request.url.encodedPath,
                                ids = request.url.parameters["ids"],
                                market = request.url.parameters["market"],
                            )
                        respond(episodesResponse, HttpStatusCode.OK)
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

                val episodes =
                    api.episodes.getEpisodes(
                        "spotify:episode:episode-1",
                        "missing-episode",
                        "episode-3",
                        market = Market.US,
                    )

                assertEquals(
                    listOf(
                        RequestedEpisodesEndpoint(
                            path = "/v1/episodes",
                            ids = "episode-1,missing-episode,episode-3",
                            market = "US",
                        ),
                    ),
                    requests,
                )
                assertContentEquals(listOf("episode-1", null, "episode-3"), episodes.map { it?.id })
                assertEquals("Episode one", episodes[0]?.name)
                assertEquals("Show one", episodes[0]?.show?.name)
                assertEquals("Episode three", episodes[2]?.name)
                assertEquals("Show two", episodes[2]?.show?.name)
            } finally {
                HttpRequest.httpClient = previousHttpClient
                mockHttpClient.close()
            }
        }

    private data class RequestedEpisodesEndpoint(
        val path: String,
        val ids: String?,
        val market: String?,
    )

    private val episodesResponse =
        """
        {
            "episodes": [
                ${episodeResponse("episode-1", "Episode one", "show-1", "Show one")},
                null,
                ${episodeResponse("episode-3", "Episode three", "show-2", "Show two")}
            ]
        }
        """.trimIndent()

    private fun episodeResponse(
        id: String,
        episodeName: String,
        showId: String,
        showName: String,
    ): String =
        """
        {
            "audio_preview_url": null,
            "description": "$episodeName description",
            "duration_ms": 1800000,
            "explicit": false,
            "external_urls": {},
            "href": "https://api.spotify.com/v1/episodes/$id",
            "id": "$id",
            "images": [],
            "is_externally_hosted": false,
            "is_playable": true,
            "languages": ["en"],
            "name": "$episodeName",
            "release_date": "2023-01-01",
            "release_date_precision": "day",
            "show": ${simpleShowResponse(showId, showName)},
            "type": "episode",
            "uri": "spotify:episode:$id"
        }
        """.trimIndent()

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
            "languages": ["en"],
            "media_type": "audio",
            "name": "$name",
            "publisher": "Test publisher",
            "type": "show",
            "uri": "spotify:show:$id"
        }
        """.trimIndent()
}
