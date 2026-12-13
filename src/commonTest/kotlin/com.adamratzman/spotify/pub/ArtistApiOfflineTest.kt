// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ArtistApiOfflineTest {
    @Test
    fun getArtistAlbumsUsesEndpointAndParsesPagingAndAlbumData(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<RequestedEndpoint>()
            val previousHttpClient = HttpRequest.httpClient
            val mockHttpClient =
                HttpClient(
                    MockEngine { request ->
                        requests +=
                            RequestedEndpoint(
                                path = request.url.encodedPath,
                                limit = request.url.parameters["limit"],
                                offset = request.url.parameters["offset"],
                                market = request.url.parameters["market"],
                                includeGroups = request.url.parameters["include_groups"],
                            )
                        respond(artistAlbumsResponse, HttpStatusCode.OK)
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

                val albums =
                    api.artists.getArtistAlbums(
                        "spotify:artist:artist-1",
                        limit = 3,
                        offset = 2,
                        market = Market.US,
                        include =
                            arrayOf(
                                ArtistApi.AlbumInclusionStrategy.Album,
                                ArtistApi.AlbumInclusionStrategy.Single,
                            ),
                    )

                assertEquals(
                    listOf(RequestedEndpoint("/v1/artists/artist-1/albums", "3", "2", "US", "album,single")),
                    requests,
                )
                assertEquals(
                    "https://api.spotify.com/v1/artists/artist-1/albums?limit=3&offset=2&market=US&include_groups=album%2Csingle",
                    albums.href,
                )
                assertEquals(3, albums.limit)
                assertEquals(2, albums.offset)
                assertEquals(5, albums.total)
                assertEquals("https://api.spotify.com/v1/artists/artist-1/albums?limit=3&offset=5", albums.next)
                assertEquals("https://api.spotify.com/v1/artists/artist-1/albums?limit=3&offset=0", albums.previous)
                assertEquals(1, albums.items.size)
                assertEquals("album-1", albums.items.single().id)
                assertEquals("First album", albums.items.single().name)
                assertEquals(
                    "artist-1",
                    albums.items
                        .single()
                        .artists
                        .single()
                        .id,
                )
            } finally {
                HttpRequest.httpClient = previousHttpClient
                mockHttpClient.close()
            }
        }

    @Test
    fun getArtistsWithExactlyFiftyIdsUsesSingleArtistsEndpointRequest(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<RequestedBulkArtistsEndpoint>()
            val previousHttpClient = HttpRequest.httpClient
            val mockHttpClient =
                HttpClient(
                    MockEngine { request ->
                        requests +=
                            RequestedBulkArtistsEndpoint(
                                path = request.url.encodedPath,
                                ids = request.url.parameters["ids"],
                            )
                        respond(artistsResponse(requireNotNull(request.url.parameters["ids"]).split(",")), HttpStatusCode.OK)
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

                val artistIds = (1..50).map { "artist-$it" }
                val artists = api.artists.getArtists(*artistIds.toTypedArray())

                assertContentEquals(artistIds, artists.map { it?.id })
                assertEquals(
                    listOf(
                        RequestedBulkArtistsEndpoint(
                            path = "/v1/artists",
                            ids = artistIds.joinToString(","),
                        ),
                    ),
                    requests,
                )
            } finally {
                HttpRequest.httpClient = previousHttpClient
                mockHttpClient.close()
            }
        }

    @Test
    fun getArtistsWithFiftyOneIdsUsesOrderedChunkedRequests(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<RequestedBulkArtistsEndpoint>()
            val requestsMutex = Mutex()
            val previousHttpClient = HttpRequest.httpClient
            val mockHttpClient =
                HttpClient(
                    MockEngine { request ->
                        requestsMutex.withLock {
                            requests +=
                                RequestedBulkArtistsEndpoint(
                                    path = request.url.encodedPath,
                                    ids = request.url.parameters["ids"],
                                )
                        }
                        respond(artistsResponse(requireNotNull(request.url.parameters["ids"]).split(",")), HttpStatusCode.OK)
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

                val artistIds = (1..51).map { "artist-$it" }
                val artists = api.artists.getArtists(*artistIds.toTypedArray())
                val requestSnapshot = requestsMutex.withLock { requests.toList() }

                assertContentEquals(artistIds, artists.map { it?.id })
                assertEquals(2, requestSnapshot.size)
                assertTrue(requestSnapshot.all { it.path == "/v1/artists" })
                assertContentEquals(
                    listOf(
                        (1..50).joinToString(",") { "artist-$it" },
                        "artist-51",
                    ),
                    requestSnapshot.map { requireNotNull(it.ids) }.sortedByDescending { it.split(",").size },
                )
            } finally {
                HttpRequest.httpClient = previousHttpClient
                mockHttpClient.close()
            }
        }

    @Test
    fun getArtistTopTracksUsesArtistTopTracksEndpointAndParsesTracks(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<RequestedTopTracksEndpoint>()
            val previousHttpClient = HttpRequest.httpClient
            val mockHttpClient =
                HttpClient(
                    MockEngine { request ->
                        requests +=
                            RequestedTopTracksEndpoint(
                                path = request.url.encodedPath,
                                market = request.url.parameters["market"],
                            )
                        respond(artistTopTracksResponse, HttpStatusCode.OK)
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

                val topTracks = api.artists.getArtistTopTracks("spotify:artist:artist-1", Market.FR)

                assertEquals(
                    listOf(RequestedTopTracksEndpoint("/v1/artists/artist-1/top-tracks", "FR")),
                    requests,
                )
                assertContentEquals(listOf("track-1", "track-2"), topTracks.map { it.id })
                assertContentEquals(listOf("First top track", "Second top track"), topTracks.map { it.name })
                assertEquals(
                    "artist-1",
                    topTracks
                        .first()
                        .artists
                        .single()
                        .id,
                )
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
        val includeGroups: String?,
    )

    private data class RequestedBulkArtistsEndpoint(
        val path: String,
        val ids: String?,
    )

    private data class RequestedTopTracksEndpoint(
        val path: String,
        val market: String?,
    )

    private fun artistsResponse(ids: List<String>): String =
        """
        {
            "artists": [
                ${ids.joinToString(",") { artistResponse(it) }}
            ]
        }
        """.trimIndent()

    private fun artistResponse(id: String): String =
        """
        {
            "external_urls": {},
            "followers": {"href": null, "total": 42},
            "genres": ["test-genre"],
            "href": "https://api.spotify.com/v1/artists/$id",
            "id": "$id",
            "images": [],
            "name": "Artist $id",
            "popularity": 50,
            "type": "artist",
            "uri": "spotify:artist:$id"
        }
        """.trimIndent()

    private val artistTopTracksResponse =
        """
        {
            "tracks": [
                ${trackResponse("track-1", "First top track", "artist-1")},
                ${trackResponse("track-2", "Second top track", "artist-1")}
            ]
        }
        """.trimIndent()

    private fun trackResponse(
        id: String,
        name: String,
        artistId: String,
    ): String =
        """
        {
            "external_urls": {},
            "href": "https://api.spotify.com/v1/tracks/$id",
            "id": "$id",
            "uri": "spotify:track:$id",
            "album": {
                "album_type": "album",
                "external_urls": {},
                "href": "https://api.spotify.com/v1/albums/album-1",
                "id": "album-1",
                "uri": "spotify:album:album-1",
                "artists": [
                    {
                        "external_urls": {},
                        "href": "https://api.spotify.com/v1/artists/$artistId",
                        "id": "$artistId",
                        "uri": "spotify:artist:$artistId",
                        "name": "Artist $artistId",
                        "type": "artist"
                    }
                ],
                "images": [],
                "name": "Album one",
                "type": "album"
            },
            "artists": [
                {
                    "external_urls": {},
                    "href": "https://api.spotify.com/v1/artists/$artistId",
                    "id": "$artistId",
                    "uri": "spotify:artist:$artistId",
                    "name": "Artist $artistId",
                    "type": "artist"
                }
            ],
            "disc_number": 1,
            "duration_ms": 181000,
            "explicit": false,
            "name": "$name",
            "track_number": 1,
            "type": "track"
        }
        """.trimIndent()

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
