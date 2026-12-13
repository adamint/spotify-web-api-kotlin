// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.pub

import com.adamratzman.spotify.SpotifyException.BadRequestException
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import com.adamratzman.spotify.utils.Market
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CatalogBatchApiOfflineTest {
    @Test
    fun unavailableBatchFetchesSingleItemsInOrder(): TestResult =
        runTestOnDefaultDispatcher {
            for (status in listOf(HttpStatusCode.Forbidden, HttpStatusCode.NotFound)) {
                val paths = mutableListOf<String>()
                withMockCatalogApi(
                    MockEngine { request ->
                        val path = request.url.encodedPath.also { paths += it }
                        assertEquals("US", request.url.parameters["market"])
                        when (path) {
                            "/v1/audiobooks" -> {
                                assertEquals("second,missing,first", request.url.parameters["ids"])
                                respond(errorResponse(status), status)
                            }

                            "/v1/audiobooks/missing" -> {
                                respond(errorResponse(HttpStatusCode.NotFound), HttpStatusCode.NotFound)
                            }

                            "/v1/audiobooks/first", "/v1/audiobooks/second" -> {
                                respond(audiobookResponse(path.substringAfterLast('/'), chapters = catalogPage(emptyList())))
                            }

                            else -> {
                                error("Unexpected request: $path")
                            }
                        }
                    },
                ) {
                    val books = catalogClient().audiobooks.getAudiobooks("spotify:audiobook:second", "missing", "first", market = Market.US)
                    assertEquals(listOf("second", null, "first"), books.map { it?.id })
                }
                assertEquals(listOf("/v1/audiobooks", "/v1/audiobooks/second", "/v1/audiobooks/missing", "/v1/audiobooks/first"), paths)
            }
        }

    @Test
    fun invalidBatchDoesNotFallBack(): TestResult =
        runTestOnDefaultDispatcher {
            withMockCatalogApi(
                MockEngine { request ->
                    assertEquals("/v1/audiobooks", request.url.encodedPath)
                    respond(errorResponse(HttpStatusCode.BadRequest), HttpStatusCode.BadRequest)
                },
            ) {
                val error = assertFailsWith<BadRequestException> { catalogClient().audiobooks.getAudiobooks("invalid") }
                assertEquals(400, error.statusCode)
            }
        }

    @Test
    fun singleItemBadRequestDuringFallbackIsNotTreatedAsMissing(): TestResult =
        runTestOnDefaultDispatcher {
            withMockCatalogApi(
                MockEngine { request ->
                    val status =
                        when (request.url.encodedPath) {
                            "/v1/tracks" -> HttpStatusCode.Forbidden
                            "/v1/tracks/invalid" -> HttpStatusCode.BadRequest
                            else -> error("Unexpected request: ${request.url}")
                        }
                    respond(errorResponse(status), status)
                },
            ) {
                val error = assertFailsWith<BadRequestException> { catalogClient().tracks.getTracks("invalid") }
                assertEquals(400, error.statusCode)
            }
        }

    private fun errorResponse(status: HttpStatusCode): String = """{"error":{"status":${status.value},"message":"${status.description}"}}"""
}
