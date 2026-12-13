// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.pub

import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.models.ChapterUri
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import com.adamratzman.spotify.utils.Market
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpMethod
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ChapterApiOfflineTest {
    @Test
    fun getChapterUsesChapterRouteAndParsesEmbeddedAudiobook(): TestResult =
        runTestOnDefaultDispatcher {
            withMockCatalogApi(
                MockEngine { request ->
                    assertEquals(HttpMethod.Get, request.method)
                    assertEquals("/v1/chapters/first", request.url.encodedPath)
                    assertEquals("US", request.url.parameters["market"])
                    respond(chapterResponse("first", 1, audiobook = audiobookResponse("book")))
                },
            ) {
                val chapter = assertNotNull(catalogClient().chapters.getChapter("spotify:episode:first", Market.US))
                assertEquals(ChapterUri("first"), chapter.uri)
                assertEquals(1, chapter.chapterNumber)
                assertEquals("market", chapter.restrictions?.reason)
                assertEquals("book", chapter.audiobook.id)
                assertEquals("Book book", chapter.audiobook.name)
                assertEquals(emptyList(), chapter.availableMarkets)
                assertEquals(emptyList(), chapter.audiobook.availableMarkets)
                assertNull(chapter.resumePoint)
            }
        }

    @Test
    fun getChaptersPreservesNullSlotsAndRequestOrderUsingUserMarket(): TestResult =
        runTestOnDefaultDispatcher {
            withMockCatalogApi(
                MockEngine { request ->
                    assertEquals(HttpMethod.Get, request.method)
                    assertEquals("/v1/chapters", request.url.encodedPath)
                    assertEquals("second,missing,first", request.url.parameters["ids"])
                    assertNull(request.url.parameters["market"])
                    val book = audiobookResponse("book")
                    val second = chapterResponse("second", 2, resumePosition = 789, audiobook = book, markets = """["US"]""")
                    respond("""{"chapters":[$second,null,${chapterResponse("first", 1, audiobook = book)}]}""")
                },
            ) {
                val api = catalogClient(SpotifyScope.UserReadPlaybackPosition)
                val chapters = api.chapters.getChapters("spotify:episode:second", "missing", "first")
                assertEquals(listOf("second", null, "first"), chapters.map { it?.id })
                assertEquals(listOf(2, null, 1), chapters.map { it?.chapterNumber })
                assertEquals(listOf(Market.US), chapters.first()?.availableMarkets)
                assertEquals(789, chapters.first()?.resumePoint?.resumePositionMs)
                assertEquals("book", chapters.last()?.audiobook?.id)
            }
        }
}

internal fun chapterResponse(
    id: String,
    number: Int,
    resumePosition: Int? = null,
    audiobook: String? = null,
    markets: String? = null,
): String =
    """
    {
        "chapter_number": $number,
        "description": "A test chapter",
        "html_description": "<p>A test chapter</p>",
        "duration_ms": 1800000,
        "explicit": false,
        "external_urls": {},
        "href": "https://api.spotify.com/v1/episodes/$id",
        "id": "$id",
        "images": [],
        "is_playable": true,
        "languages": ["en"],
        "name": "Chapter $number",
        "release_date": "2023-01-01",
        "release_date_precision": "day",
        "restrictions": {"reason": "market"},
        ${markets?.let { """"available_markets": $it,""" }.orEmpty()}
        ${resumePosition?.let { """"resume_point": {"fully_played": false, "resume_position_ms": $it},""" }.orEmpty()}
        ${audiobook?.let { """"audiobook": $it,""" }.orEmpty()}
        "type": "chapter",
        "uri": "spotify:episode:$id"
    }
    """.trimIndent()
