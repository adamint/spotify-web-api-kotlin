// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.pub

import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.models.ShowItem
import com.adamratzman.spotify.models.SimpleChapter
import com.adamratzman.spotify.models.SimpleEpisode
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.models.serialization.nonstrictJson
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import com.adamratzman.spotify.spotifyClientApi
import com.adamratzman.spotify.utils.Market
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@Suppress("DEPRECATION")
class ShowApiOfflineTest {
    @Test
    fun getShowItemsPreservesEpisodeAndChapterTypesAndOrder(): TestResult =
        runTestOnDefaultDispatcher {
            val next = "https://api.spotify.com/v1/shows/mixed/episodes?market=US&limit=2&offset=4"
            val requests = mutableListOf<Url>()
            withMockCatalogApi(
                MockEngine { request ->
                    requests += request.url
                    val response =
                        if (request.url.parameters["offset"] == "2") {
                            catalogPage(
                                listOf(
                                    simpleEpisodeResponse("episode-1", "Episode one"),
                                    simpleEpisodeResponse("chapter-1", "Chapter one", type = "chapter"),
                                ),
                                offset = 2,
                                next = next,
                            )
                        } else {
                            catalogPage(listOf(chapterResponse("chapter-2", 2)), offset = 4)
                        }
                    respond(response)
                },
            ) {
                val api = catalogClient()
                val page = api.shows.getShowItems("spotify:show:mixed", limit = 2, offset = 2, market = Market.US)
                assertEquals(listOf("episode-1", "chapter-1"), page.items.map { it.id })
                assertEquals("Episode one", assertIs<SimpleEpisode>(page.items[0]).name)
                val chapter = assertIs<SimpleChapter>(page.items[1])
                assertNull(chapter.chapterNumber)
                assertEquals("Chapter one", chapter.name)
                assertEquals(false, chapter.isExternallyHosted)
                assertEquals("spotify:episode:chapter-1", chapter.uri.uri)
                assertEquals("chapter-2", assertIs<SimpleChapter>(assertNotNull(page.getNext()).items.single()).id)

                for (item in page.items) {
                    val encoded = nonstrictJson.encodeToString(ShowItem.serializer(), item)
                    assertEquals(item, nonstrictJson.decodeFromString(ShowItem.serializer(), encoded))
                }
            }
            assertEquals(listOf("/v1/shows/mixed/episodes", "/v1/shows/mixed/episodes"), requests.map { it.encodedPath })
            assertEquals(listOf<String?>("US", "US"), requests.map { it.parameters["market"] })
            assertEquals(listOf<String?>("2", "2"), requests.map { it.parameters["limit"] })
            assertEquals(listOf<String?>("2", "4"), requests.map { it.parameters["offset"] })
        }

    @Test
    fun getShowEpisodesFiltersChaptersFromEveryPage(): TestResult =
        runTestOnDefaultDispatcher {
            val next = "https://api.spotify.com/v1/shows/mixed/episodes?limit=1&offset=1"
            withMockCatalogApi(
                MockEngine { request ->
                    assertEquals("/v1/shows/mixed/episodes", request.url.encodedPath)
                    assertNull(request.url.parameters["market"])
                    val response =
                        if (request.url.parameters["offset"] == "1") {
                            catalogPage(
                                listOf(simpleEpisodeResponse("episode-1", "Episode one"), chapterResponse("chapter-2", 2)),
                                offset = 1,
                            )
                        } else {
                            catalogPage(listOf(chapterResponse("chapter-1", 1)), next = next)
                        }
                    respond(response)
                },
            ) {
                val api = catalogClient()
                val page = api.shows.getShowEpisodes("mixed", limit = 1)
                assertEquals(emptyList(), page.items)
                assertEquals(next, page.next)
                assertEquals(listOf("episode-1"), assertNotNull(page.getNext()).items.map { it.id })
                assertIs<SimpleChapter>(
                    api.shows
                        .getShowItems("spotify:audiobook:mixed", limit = 1)
                        .items
                        .single(),
                )
            }
        }

    @Test
    fun getShowEpisodesUsesShowEpisodesEndpointAndParsesPaging(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<RequestedShowEpisodesEndpoint>()
            val previousHttpClient = HttpRequest.httpClient
            val mockHttpClient =
                HttpClient(
                    MockEngine { request ->
                        requests +=
                            RequestedShowEpisodesEndpoint(
                                path = request.url.encodedPath,
                                market = request.url.parameters["market"],
                                limit = request.url.parameters["limit"],
                                offset = request.url.parameters["offset"],
                            )
                        respond(showEpisodesResponse, HttpStatusCode.OK)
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
                    api.shows.getShowEpisodes(
                        id = "spotify:show:show-1",
                        limit = 2,
                        offset = 4,
                        market = Market.US,
                    )

                assertEquals(
                    listOf(
                        RequestedShowEpisodesEndpoint(
                            path = "/v1/shows/show-1/episodes",
                            market = "US",
                            limit = "2",
                            offset = "4",
                        ),
                    ),
                    requests,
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
        val offset: String?,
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

    private fun simpleEpisodeResponse(
        id: String,
        name: String,
        type: String = "episode",
    ): String =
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
            "type": "$type",
            "uri": "spotify:episode:$id"
        }
        """.trimIndent()
}
