/* Spotify Web API, Kotlin Wrapper; MIT License, 2017-2023; Original author: Adam Ratzman */
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.pub

import com.adamratzman.spotify.endpoints.pub.ArtistApi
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
import kotlin.test.assertEquals

class ArtistApiOfflineTest {
    @Test
    fun getArtistAlbumsUsesEndpointAndParsesPagingAndAlbumData(): TestResult = runTestOnDefaultDispatcher {
        val requests = mutableListOf<RequestedEndpoint>()
        val previousHttpClient = HttpRequest.httpClient
        val mockHttpClient = HttpClient(MockEngine { request ->
            requests += RequestedEndpoint(
                path = request.url.encodedPath,
                limit = request.url.parameters["limit"],
                offset = request.url.parameters["offset"],
                market = request.url.parameters["market"],
                includeGroups = request.url.parameters["include_groups"]
            )
            respond(artistAlbumsResponse, HttpStatusCode.OK)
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

            val albums = api.artists.getArtistAlbums(
                "spotify:artist:artist-1",
                limit = 3,
                offset = 2,
                market = Market.US,
                include = arrayOf(
                    ArtistApi.AlbumInclusionStrategy.Album,
                    ArtistApi.AlbumInclusionStrategy.Single
                )
            )

            assertEquals(
                listOf(RequestedEndpoint("/v1/artists/artist-1/albums", "3", "2", "US", "album,single")),
                requests
            )
            assertEquals(
                "https://api.spotify.com/v1/artists/artist-1/albums?limit=3&offset=2&market=US&include_groups=album%2Csingle",
                albums.href
            )
            assertEquals(3, albums.limit)
            assertEquals(2, albums.offset)
            assertEquals(5, albums.total)
            assertEquals("https://api.spotify.com/v1/artists/artist-1/albums?limit=3&offset=5", albums.next)
            assertEquals("https://api.spotify.com/v1/artists/artist-1/albums?limit=3&offset=0", albums.previous)
            assertEquals(1, albums.items.size)
            assertEquals("album-1", albums.items.single().id)
            assertEquals("First album", albums.items.single().name)
            assertEquals("artist-1", albums.items.single().artists.single().id)
        } finally {
            HttpRequest.httpClient = previousHttpClient
            mockHttpClient.close()
        }
    }

    private data class RequestedEndpoint(
        val path: String,
        val limit: String?,
        val offset: String?,
        val market: String?,
        val includeGroups: String?
    )

    private val artistAlbumsResponse =
        """
            {
                "href": "https://api.spotify.com/v1/artists/artist-1/albums?limit=3&offset=2&market=US&include_groups=album%2Csingle",
                "items": [
                    {
                        "album_type": "album",
                        "external_urls": {},
                        "href": "https://api.spotify.com/v1/albums/album-1",
                        "id": "album-1",
                        "uri": "spotify:album:album-1",
                        "artists": [
                            {
                                "external_urls": {},
                                "href": "https://api.spotify.com/v1/artists/artist-1",
                                "id": "artist-1",
                                "uri": "spotify:artist:artist-1",
                                "name": "Test Artist",
                                "type": "artist"
                            }
                        ],
                        "name": "First album",
                        "type": "album"
                    }
                ],
                "limit": 3,
                "next": "https://api.spotify.com/v1/artists/artist-1/albums?limit=3&offset=5",
                "offset": 2,
                "previous": "https://api.spotify.com/v1/artists/artist-1/albums?limit=3&offset=0",
                "total": 5
            }
        """.trimIndent()
}
