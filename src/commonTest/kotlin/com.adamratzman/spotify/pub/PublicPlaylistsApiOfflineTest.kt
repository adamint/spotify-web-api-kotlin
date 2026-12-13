// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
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
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class PublicPlaylistsApiOfflineTest {
    @Test
    fun getPlaylistCoversUsesPlaylistImagesEndpointAndParsesImages(): TestResult =
        runTestOnDefaultDispatcher {
            val requestPaths = mutableListOf<String>()
            val previousHttpClient = HttpRequest.httpClient
            val mockHttpClient =
                HttpClient(
                    MockEngine { request ->
                        requestPaths += request.url.encodedPath
                        respond(playlistCoversResponse, HttpStatusCode.OK)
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

                val covers = api.playlists.getPlaylistCovers("spotify:playlist:playlist-1")

                assertEquals(listOf("/v1/playlists/playlist-1/images"), requestPaths)
                assertContentEquals(
                    listOf(
                        "https://cdn.example.com/playlist-1-640.jpg",
                        "https://cdn.example.com/playlist-1-300.jpg",
                    ),
                    covers.map { it.url },
                )
                assertEquals(640.0, covers[0].width)
                assertEquals(300.0, covers[1].height)
            } finally {
                HttpRequest.httpClient = previousHttpClient
                mockHttpClient.close()
            }
        }

    private val playlistCoversResponse =
        """
        [
            {
                "url": "https://cdn.example.com/playlist-1-640.jpg",
                "height": 640,
                "width": 640
            },
            {
                "url": "https://cdn.example.com/playlist-1-300.jpg",
                "height": 300,
                "width": 300
            }
        ]
        """.trimIndent()
}
