// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.pub

import com.adamratzman.spotify.SpotifyException.BadRequestException
import com.adamratzman.spotify.SpotifyException.SpotifyScopesNeededException
import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.endpoints.pub.SearchApi.SearchType
import com.adamratzman.spotify.models.LocalTrackUri
import com.adamratzman.spotify.models.PlayableUri
import com.adamratzman.spotify.models.SearchFilter
import com.adamratzman.spotify.models.SearchFilterType
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import com.adamratzman.spotify.utils.Language
import com.adamratzman.spotify.utils.Market
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import kotlinx.coroutines.test.TestResult
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("DEPRECATION")
class EndpointAuditApiOfflineTest {
    @Test
    fun artistAlbumsUsesTheEndpointLimit(): TestResult =
        runTestOnDefaultDispatcher {
            val limits = mutableListOf<String?>()
            withMockCatalogApi(
                MockEngine {
                    assertEquals("/v1/artists/artist/albums", it.url.encodedPath)
                    limits += it.url.parameters["limit"]
                    respond(catalogPage(emptyList()))
                },
            ) {
                val artists = catalogClient().artists
                artists.getArtistAlbums("artist")
                artists.getArtistAlbums("artist", limit = 10)
                assertFailsWith<IllegalArgumentException> { artists.getArtistAlbums("artist", limit = 11) }
            }
            assertEquals(listOf(null, "10"), limits)
        }

    @Test
    fun episodesDoNotRequireResumePointScope(): TestResult =
        runTestOnDefaultDispatcher {
            withMockCatalogApi(
                MockEngine {
                    assertNull(it.url.parameters["market"])
                    when (it.url.encodedPath) {
                        "/v1/episodes/episode" -> respond("""{"error":{"status":404,"message":"Not found"}}""", HttpStatusCode.NotFound)
                        "/v1/episodes" -> respond("""{"episodes":[null]}""")
                        else -> error("Unexpected request: ${it.url}")
                    }
                },
            ) {
                val episodes = catalogClient().episodes
                assertNull(episodes.getEpisode("episode"))
                assertTrue(episodes.getEpisodes("episode").single() == null)
            }
        }

    @Test
    fun searchUsesTokenMarketBareTagsAndBoundedOffset(): TestResult =
        runTestOnDefaultDispatcher {
            val queries = mutableListOf<String?>()
            withMockCatalogApi(
                MockEngine {
                    queries += it.url.parameters["q"]
                    assertNull(it.url.parameters["locale"])
                    assertNull(it.url.parameters["market"])
                    if (it.url.parameters["type"] == "album") {
                        assertEquals("1000", it.url.parameters["offset"])
                        respond("""{"albums":${catalogPage(emptyList())}}""")
                    } else {
                        respond("""{"episodes":${catalogPage(emptyList())}}""")
                    }
                },
            ) {
                val search = catalogClient().search
                search.search("Episode", SearchType.Episode)
                search.searchEpisode("Typed episode")
                search.searchAlbum(
                    "Album",
                    listOf(SearchFilter(SearchFilterType.New, "ignored"), SearchFilter(SearchFilterType.Hipster, "ignored")),
                    offset = 1000,
                    language = Language.AA,
                )
                assertFailsWith<IllegalArgumentException> { search.searchAlbum("Album", offset = 1001) }
            }
            assertEquals(listOf<String?>("Episode", "Typed episode", "Album tag:new tag:hipster"), queries)
        }

    @Test
    fun legacyFollowCheckRejectsMultipleIdsEvenWithBulkEnabled(): TestResult =
        runTestOnDefaultDispatcher {
            withMockCatalogApi(MockEngine { error("Unexpected request: ${it.url}") }) {
                assertFailsWith<BadRequestException> { catalogClient().following.areFollowingPlaylist("mix", "one", "two") }
            }
        }

    @Test
    fun browseDoesNotSendUnlistedParametersAndUsesRecommendationLimit(): TestResult =
        runTestOnDefaultDispatcher {
            withMockCatalogApi(
                MockEngine {
                    assertNull(it.url.parameters["country"])
                    assertNull(it.url.parameters["timestamp"])
                    when (it.url.encodedPath) {
                        "/v1/browse/new-releases" -> {
                            assertNull(it.url.parameters["market"])
                            respond("""{"albums":${catalogPage(emptyList())}}""")
                        }

                        "/v1/browse/featured-playlists" -> {
                            respond("""{"message":"Featured","playlists":${catalogPage(emptyList())}}""")
                        }

                        "/v1/recommendations" -> {
                            assertNull(it.url.parameters["limit"])
                            assertEquals("US", it.url.parameters["market"])
                            respond("""{"tracks":[],"seeds":[]}""")
                        }

                        else -> {
                            error("Unexpected request: ${it.url}")
                        }
                    }
                },
            ) {
                val browse = catalogClient().browse
                browse.getNewReleases(market = Market.US)
                browse.getFeaturedPlaylists(market = Market.US, timestamp = 0)
                browse.getRecommendations(seedArtists = listOf("artist"), market = Market.US)
                assertFailsWith<IllegalArgumentException> {
                    browse.getRecommendations(seedArtists = listOf("artist"), limit = 101)
                }
            }
        }

    @Test
    fun playlistWritesChunkInOrderAndRejectInvalidInput(): TestResult =
        runTestOnDefaultDispatcher {
            val calls = mutableListOf<Triple<HttpMethod, String?, List<String>>>()
            withMockCatalogApi(
                MockEngine {
                    assertEquals("/v1/playlists/mix/items", it.url.encodedPath)
                    val body = Json.parseToJsonElement((it.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()).jsonObject
                    calls +=
                        Triple(
                            it.method,
                            body["position"]?.jsonPrimitive?.content,
                            body.getValue("uris").jsonArray.map { uri ->
                                uri.jsonPrimitive.content
                            },
                        )
                    respond("""{"snapshot_id":"s${calls.size}"}""", HttpStatusCode.OK)
                },
            ) {
                val playlists = catalogClient(SpotifyScope.PlaylistModifyPublic).playlists
                val uris = Array(101) { PlayableUri("spotify:track:track$it") }
                playlists.addPlayablesToClientPlaylist("mix", *uris, position = 3)
                playlists.replaceClientPlaylistPlayables("mix", *uris)
                val raw = uris.map { it.uri }
                assertEquals(
                    listOf(
                        Triple(HttpMethod.Post, "3", raw.take(100)),
                        Triple(HttpMethod.Post, "103", raw.drop(100)),
                        Triple(HttpMethod.Put, null, raw.take(100)),
                        Triple(HttpMethod.Post, null, raw.drop(100)),
                    ),
                    calls,
                )
                val local = LocalTrackUri("spotify:local:artist:album:title:123")
                assertFailsWith<IllegalArgumentException> { playlists.addPlayablesToClientPlaylist("mix", local) }
                assertFailsWith<IllegalArgumentException> { playlists.replaceClientPlaylistPlayables("mix", *uris, local) }
                assertFailsWith<IllegalArgumentException> { playlists.createClientPlaylist("Mix", collaborative = true) }
                assertEquals(4, calls.size)
            }
        }

    @Test
    fun playlistAddReturnsTheLastSnapshot(): TestResult =
        runTestOnDefaultDispatcher {
            var requests = 0
            withMockCatalogApi(
                MockEngine {
                    assertEquals(HttpMethod.Post, it.method)
                    assertEquals("/v1/playlists/mix/items", it.url.encodedPath)
                    respond("""{"snapshot_id":"s${++requests}"}""")
                },
            ) {
                val playlists = catalogClient(SpotifyScope.PlaylistModifyPublic).playlists
                val uris = Array(101) { PlayableUri("spotify:track:track$it") }
                val snapshot = playlists.addPlayablesToClientPlaylistWithSnapshot("mix", *uris)
                assertEquals("s2", snapshot.snapshotId)
            }
        }

    @Test
    fun playlistReadsOptInToEpisodesWithoutChangingDefault(): TestResult =
        runTestOnDefaultDispatcher {
            val additionalTypes = mutableListOf<String?>()
            withMockCatalogApi(
                MockEngine {
                    additionalTypes += it.url.parameters["additional_types"]
                    when (it.url.encodedPath) {
                        "/v1/playlists/mix/items" -> {
                            assertEquals("100", it.url.parameters["limit"])
                            respond(catalogPage(emptyList()))
                        }

                        "/v1/playlists/mix" -> {
                            respond("""{"error":{"status":404,"message":"Not found"}}""", HttpStatusCode.NotFound)
                        }

                        else -> {
                            error("Unexpected request: ${it.url}")
                        }
                    }
                },
            ) {
                val playlists = catalogClient().playlists
                playlists.getPlaylistItems("mix", limit = 100)
                playlists.getPlaylistItems("mix", limit = 100, includeEpisodes = true)
                playlists.getPlaylist("mix", includeEpisodes = true)
            }
            assertEquals(listOf(null, "track,episode", "track,episode"), additionalTypes)
        }

    @Test
    fun playerSendsPlaybackPositionAndRecentlyPlayedMarket(): TestResult =
        runTestOnDefaultDispatcher {
            val bodies = mutableListOf<JsonElement>()
            withMockCatalogApi(
                MockEngine {
                    when (it.url.encodedPath) {
                        "/v1/me/player/play" -> {
                            assertEquals(HttpMethod.Put, it.method)
                            bodies += Json.parseToJsonElement((it.body as OutgoingContent.ByteArrayContent).bytes().decodeToString())
                            respond("", HttpStatusCode.NoContent)
                        }

                        "/v1/me/player/recently-played" -> {
                            assertEquals("US", it.url.parameters["market"])
                            respond("""{"href":"","limit":20,"items":[],"cursors":{"before":"0","after":"1"}}""")
                        }

                        else -> {
                            error("Unexpected request: ${it.url}")
                        }
                    }
                },
            ) {
                val player = catalogClient(SpotifyScope.UserReadRecentlyPlayed, SpotifyScope.UserModifyPlaybackState).player
                player.getRecentlyPlayed(market = Market.US)
                player.startPlayback(playlistId = "mix", offsetIndex = 2, positionMs = 500L)
                player.resume(positionMs = 0L)
            }
            assertEquals(
                listOf(
                    Json.parseToJsonElement("""{"context_uri":"spotify:playlist:mix","offset":{"position":2},"position_ms":500}"""),
                    Json.parseToJsonElement("""{"position_ms":0}"""),
                ),
                bodies,
            )
        }

    @Test
    fun playerChecksQueueScopeAndRejectsContextlessOffsetAndLocalQueueItem(): TestResult =
        runTestOnDefaultDispatcher {
            withMockCatalogApi(
                MockEngine {
                    assertEquals(HttpMethod.Get, it.method)
                    assertEquals("/v1/me/player/queue", it.url.encodedPath)
                    respond("""{"queue":[]}""")
                },
            ) {
                catalogClient(SpotifyScope.UserReadPlaybackState).player.getUserQueue()
                assertFailsWith<SpotifyScopesNeededException> {
                    catalogClient(SpotifyScope.UserReadCurrentlyPlaying).player.getUserQueue()
                }
                val player = catalogClient(SpotifyScope.UserModifyPlaybackState).player
                assertFailsWith<IllegalArgumentException> {
                    player.startPlayback(offsetIndex = 0, playableUrisToPlay = listOf(PlayableUri("spotify:track:track")))
                }
                assertFailsWith<IllegalArgumentException> {
                    player.addItemToEndOfQueue(LocalTrackUri("spotify:local:artist:album:title:123"))
                }
            }
        }
}
