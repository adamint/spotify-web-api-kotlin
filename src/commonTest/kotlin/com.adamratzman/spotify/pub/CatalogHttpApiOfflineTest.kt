// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.pub

import com.adamratzman.spotify.SpotifyClientApi
import com.adamratzman.spotify.SpotifyException.BadRequestException
import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import com.adamratzman.spotify.spotifyClientApi
import com.adamratzman.spotify.utils.Market
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CatalogHttpApiOfflineTest {
    @Test
    fun responsesWithoutMaxAgeAreNotCached(): TestResult =
        runTestOnDefaultDispatcher {
            for (directive in listOf("private", "no-cache", "no-store", "s-maxage=60", "no-store, max-age=60")) {
                var requests = 0
                withClient(handler = {
                    requests++
                    respond("""{"tracks":[null]}""", headers = headersOf(HttpHeaders.CacheControl, directive))
                }) { api ->
                    repeat(2) { assertEquals(listOf(null), api.tracks.getTracks("test")) }
                }
                assertEquals(2, requests, directive)
            }
        }

    @Test
    fun responsesWithMaxAgeAreCached(): TestResult =
        runTestOnDefaultDispatcher {
            var requests = 0
            withClient(handler = {
                requests++
                respond("""{"tracks":[null]}""", headers = headersOf(HttpHeaders.CacheControl, "private, max-age=60"))
            }) { api ->
                repeat(2) { assertEquals(listOf(null), api.tracks.getTracks("test")) }
            }
            assertEquals(1, requests)
        }

    @Test
    fun batchTrackErrorRetainsSpotifyStatusAndMessage(): TestResult =
        runTestOnDefaultDispatcher {
            assertInvalidId { it.tracks.getTracks("invalid-id") }
        }

    @Test
    fun batchShowErrorRetainsSpotifyStatusAndMessage(): TestResult =
        runTestOnDefaultDispatcher {
            assertInvalidId { it.shows.getShows("invalid-id", market = Market.US) }
        }

    @Test
    fun rateLimitErrorRetainsSpotifyStatusAndMessageWhenRetriesAreDisabled(): TestResult =
        runTestOnDefaultDispatcher {
            for (expectSuccess in listOf(false, true)) {
                withClient(expectSuccess, handler = {
                    respond(
                        """{"error":{"status":429,"message":"Too many requests"}}""",
                        HttpStatusCode.TooManyRequests,
                        headersOf(HttpHeaders.RetryAfter, "2"),
                    )
                }) { api ->
                    val error = assertFailsWith<BadRequestException> { api.tracks.getTracks("test") }
                    assertEquals(429, error.statusCode)
                    assertContains(error.message.orEmpty(), "Too many requests")
                }
            }
        }

    private suspend fun assertInvalidId(request: suspend (SpotifyClientApi) -> Unit) {
        for (status in listOf(HttpStatusCode.OK, HttpStatusCode.BadRequest)) {
            for (expectSuccess in listOf(false, true)) {
                withClient(expectSuccess, handler = {
                    respond(
                        """{"error":{"status":400,"message":"Invalid base62 id"}}""",
                        status,
                        headersOf(HttpHeaders.CacheControl, "max-age=60"),
                    )
                }) { api ->
                    repeat(2) {
                        val error = assertFailsWith<BadRequestException> { request(api) }
                        assertEquals(400, error.statusCode)
                        assertContains(error.message.orEmpty(), "Invalid base62 id")
                    }
                }
            }
        }
    }

    private suspend fun withClient(
        expectSuccess: Boolean = false,
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
        block: suspend (SpotifyClientApi) -> Unit,
    ) {
        val previous = HttpRequest.httpClient
        val client = HttpClient(MockEngine(handler)) { this.expectSuccess = expectSuccess }
        HttpRequest.httpClient = client
        try {
            block(
                spotifyClientApi {
                    authorization { token = Token("test-token", "Bearer", 3600) }
                    options {
                        automaticRefresh = false
                        retryWhenRateLimited = false
                    }
                }.build(),
            )
        } finally {
            HttpRequest.httpClient = previous
            client.close()
        }
    }
}
