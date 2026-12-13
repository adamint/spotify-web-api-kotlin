// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.pub

import com.adamratzman.spotify.SpotifyClientApi
import com.adamratzman.spotify.endpoints.pub.SearchApi
import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import com.adamratzman.spotify.spotifyAppApi
import com.adamratzman.spotify.spotifyClientApi
import com.adamratzman.spotify.utils.Market
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SearchApiOfflineTest {
    @Test
    fun bestMatchIsOptInAndPreservesRegularResults(): TestResult =
        runTestOnDefaultDispatcher {
            val bestMatchParams = mutableListOf<String?>()
            val book = audiobookResponse("book")
            val page = catalogPage(listOf(book))
            withClient(handler = { request ->
                assertEquals("/v1/search", request.url.encodedPath)
                bestMatchParams += request.url.parameters["best_match"]
                val bestMatch =
                    when (request.url.parameters["q"]) {
                        "Match" -> ""","best_match":{"items":[$book]}"""
                        "No match" -> ""","best_match":{"items":[]}"""
                        else -> ""
                    }
                respond("""{"audiobooks":$page$bestMatch}""")
            }) { api ->
                val default = api.search.search("Default", SearchApi.SearchType.Audiobook, market = Market.US)
                assertNull(default.bestMatch)
                assertEquals(
                    "book",
                    default.audiobooks
                        ?.items
                        ?.single()
                        ?.id,
                )

                val result = api.search.search("Match", SearchApi.SearchType.Audiobook, market = Market.US, bestMatch = true)
                val item = assertNotNull(result.bestMatch).items.single()
                assertEquals("audiobook", item.type)
                assertEquals("book", item.id)
                assertEquals("spotify:audiobook:book", item.uri)
                assertEquals(
                    "book",
                    result.audiobooks
                        ?.items
                        ?.single()
                        ?.id,
                )

                val noMatch = api.search.searchAllTypes("No match", market = Market.US, bestMatch = true)
                assertEquals(emptyList(), assertNotNull(noMatch.bestMatch).items)
            }
            assertEquals(listOf(null, "true", "true"), bestMatchParams)
        }

    @Test
    fun searchReturnsTypedAudiobooksFromGenericAndTypedHelpers(): TestResult =
        runTestOnDefaultDispatcher {
            val offsets = mutableListOf<String?>()
            val next = "https://api.spotify.com/v1/search?q=Test+book&type=audiobook&market=US&limit=1&offset=2"
            withClient(handler = { request ->
                assertEquals("/v1/search", request.url.encodedPath)
                assertEquals("Test book", request.url.parameters["q"])
                assertEquals("audiobook", request.url.parameters["type"])
                assertEquals("US", request.url.parameters["market"])
                assertEquals("1", request.url.parameters["limit"])
                val offset = request.url.parameters["offset"].also { offsets += it }
                val page =
                    if (offset == "1") {
                        catalogPage(listOf(audiobookResponse("first")), offset = 1, next = next)
                    } else {
                        catalogPage(listOf(audiobookResponse("second")), offset = 2)
                    }
                respond("""{"best_match":{"items":[]},"audiobooks":$page}""", HttpStatusCode.OK)
            }) { api ->
                val result =
                    api.search.search(
                        "Test book",
                        SearchApi.SearchType.Audiobook,
                        limit = 1,
                        offset = 1,
                        market = Market.US,
                    )
                val books = assertNotNull(result.audiobooks).getAllItemsNotNull()
                assertEquals(listOf("first", "second"), books.map { it.id })
                assertEquals("Test publisher", books.first().publisher)
                assertEquals(emptyList(), books.first().availableMarkets)
                val typedPage = api.search.searchAudiobook("Test book", limit = 1, offset = 1, market = Market.US)
                assertEquals(listOf("spotify:audiobook:first"), typedPage.items.map { it.uri.uri })
            }
            assertEquals(listOf<String?>("1", "2", "1"), offsets)
        }

    @Test
    fun searchRejectsEmptySearchTypesBeforeAnyRequest(): TestResult =
        runTestOnDefaultDispatcher {
            var requests = 0
            withClient(handler = {
                requests++
                respond("{}", HttpStatusCode.OK)
            }) { api ->
                assertFailsWith<IllegalArgumentException> {
                    api.search.search("Miles")
                }
            }

            assertEquals(0, requests)
        }

    @Test
    fun appSearchRejectsEpisodeWithoutMarketBeforeAnyRequest(): TestResult =
        runTestOnDefaultDispatcher {
            var requests = 0
            withClient(handler = {
                requests++
                respond("{}", HttpStatusCode.OK)
            }) {
                val api =
                    spotifyAppApi {
                        authorization { token = Token("test-token", "Bearer", 3600) }
                    }.build()
                assertFailsWith<IllegalArgumentException> {
                    api.search.search("Miles", SearchApi.SearchType.Episode)
                }
            }

            assertEquals(0, requests)
        }

    private suspend fun withClient(
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
        block: suspend (SpotifyClientApi) -> Unit,
    ) {
        val previousHttpClient = HttpRequest.httpClient
        val mockHttpClient =
            HttpClient(MockEngine(handler)) {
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
            block(api)
        } finally {
            HttpRequest.httpClient = previousHttpClient
            mockHttpClient.close()
        }
    }
}
