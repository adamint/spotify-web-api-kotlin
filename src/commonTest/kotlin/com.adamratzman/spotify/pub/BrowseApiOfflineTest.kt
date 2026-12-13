// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.pub

import com.adamratzman.spotify.SpotifyException.BadRequestException
import com.adamratzman.spotify.endpoints.pub.BrowseApi
import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import com.adamratzman.spotify.spotifyClientApi
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BrowseApiOfflineTest {
    @Test
    fun getAvailableGenreSeedsUsesEndpointAndParsesGenres(): TestResult =
        runTestOnDefaultDispatcher {
            val requestPaths = mutableListOf<String>()
            val engine =
                MockEngine { request ->
                    val path = request.url.encodedPath
                    requestPaths += path
                    check(path == "/v1/recommendations/available-genre-seeds") {
                        "Unexpected browse endpoint: $path"
                    }
                    respond("""{"genres":["alternative","pop","rock"]}""", HttpStatusCode.OK)
                }

            withMockBrowseApi(engine) { browse ->
                assertEquals(listOf("alternative", "pop", "rock"), browse.getAvailableGenreSeeds())
                assertEquals(listOf("/v1/recommendations/available-genre-seeds"), requestPaths)
            }
        }

    @Test
    fun getRecommendationsRejectsSixCombinedSeedsBeforeRequest(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<Url>()
            withMockBrowseApi(recommendationsEngine(requests)) { browse ->
                assertFailsWith<BadRequestException> {
                    browse.getRecommendations(
                        seedArtists = listOf("artist1", "artist2", "artist3"),
                        seedGenres = listOf("rock"),
                        seedTracks = listOf("track1", "track2"),
                    )
                }
                assertEquals(0, requests.size)
            }
        }

    @Test
    fun getRecommendationsSendsFiveCombinedSeeds(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<Url>()
            withMockBrowseApi(recommendationsEngine(requests)) { browse ->
                browse.getRecommendations(
                    seedArtists = listOf("artist1", "artist2"),
                    seedGenres = listOf("rock"),
                    seedTracks = listOf("track1", "track2"),
                )

                val url = requests.single()
                assertEquals("/v1/recommendations", url.encodedPath)
                assertEquals("artist1,artist2", url.parameters["seed_artists"])
                assertEquals("rock", url.parameters["seed_genres"])
                assertEquals("track1,track2", url.parameters["seed_tracks"])
            }
        }

    @Test
    fun getRecommendationsRejectsMissingSeedsBeforeRequest(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<Url>()
            withMockBrowseApi(recommendationsEngine(requests)) { browse ->
                assertFailsWith<BadRequestException> { browse.getRecommendations(seedArtists = emptyList()) }
                assertEquals(0, requests.size)
            }
        }

    private fun recommendationsEngine(requests: MutableList<Url>) =
        MockEngine { request ->
            requests += request.url
            respond("""{"seeds":[],"tracks":[]}""", HttpStatusCode.OK)
        }

    private suspend fun withMockBrowseApi(
        engine: MockEngine,
        block: suspend (BrowseApi) -> Unit,
    ) {
        val previousHttpClient = HttpRequest.httpClient
        val mockHttpClient =
            HttpClient(engine) {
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

            block(api.browse)
        } finally {
            HttpRequest.httpClient = previousHttpClient
            mockHttpClient.close()
            engine.close()
        }
    }
}
