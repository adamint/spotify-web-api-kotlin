/* Spotify Web API, Kotlin Wrapper; MIT License, 2017-2023; Original author: Adam Ratzman */
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.pub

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

class BrowseApiOfflineTest {
    @Test
    fun getAvailableGenreSeedsUsesEndpointAndParsesGenres(): TestResult = runTestOnDefaultDispatcher {
        val requestPaths = mutableListOf<String>()
        val previousHttpClient = HttpRequest.httpClient
        val mockHttpClient = HttpClient(MockEngine { request ->
            val path = request.url.encodedPath
            requestPaths += path
            check(path == "/v1/recommendations/available-genre-seeds") {
                "Unexpected browse endpoint: $path"
            }
            respond("""{"genres":["alternative","pop","rock"]}""", HttpStatusCode.OK)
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

            assertEquals(listOf("alternative", "pop", "rock"), api.browse.getAvailableGenreSeeds())
            assertEquals(listOf("/v1/recommendations/available-genre-seeds"), requestPaths)
        } finally {
            HttpRequest.httpClient = previousHttpClient
            mockHttpClient.close()
        }
    }
}
