// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.pub

import com.adamratzman.spotify.SpotifyException.BadRequestException
import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import com.adamratzman.spotify.spotifyAppApi
import com.adamratzman.spotify.spotifyClientApi
import com.adamratzman.spotify.utils.Market
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class AudiobookApiOfflineTest {
    @Test
    fun catalogLookupsPreserveNonJsonHttpErrors(): TestResult =
        runTestOnDefaultDispatcher {
            withMockCatalogApi(
                MockEngine { request ->
                    when (request.url.encodedPath.substringAfterLast('/')) {
                        "restricted" -> respond("Forbidden", HttpStatusCode.Forbidden)
                        "bad-request" -> respond("Bad request", HttpStatusCode.BadRequest)
                        "missing" -> respond("Not found", HttpStatusCode.NotFound)
                        else -> error("Unexpected URL: ${request.url}")
                    }
                },
            ) {
                val api = catalogClient()
                val audiobookError =
                    assertFailsWith<BadRequestException> {
                        api.audiobooks.getAudiobook("restricted")
                    }
                val chapterError =
                    assertFailsWith<BadRequestException> {
                        api.chapters.getChapter("restricted")
                    }
                val badRequest =
                    assertFailsWith<BadRequestException> {
                        api.audiobooks.getAudiobook("bad-request")
                    }
                assertEquals(403, audiobookError.statusCode)
                assertEquals(403, chapterError.statusCode)
                assertEquals(400, badRequest.statusCode)
                assertNull(api.audiobooks.getAudiobook("missing"))
                assertNull(api.chapters.getChapter("missing"))
            }
        }

    @Test
    fun getAudiobookParsesCatalogFieldsAndFollowsEmbeddedChapters(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<Url>()
            withMockCatalogApi(
                MockEngine { request ->
                    assertEquals(HttpMethod.Get, request.method)
                    requests += request.url
                    respond(
                        when (request.url.encodedPath) {
                            "/v1/audiobooks/book" -> {
                                audiobookResponse(
                                    "book",
                                    chapters =
                                        catalogPage(
                                            listOf(chapterResponse("first", 1)),
                                            next = "https://api.spotify.com/v1/audiobooks/book/chapters?market=US&limit=1&offset=1",
                                        ),
                                )
                            }

                            "/v1/audiobooks/book/chapters" -> {
                                catalogPage(listOf(chapterResponse("second", 2)), offset = 1)
                            }

                            else -> {
                                error("Unexpected URL: ${request.url}")
                            }
                        },
                    )
                },
            ) {
                val api =
                    spotifyAppApi {
                        authorization { token = Token("app-token", "Bearer", 3600) }
                        options {
                            useCache = false
                            automaticRefresh = false
                        }
                    }.build()
                val audiobook = assertNotNull(api.audiobooks.getAudiobook("spotify:audiobook:book", Market.US))
                assertEquals("spotify:audiobook:book", audiobook.uri.uri)
                assertEquals("Test publisher", audiobook.publisher)
                assertEquals(listOf("Test author"), audiobook.authors.map { it.name })
                assertEquals(listOf("Test narrator"), audiobook.narrators.map { it.name })
                assertEquals(2, audiobook.totalChapters)
                assertEquals(emptyList(), audiobook.availableMarkets)
                assertEquals(listOf("first", "second"), audiobook.chapters.getAllItemsNotNull().map { it.id })
            }

            assertEquals(listOf("/v1/audiobooks/book", "/v1/audiobooks/book/chapters"), requests.map { it.encodedPath })
            assertEquals(listOf<String?>("US", "US"), requests.map { it.parameters["market"] })
            assertEquals("1", requests.last().parameters["offset"])
        }

    @Test
    fun getAudiobooksPreservesNullSlotsAndRequestOrder(): TestResult =
        runTestOnDefaultDispatcher {
            withMockCatalogApi(
                MockEngine { request ->
                    assertEquals(HttpMethod.Get, request.method)
                    assertEquals("/v1/audiobooks", request.url.encodedPath)
                    assertEquals("second,missing,first", request.url.parameters["ids"])
                    assertEquals("CA", request.url.parameters["market"])
                    val second = audiobookResponse("second", markets = """["US","CA"]""", chapters = catalogPage(emptyList()))
                    val first = audiobookResponse("first", chapters = catalogPage(emptyList()))
                    respond("""{"audiobooks":[$second,null,$first]}""")
                },
            ) {
                val api = catalogClient()
                val books = api.audiobooks.getAudiobooks("spotify:audiobook:second", "missing", "first", market = Market.CA)
                assertEquals(listOf("second", null, "first"), books.map { it?.id })
                assertEquals(listOf(Market.US, Market.CA), assertNotNull(books.first()).availableMarkets)
                assertEquals(emptyList(), assertNotNull(books.last()).availableMarkets)
            }
        }

    @Test
    fun getAudiobookChaptersUsesPagingLinksAndUserMarket(): TestResult =
        runTestOnDefaultDispatcher {
            val offsets = mutableListOf<String?>()
            val previous = "https://api.spotify.com/v1/audiobooks/book/chapters?limit=1&offset=0"
            withMockCatalogApi(
                MockEngine { request ->
                    assertEquals(HttpMethod.Get, request.method)
                    assertEquals("/v1/audiobooks/book/chapters", request.url.encodedPath)
                    assertEquals("1", request.url.parameters["limit"])
                    assertNull(request.url.parameters["market"])
                    val offset =
                        request.url.parameters["offset"]
                            .also { offsets += it }
                            ?.toInt()
                    respond(
                        if (offset == 1) {
                            catalogPage(listOf(chapterResponse("second", 2, resumePosition = 234)), offset = 1, previous = previous)
                        } else {
                            catalogPage(listOf(chapterResponse("first", 1)), offset = 0)
                        },
                    )
                },
            ) {
                val api = catalogClient(SpotifyScope.UserReadPlaybackPosition)
                val page = api.audiobooks.getAudiobookChapters("spotify:audiobook:book", limit = 1, offset = 1)
                assertEquals(1, page.limit)
                assertEquals(1, page.offset)
                val chapter = page.items.single()
                assertEquals(2, chapter.chapterNumber)
                assertEquals(234, chapter.resumePoint?.resumePositionMs)
                assertEquals(emptyList(), chapter.availableMarkets)
                assertNull(assertNotNull(page.getPrevious()).items.single().resumePoint)
            }
            assertEquals(listOf<String?>("1", "0"), offsets)
        }
}

internal suspend fun withMockCatalogApi(
    engine: MockEngine,
    block: suspend () -> Unit,
) {
    val previousHttpClient = HttpRequest.httpClient
    val mockHttpClient = HttpClient(engine) { expectSuccess = false }
    HttpRequest.httpClient = mockHttpClient
    try {
        block()
    } finally {
        HttpRequest.httpClient = previousHttpClient
        mockHttpClient.close()
    }
}

internal suspend fun catalogClient(vararg scopes: SpotifyScope) =
    spotifyClientApi {
        authorization { token = Token.from("user-token", null, scopes.toList(), expiresIn = 3600) }
        options {
            useCache = false
            automaticRefresh = false
        }
    }.build()

internal fun audiobookResponse(
    id: String,
    markets: String? = null,
    chapters: String? = null,
): String =
    """
    {
        "authors": [{"name": "Test author"}],
        "copyrights": [],
        "description": "A test audiobook",
        "html_description": "<p>A test audiobook</p>",
        "edition": "Unabridged",
        "explicit": false,
        "external_urls": {},
        "href": "https://api.spotify.com/v1/audiobooks/$id",
        "id": "$id",
        "images": [],
        "languages": ["en"],
        "media_type": "audio",
        "name": "Book $id",
        "narrators": [{"name": "Test narrator"}],
        "publisher": "Test publisher",
        "type": "audiobook",
        "uri": "spotify:audiobook:$id",
        ${markets?.let { """"available_markets": $it,""" }.orEmpty()}
        ${chapters?.let { """"chapters": $it,""" }.orEmpty()}
        "total_chapters": 2
    }
    """.trimIndent()

internal fun catalogPage(
    items: List<String>,
    offset: Int = 0,
    next: String? = null,
    previous: String? = null,
): String =
    """
    {
        "href": "https://api.spotify.com/v1/catalog?offset=$offset",
        "items": [${items.joinToString(",")}],
        "limit": ${items.size.coerceAtLeast(1)},
        "next": ${next?.let { "\"$it\"" }},
        "offset": $offset,
        "previous": ${previous?.let { "\"$it\"" }},
        "total": ${offset + items.size + if (next == null) 0 else 1}
    }
    """.trimIndent()
