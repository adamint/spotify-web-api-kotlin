/* Spotify Web API, Kotlin Wrapper; MIT License, 2017-2023; Original author: Adam Ratzman */
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.priv

import com.adamratzman.spotify.SpotifyException.SpotifyScopesNeededException
import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.endpoints.client.LibraryType
import com.adamratzman.spotify.pub.audiobookResponse
import com.adamratzman.spotify.pub.catalogClient
import com.adamratzman.spotify.pub.catalogPage
import com.adamratzman.spotify.pub.withMockCatalogApi
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClientLibraryApiOfflineTest {
    @Test
    fun getSavedAudiobooksReturnsSimplifiedBooksInLibraryOrder(): TestResult = runTestOnDefaultDispatcher {
        val offsets = mutableListOf<String?>()
        withMockCatalogApi(MockEngine { request ->
            assertEquals(HttpMethod.Get, request.method)
            assertEquals("/v1/me/audiobooks", request.url.encodedPath)
            assertEquals("1", request.url.parameters["limit"])
            assertNull(request.url.parameters["market"])
            val offset = request.url.parameters["offset"].also { offsets += it }
            respond(if (offset == "3") {
                catalogPage(
                    listOf(audiobookResponse("second")),
                    offset = 3,
                    next = "https://api.spotify.com/v1/me/audiobooks?limit=1&offset=4"
                )
            } else {
                catalogPage(listOf(audiobookResponse("first")), offset = 4)
            })
        }) {
            val page = catalogClient(SpotifyScope.UserLibraryRead).library.getSavedAudiobooks(limit = 1, offset = 3)
            assertEquals(3, page.offset)
            val books = page.getAllItemsNotNull()
            assertEquals(listOf("second", "first"), books.map { it.id })
            assertEquals("spotify:audiobook:second", books.first().uri.uri)
        }
        assertEquals(listOf<String?>("3", "4"), offsets)
    }

    @Suppress("DEPRECATION")
    @Test
    fun audiobookLibraryOperationsUseGenericUriRoutes(): TestResult = runTestOnDefaultDispatcher {
        val requests = mutableListOf<Pair<HttpMethod, String>>()
        val uri = "spotify:audiobook:book"
        withMockCatalogApi(MockEngine { request ->
            requests += request.method to request.url.encodedPath
            assertEquals(uri, request.url.parameters["uris"])
            assertNull(request.url.parameters["ids"])
            if (request.method == HttpMethod.Get) respond("[true]") else respond("", HttpStatusCode.OK)
        }) {
            val library = catalogClient(SpotifyScope.UserLibraryRead, SpotifyScope.UserLibraryModify).library
            library.save(uri)
            library.add(LibraryType.Audiobook, "book")
            library.remove(LibraryType.Audiobook, uri)
            assertTrue(library.contains(LibraryType.Audiobook, "book"))
        }
        assertEquals(
            listOf(
                HttpMethod.Put to "/v1/me/library",
                HttpMethod.Put to "/v1/me/library",
                HttpMethod.Delete to "/v1/me/library",
                HttpMethod.Get to "/v1/me/library/contains"
            ),
            requests
        )
    }

    @Test
    fun audiobookLibraryRequiresReadAndModifyScopesBeforeSendingRequests(): TestResult = runTestOnDefaultDispatcher {
        withMockCatalogApi(MockEngine { error("Unexpected request: ${it.url}") }) {
            val uri = "spotify:audiobook:book"
            val read = catalogClient(SpotifyScope.UserLibraryRead).library
            val modify = catalogClient(SpotifyScope.UserLibraryModify).library

            for (call in listOf<suspend () -> Unit>({ modify.getSavedAudiobooks() }, { modify.contains(uri) })) {
                val error = assertFailsWith<SpotifyScopesNeededException> { call() }
                assertEquals(listOf(SpotifyScope.UserLibraryRead), error.missingScopes)
            }
            for (call in listOf<suspend () -> Unit>({ read.save(uri) }, { read.remove(uri) })) {
                val error = assertFailsWith<SpotifyScopesNeededException> { call() }
                assertEquals(listOf(SpotifyScope.UserLibraryModify), error.missingScopes)
            }
        }
    }
}
