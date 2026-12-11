/* Spotify Web API, Kotlin Wrapper; MIT License, 2017-2023; Original author: Adam Ratzman */
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.pub

import com.adamratzman.spotify.SpotifyClientApi
import com.adamratzman.spotify.assertFailsWithSuspend
import com.adamratzman.spotify.endpoints.pub.SearchApi
import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import com.adamratzman.spotify.spotifyClientApi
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

class SearchApiOfflineTest {
    @Test
    fun searchRejectsEmptySearchTypesBeforeAnyRequest(): TestResult = runTestOnDefaultDispatcher {
        var requests = 0
        withClient(handler = {
            requests++
            respond("{}", HttpStatusCode.OK)
        }) { api ->
            assertFailsWithSuspend<IllegalArgumentException> {
                api.search.search("Miles")
            }
        }

        assertEquals(0, requests)
    }

    @Test
    fun searchRejectsEpisodeWithoutMarketBeforeAnyRequest(): TestResult = runTestOnDefaultDispatcher {
        var requests = 0
        withClient(handler = {
            requests++
            respond("{}", HttpStatusCode.OK)
        }) { api ->
            assertFailsWithSuspend<IllegalArgumentException> {
                api.search.search("Miles", SearchApi.SearchType.Episode)
            }
        }

        assertEquals(0, requests)
    }

    private suspend fun withClient(
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
        block: suspend (SpotifyClientApi) -> Unit
    ) {
        val previousHttpClient = HttpRequest.httpClient
        val mockHttpClient = HttpClient(MockEngine(handler)) {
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
            block(api)
        } finally {
            HttpRequest.httpClient = previousHttpClient
            mockHttpClient.close()
        }
    }
}
