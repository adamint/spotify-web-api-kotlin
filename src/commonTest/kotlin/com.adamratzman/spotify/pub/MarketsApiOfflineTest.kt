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

class MarketsApiOfflineTest {
    @Test
    fun getAvailableMarketsUsesMarketsEndpointAndParsesMarkets(): TestResult =
        runTestOnDefaultDispatcher {
            val requestPaths = mutableListOf<String>()
            val previousHttpClient = HttpRequest.httpClient
            val mockHttpClient =
                HttpClient(
                    MockEngine { request ->
                        requestPaths += request.url.encodedPath
                        respond(marketsResponse, HttpStatusCode.OK)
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

                val markets = api.markets.getAvailableMarkets()

                assertEquals(listOf("/v1/markets"), requestPaths)
                assertContentEquals(listOf(Market.US, Market.FR, Market.JP), markets)
            } finally {
                HttpRequest.httpClient = previousHttpClient
                mockHttpClient.close()
            }
        }

    private val marketsResponse =
        """
        {
            "markets": ["us", "FR", "jp"]
        }
        """.trimIndent()
}
