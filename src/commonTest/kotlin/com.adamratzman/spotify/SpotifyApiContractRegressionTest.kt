// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify

import com.adamratzman.spotify.endpoints.client.LibraryType
import com.adamratzman.spotify.endpoints.client.SpotifyPlayablePositions
import com.adamratzman.spotify.endpoints.pub.SearchApi
import com.adamratzman.spotify.http.HttpHeader
import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.http.HttpRequestMethod
import com.adamratzman.spotify.models.Album
import com.adamratzman.spotify.models.Playlist
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.models.serialization.nonstrictJson
import com.adamratzman.spotify.models.toTrackUri
import com.adamratzman.spotify.utils.Market
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.ByteArrayContent
import io.ktor.http.headersOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestResult
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpotifyApiContractRegressionTest {
    @Test
    fun playlistRequestsUseCurrentRoutesAndPayloadNames(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<RecordedRequest>()
            withClient(
                scopes = listOf(SpotifyScope.PlaylistModifyPublic),
                handler = { request ->
                    requests += request.record()
                    when {
                        request.url.encodedPath == "/v1/me/playlists" -> respond(playlistFixture)
                        request.method == HttpMethod.Get -> respond(playlistItemsFixture)
                        else -> respond("""{"snapshot_id":"snapshot"}""")
                    }
                },
            ) { api ->
                api.playlists.createClientPlaylist("name")
                api.playlists.getPlaylistItems("playlist", limit = 10, offset = 2, market = Market.US)
                api.playlists.addPlayableToClientPlaylist("playlist", "track".toTrackUri(), position = 3)
                api.playlists.reorderClientPlaylistPlayables("playlist", 1, insertionPoint = 0)
                api.playlists.removePlayableFromClientPlaylist(
                    "playlist",
                    "track".toTrackUri(),
                    SpotifyPlayablePositions(0),
                )
            }

            assertEquals(HttpMethod.Post, requests[0].method)
            assertEquals("/v1/me/playlists", requests[0].path)
            assertTrue(requests[0].body.orEmpty().contains("\"name\":\"name\""))

            assertEquals(HttpMethod.Get, requests[1].method)
            assertEquals("/v1/playlists/playlist/items", requests[1].path)
            assertEquals("10", requests[1].query["limit"])
            assertEquals("2", requests[1].query["offset"])
            assertEquals("US", requests[1].query["market"])

            assertEquals(HttpMethod.Post, requests[2].method)
            assertEquals("/v1/playlists/playlist/items", requests[2].path)
            assertTrue(requests[2].body.orEmpty().contains("\"position\":3"))

            assertEquals(HttpMethod.Put, requests[3].method)
            assertEquals("/v1/playlists/playlist/items", requests[3].path)

            assertEquals(HttpMethod.Delete, requests[4].method)
            assertEquals("/v1/playlists/playlist/items", requests[4].path)
            assertTrue(requests[4].body.orEmpty().contains("\"items\""))
            assertTrue(!requests[4].body.orEmpty().contains("\"tracks\""))
        }

    @Test
    fun playlistModelsAcceptCurrentAndLegacyFieldNames(): TestResult =
        runTestOnDefaultDispatcher {
            withClient(handler = { respond(playlistFixture) }) { api ->
                val playlist = api.playlists.getPlaylist("playlist")
                assertNotNull(playlist)
                val items = assertNotNull(playlist.items)
                assertEquals(items, playlist.tracks)
                assertEquals(
                    items.items
                        .single()
                        .item,
                    items.items
                        .single()
                        .track,
                )
            }

            val legacy =
                nonstrictJson.decodeFromString<Playlist>(
                    playlistFixture
                        .replaceFirst("\"items\":{", "\"tracks\":{")
                        .replaceFirst("\"item\":{", "\"track\":{"),
                )
            val legacyItems = assertNotNull(legacy.items)
            assertEquals(1, legacyItems.total)
            assertEquals(
                "track",
                legacyItems.items
                    .single()
                    .item
                    ?.id,
            )
            val serialized = nonstrictJson.encodeToString(Playlist.serializer(), legacy)
            assertTrue(serialized.contains("\"items\":"))
            assertTrue(serialized.contains("\"item\":"))
            assertTrue(!serialized.contains("\"tracks\":"))
            assertTrue(!serialized.contains("\"track\":"))

            val both =
                nonstrictJson.decodeFromString<Playlist>(
                    playlistFixture.replace(
                        "\"type\": \"playlist\"",
                        "\"tracks\": $playlistItemsFixture, \"type\": \"playlist\"",
                    ),
                )
            assertEquals(1, assertNotNull(both.items).total)
        }

    @Test
    fun editorialPlaylistDetailsDeserializeWithoutItems() {
        val playlist = nonstrictJson.decodeFromString<Playlist>(editorialPlaylistFixture)

        assertEquals("editorial", playlist.id)
        assertNull(playlist.items)
        assertNull(playlist.tracks)
    }

    @Test
    fun businessCompatibilityRoutesRemainAvailable(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<RecordedRequest>()
            withClient(
                scopes = listOf(SpotifyScope.PlaylistModifyPublic, SpotifyScope.PlaylistModifyPrivate),
                handler = { request ->
                    requests += request.record()
                    if (request.method == HttpMethod.Post) {
                        respond(playlistFixture)
                    } else {
                        respond("", HttpStatusCode.NoContent)
                    }
                },
            ) { api ->
                api.playlists.createClientPlaylist("name", user = "business-user")
                api.following.followPlaylist("playlist", followPublicly = false)
            }

            assertEquals(HttpMethod.Post, requests[0].method)
            assertEquals("/v1/users/business-user/playlists", requests[0].path)
            assertEquals(HttpMethod.Put, requests[1].method)
            assertEquals("/v1/playlists/playlist/followers", requests[1].path)
            assertEquals("""{"public": false}""", requests[1].body)
        }

    @Test
    fun genericLibraryOperationsUseUrisQueryAndFortyItemChunks(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<RecordedRequest>()
            withClient(
                scopes =
                    listOf(
                        SpotifyScope.UserLibraryModify,
                        SpotifyScope.UserLibraryRead,
                        SpotifyScope.UserFollowModify,
                        SpotifyScope.UserFollowRead,
                    ),
                handler = { request ->
                    requests += request.record()
                    if (request.method == HttpMethod.Get) {
                        val count =
                            request.url.parameters["uris"]!!
                                .split(",")
                                .size
                        respond(List(count) { it % 2 == 0 }.joinToString(prefix = "[", postfix = "]"))
                    } else {
                        respond("", HttpStatusCode.NoContent)
                    }
                },
            ) { api ->
                api.library.save("spotify:track:track", "spotify:artist:artist")
                api.library.remove("spotify:album:album")
                assertEquals(listOf(true, false), api.library.contains("spotify:track:track", "spotify:artist:artist"))
                api.spotifyApiOptions.allowBulkRequests = true
                val uris = (0..40).map { "spotify:track:track$it" }.toTypedArray()
                assertEquals(41, api.library.contains(*uris).size)
            }

            assertEquals(HttpMethod.Put, requests[0].method)
            assertEquals("/v1/me/library", requests[0].path)
            assertEquals("spotify:track:track,spotify:artist:artist", requests[0].query["uris"])
            assertEquals(HttpMethod.Delete, requests[1].method)
            assertEquals("spotify:album:album", requests[1].query["uris"])
            assertEquals("/v1/me/library/contains", requests[2].path)
            assertEquals(listOf(1, 40), requests.drop(3).map { it.query["uris"]!!.split(",").size }.sorted())
        }

    @Test
    fun libraryOperationsRequireScopesBeforeSendingRequests(): TestResult =
        runTestOnDefaultDispatcher {
            var requests = 0
            withClient(handler = {
                requests++
                respond("", HttpStatusCode.NoContent)
            }) { api ->
                assertFailsWith<SpotifyException.SpotifyScopesNeededException> {
                    api.library.save("spotify:track:track")
                }
            }
            assertEquals(0, requests)
        }

    @Test
    fun followingOperationsForwardToGenericLibraryRoutes(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<RecordedRequest>()
            withClient(
                scopes =
                    listOf(
                        SpotifyScope.UserFollowModify,
                        SpotifyScope.UserFollowRead,
                        SpotifyScope.PlaylistModifyPublic,
                        SpotifyScope.PlaylistReadPrivate,
                    ),
                handler = { request ->
                    requests += request.record()
                    if (request.method == HttpMethod.Get) respond("[true]") else respond("", HttpStatusCode.NoContent)
                },
            ) { api ->
                api.following.followArtist("artist")
                api.following.unfollowUser("user")
                assertTrue(api.following.isFollowingArtists("artist").single())
                api.following.followPlaylist("playlist")
            }

            assertEquals(
                listOf(
                    "spotify:artist:artist",
                    "spotify:user:user",
                    "spotify:artist:artist",
                    "spotify:playlist:playlist",
                ),
                requests.map { it.query["uris"] },
            )
            assertEquals(
                listOf("/v1/me/library", "/v1/me/library", "/v1/me/library/contains", "/v1/me/library"),
                requests.map { it.path },
            )
        }

    @Test
    fun followingChecksUsePlaylistAndLibraryContainsRoutes(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<FollowingCheckRequest>()
            withClient(
                scopes = listOf(SpotifyScope.UserFollowRead, SpotifyScope.PlaylistReadPrivate),
                handler = { request ->
                    requests +=
                        FollowingCheckRequest(
                            path = request.url.encodedPath,
                            query =
                                request.url.parameters
                                    .entries()
                                    .associate { it.key to it.value.single() },
                            authorization = request.headers[HttpHeaders.Authorization],
                        )

                    when (val uris = request.url.parameters["uris"]) {
                        null -> {
                            if (request.url.encodedPath == "/v1/playlists/playlist/followers/contains") {
                                respond("[true]")
                            } else {
                                error("Unexpected following endpoint without uris query: ${request.url.encodedPath}")
                            }
                        }

                        "spotify:playlist:playlist" -> {
                            respond("[false]")
                        }

                        "spotify:user:user-1,spotify:user:user-2" -> {
                            respond("[true,false]")
                        }

                        "spotify:artist:artist-1,spotify:artist:artist-2" -> {
                            respond("[false,true]")
                        }

                        else -> {
                            error("Unexpected following uris query: $uris")
                        }
                    }
                },
            ) { api ->
                assertTrue(api.following.isFollowingPlaylist("playlist", "user-1"))
                assertEquals(false, api.following.isFollowingPlaylist("playlist"))
                assertEquals(
                    listOf(true, false),
                    api.following.isFollowingUsers("user-1", "spotify:user:user-2"),
                )
                assertEquals(
                    listOf(false, true),
                    api.following.isFollowingArtists("artist-1", "spotify:artist:artist-2"),
                )
            }

            assertEquals(
                listOf(
                    FollowingCheckRequest(
                        path = "/v1/playlists/playlist/followers/contains",
                        query = mapOf("ids" to "user-1"),
                        authorization = "Bearer test-token",
                    ),
                    FollowingCheckRequest(
                        path = "/v1/me/library/contains",
                        query = mapOf("uris" to "spotify:playlist:playlist"),
                        authorization = "Bearer test-token",
                    ),
                    FollowingCheckRequest(
                        path = "/v1/me/library/contains",
                        query = mapOf("uris" to "spotify:user:user-1,spotify:user:user-2"),
                        authorization = "Bearer test-token",
                    ),
                    FollowingCheckRequest(
                        path = "/v1/me/library/contains",
                        query = mapOf("uris" to "spotify:artist:artist-1,spotify:artist:artist-2"),
                        authorization = "Bearer test-token",
                    ),
                ),
                requests,
            )
        }

    @Test
    fun searchSupportsBestMatchAndPersonalFieldOmissions(): TestResult =
        runTestOnDefaultDispatcher {
            var request: RecordedRequest? = null
            withClient(handler = {
                request = it.record()
                respond(searchFixture)
            }) { api ->
                val result =
                    api.search.search(
                        "Miles",
                        SearchApi.SearchType.Track,
                        SearchApi.SearchType.Artist,
                        limit = 10,
                        bestMatch = true,
                    )
                assertEquals(
                    "track",
                    result.bestMatch
                        ?.items
                        ?.single()
                        ?.type,
                )
                assertEquals(
                    "track",
                    result.bestMatch
                        ?.items
                        ?.single()
                        ?.id,
                )
                assertEquals(
                    "track",
                    result.tracks
                        ?.items
                        ?.single()
                        ?.id,
                )
                assertEquals(
                    -1.0,
                    result.tracks
                        ?.items
                        ?.single()
                        ?.popularity,
                )
                assertEquals(
                    -1.0,
                    result.artists
                        ?.items
                        ?.single()
                        ?.popularity,
                )
            }

            assertEquals("true", request?.query?.get("best_match"))
            assertEquals("10", request?.query?.get("limit"))
            val album = nonstrictJson.decodeFromString<Album>(albumFixture)
            assertNull(album.label)
            assertEquals(-1.0, album.popularity)
            assertEquals("TEST", album.externalIds.single().id)
        }

    @Test
    fun playlistItemPagingFollowsCurrentItemsLinks(): TestResult =
        runTestOnDefaultDispatcher {
            val paths = mutableListOf<String>()
            withClient(handler = { request ->
                paths += request.url.encodedPath
                val next =
                    if (request.url.parameters["offset"] == "1") {
                        null
                    } else {
                        "https://api.spotify.com/v1/playlists/playlist/items?offset=1&limit=1"
                    }
                respond(playlistItemsFixture.replace("\"next\": null", "\"next\": ${next?.let { "\"$it\"" } ?: "null"}"))
            }) { api ->
                val items = api.playlists.getPlaylistItems("playlist", limit = 1, offset = 0).getAllItemsNotNull()
                assertEquals(2, items.size)
            }
            assertEquals(
                listOf("/v1/playlists/playlist/items", "/v1/playlists/playlist/items"),
                paths,
            )
        }

    @Test
    fun decemberRestoredPersonalMultiGetContractsHaveFixtures(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<RecordedRequest>()
            val responses =
                mapOf(
                    "/v1/albums" to """{"albums":[null]}""",
                    "/v1/artists" to """{"artists":[null]}""",
                    "/v1/episodes" to """{"episodes":[null]}""",
                    "/v1/shows" to """{"shows":[null]}""",
                    "/v1/tracks" to """{"tracks":[null]}""",
                )

            withClient(handler = { request ->
                requests += request.record()
                respond(responses.getValue(request.url.encodedPath))
            }) { api ->
                assertNull(api.albums.getAlbums("album").single())
                assertNull(api.artists.getArtists("artist").single())
                assertNull(api.episodes.getEpisodes("episode", market = Market.US).single())
                assertNull(api.shows.getShows("show", market = Market.US).single())
                assertNull(api.tracks.getTracks("track").single())
            }

            assertEquals(
                listOf("/v1/albums", "/v1/artists", "/v1/episodes", "/v1/shows", "/v1/tracks"),
                requests.map { it.path },
            )
            assertTrue(requests.all { it.method == HttpMethod.Get })
            assertEquals(listOf("album", "artist", "episode", "show", "track"), requests.map { it.query["ids"] })
            assertEquals(listOf(null, null, "US", "US", null), requests.map { it.query["market"] })

            val audiobookEnvelope =
                nonstrictJson.parseToJsonElement("""{"audiobooks":[null]}""").jsonObject
            val chapterEnvelope =
                nonstrictJson.parseToJsonElement("""{"chapters":[null]}""").jsonObject
            assertTrue("audiobooks" in audiobookEnvelope)
            assertTrue("chapters" in chapterEnvelope)
        }

    @Test
    @Suppress("DEPRECATION")
    fun compatibilityForwardersPreserveFiftyItemRequests(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<RecordedRequest>()
            withClient(
                scopes =
                    listOf(
                        SpotifyScope.UserLibraryRead,
                        SpotifyScope.UserLibraryModify,
                        SpotifyScope.UserFollowRead,
                        SpotifyScope.UserFollowModify,
                    ),
                allowBulkRequests = false,
                handler = { request ->
                    requests += request.record()
                    if (request.method == HttpMethod.Get) {
                        val count =
                            request.url.parameters["uris"]!!
                                .split(",")
                                .size
                        respond((1..count).joinToString(prefix = "[", postfix = "]") { "true" })
                    } else {
                        respond("")
                    }
                },
            ) { api ->
                listOf(40, 41, 50).forEach { size ->
                    val ids = (1..size).map { "track$it" }.toTypedArray()
                    assertEquals(size, api.library.contains(LibraryType.Track, *ids).size)
                }

                assertFailsWith<SpotifyException.BadRequestException> {
                    api.library.contains(*(1..41).map { "spotify:track:track$it" }.toTypedArray())
                }

                val trackIds = (1..50).map { "track$it" }.toTypedArray()
                api.library.add(LibraryType.Track, *trackIds)
                api.library.remove(LibraryType.Track, *trackIds)

                val userIds = (1..50).map { "user$it" }.toTypedArray()
                assertEquals(50, api.following.isFollowingUsers(*userIds).size)
                api.following.followUsers(*userIds)
                api.following.unfollowUsers(*userIds)

                val artistIds = (1..50).map { "artist$it" }.toTypedArray()
                assertEquals(50, api.following.isFollowingArtists(*artistIds).size)
                api.following.followArtists(*artistIds)
                api.following.unfollowArtists(*artistIds)
            }

            assertEquals(9, requests.count { it.method == HttpMethod.Get })
            assertEquals(6, requests.count { it.method == HttpMethod.Put })
            assertEquals(6, requests.count { it.method == HttpMethod.Delete })
            assertTrue(
                requests.all {
                    it.query
                        .getValue("uris")
                        .split(",")
                        .size <= 40
                },
            )
        }

    @Test
    fun quotaErrorsPreserveSpotifyReason(): TestResult =
        runTestOnDefaultDispatcher {
            for (expectSuccess in listOf(false, true)) {
                var requests = 0
                withClient(expectSuccess = expectSuccess, handler = {
                    if (++requests == 1) {
                        respond(
                            """{"error":{"status":429,"message":"Too many requests","reason":"QUOTA_EXCEEDED"}}""",
                            HttpStatusCode.TooManyRequests,
                            headersOf(HttpHeaders.RetryAfter, "0"),
                        )
                    } else {
                        respond(searchFixture)
                    }
                }) { api ->
                    val error =
                        assertFailsWith<SpotifyException.BadRequestException> {
                            api.search.searchTrack("query")
                        }
                    assertEquals(429, error.statusCode)
                    assertEquals("QUOTA_EXCEEDED", error.reason)
                }
                assertEquals(1, requests)
            }
        }

    @Test
    fun rateLimitWithoutRetryAfterFailsInsteadOfGuessingADelay(): TestResult =
        runTestOnDefaultDispatcher {
            var requests = 0
            withClient(handler = {
                requests++
                if (requests == 1) {
                    respond(
                        """{"error":{"status":429,"message":"Too many requests"}}""",
                        HttpStatusCode.TooManyRequests,
                    )
                } else {
                    respond(searchFixture)
                }
            }) { api ->
                val error =
                    assertFailsWith<SpotifyException.BadRequestException> {
                        api.search.searchTrack("query")
                    }
                assertEquals(429, error.statusCode)
            }
            assertEquals(1, requests)
        }

    @Test
    fun rateLimitResponseExceptionWithoutRetryAfterFailsInsteadOfGuessingADelay(): TestResult =
        runTestOnDefaultDispatcher {
            var requests = 0
            withClient(expectSuccess = true, handler = {
                if (++requests == 1) {
                    respond(
                        """{"error":{"status":429,"message":"Too many requests"}}""",
                        HttpStatusCode.TooManyRequests,
                    )
                } else {
                    respond(searchFixture)
                }
            }) { api ->
                val error =
                    assertFailsWith<SpotifyException.BadRequestException> {
                        api.search.searchTrack("query")
                    }
                assertEquals(429, error.statusCode)
            }
            assertEquals(1, requests)
        }

    @Test
    fun rateLimitResponseExceptionRejectsInvalidRetryAfter(): TestResult =
        runTestOnDefaultDispatcher {
            for (retryAfter in listOf("-1", "invalid", Long.MAX_VALUE.toString())) {
                var requests = 0
                withClient(expectSuccess = true, handler = {
                    if (++requests == 1) {
                        respond(
                            """{"error":{"status":429,"message":"Too many requests"}}""",
                            HttpStatusCode.TooManyRequests,
                            headersOf(HttpHeaders.RetryAfter, retryAfter),
                        )
                    } else {
                        respond(searchFixture)
                    }
                }) { api ->
                    val error =
                        assertFailsWith<SpotifyException.BadRequestException> {
                            api.search.searchTrack("query")
                        }
                    assertEquals(429, error.statusCode)
                }
                assertEquals(1, requests)
            }
        }

    @Test
    fun storedRefreshTokenEnablesDefaultClientRefresh(): TestResult =
        runTestOnDefaultDispatcher {
            val api =
                spotifyClientApi(
                    clientId = "client-id",
                    clientSecret = "client-secret",
                    redirectUri = null,
                    authorization = SpotifyUserAuthorization(tokenString = "access-token", refreshTokenString = "refresh-token"),
                ).build()

            assertEquals("refresh-token", api.token.refreshToken)
            assertNotNull(api.spotifyApiOptions.refreshTokenProducer)
        }

    @Test
    fun storedRefreshTokenEnablesDefaultPkceRefreshWithoutClientSecret(): TestResult =
        runTestOnDefaultDispatcher {
            val api =
                spotifyClientPkceApi(
                    clientId = "client-id",
                    redirectUri = null,
                    authorization = SpotifyUserAuthorization(tokenString = "access-token", refreshTokenString = "refresh-token"),
                ).build()

            assertTrue(api.usesPkceAuth)
            assertEquals("refresh-token", api.token.refreshToken)
            assertNotNull(api.spotifyApiOptions.refreshTokenProducer)
        }

    @Test
    fun refreshTokenAloneBuildsClientApi(): TestResult =
        runTestOnDefaultDispatcher {
            for (pkce in listOf(false, true)) {
                val requests = mutableListOf<RecordedRequest>()
                val basicAuth = mutableListOf<String?>()
                withClient(handler = { request ->
                    requests += request.record()
                    basicAuth += request.headers[HttpHeaders.Authorization]
                    respond("""{"access_token":"fresh-token","token_type":"Bearer","expires_in":3600}""")
                }) {
                    val authorization = SpotifyUserAuthorization(refreshTokenString = "stored+token&x=1")
                    val api =
                        if (pkce) {
                            spotifyClientPkceApi("client-id", null, authorization).build()
                        } else {
                            spotifyClientApi("client-id", "client-secret", null, authorization).build()
                        }
                    assertEquals("fresh-token", api.token.accessToken)
                    assertEquals("stored+token&x=1", api.token.refreshToken)
                    assertEquals(pkce, api.usesPkceAuth)
                    assertNotNull(api.spotifyApiOptions.refreshTokenProducer)
                }
                val request = requests.single()
                assertEquals("/api/token", request.path)
                val form = request.body!!.split("&").toSet()
                assertTrue("grant_type=refresh_token" in form, request.body)
                assertTrue("refresh_token=stored%2Btoken%26x%3D1" in form, request.body)
                assertEquals(pkce, "client_id=client-id" in form, request.body)
                assertEquals(pkce, basicAuth.single() == null)
            }
        }

    @Test
    fun pkceVerifierAndStateAreRandomAndValid() {
        val unreserved = Regex("[A-Za-z0-9._~-]+")
        val verifiers = List(50) { getSpotifyPkceCodeVerifier() }
        verifiers.forEach {
            assertEquals(128, it.length)
            assertTrue(unreserved.matches(it), it)
            getSpotifyPkceCodeChallenge(it)
        }
        assertEquals(50, verifiers.toSet().size)
        assertEquals(43, getSpotifyPkceCodeVerifier(43).length)
        assertFailsWith<IllegalArgumentException> { getSpotifyPkceCodeVerifier(42) }
        assertFailsWith<IllegalArgumentException> { getSpotifyPkceCodeVerifier(129) }

        val states = List(50) { getSpotifyAuthorizationState() }
        states.forEach {
            assertTrue(it.length >= 43, it)
            assertTrue(Regex("[A-Za-z0-9_-]+").matches(it), it)
        }
        assertEquals(50, states.toSet().size)
    }

    @Test
    fun searchQueryWithReservedCharactersIsEncoded(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<RecordedRequest>()
            withClient(handler = { request ->
                requests += request.record()
                respond("""{"tracks":{"href":"","items":[],"limit":1,"offset":0,"total":0}}""")
            }) { api ->
                api.search.searchTrack("R&B=+ soul/é", limit = 1)
            }
            val query = requests.single().query
            assertEquals("R&B=+ soul/é", query["q"])
            assertEquals(setOf("q", "type", "limit"), query.keys)
        }

    @Test
    fun bodilessWriteResponsesReturnEmptyString(): TestResult =
        runTestOnDefaultDispatcher {
            withClient(
                scopes = listOf(SpotifyScope.UserModifyPlaybackState),
                handler = { respond("", HttpStatusCode.NoContent) },
            ) { api ->
                assertEquals("", api.player.skipForward())
                assertEquals("", api.player.toggleShuffle(true))
            }
        }

    @Test
    fun tokenToStringRedactsSecrets() {
        val text = Token("access-secret", "Bearer", 3600, "refresh-secret", "user-read-private").toString()
        assertTrue("access-secret" !in text && "refresh-secret" !in text, text)
        assertTrue("Bearer" in text && "user-read-private" in text, text)
    }

    @Test
    fun failedCodeExchangeDoesNotExposeClientSecret(): TestResult =
        runTestOnDefaultDispatcher {
            withClient(handler = {
                respond("""{"error":"invalid_grant","error_description":"Invalid authorization code"}""", HttpStatusCode.BadRequest)
            }) {
                val error =
                    assertFailsWith<SpotifyException.AuthenticationException> {
                        spotifyClientApi(
                            "client-id",
                            "very-secret",
                            "http://127.0.0.1:8765/callback",
                            SpotifyUserAuthorization(authorizationCode = "code"),
                        ).build()
                    }
                assertTrue("very-secret" !in error.message.orEmpty(), error.message)
            }
        }

    @Test
    fun pkceRefreshKeepsStoredTokenUnlessSpotifyRotatesIt(): TestResult =
        runTestOnDefaultDispatcher {
            for (rotated in listOf(false, true)) {
                withClient(handler = { request ->
                    assertEquals(HttpMethod.Post, request.method)
                    assertEquals("https://accounts.spotify.com/api/token", request.url.toString())
                    val refreshField = if (rotated) ",\"refresh_token\":\"rotated-token\"" else ""
                    respond("""{"access_token":"fresh-token","token_type":"Bearer","expires_in":3600$refreshField}""")
                }) {
                    val token = refreshSpotifyClientToken("client-id", null, "stored-token", usesPkceAuth = true)
                    assertEquals("fresh-token", token.accessToken)
                    assertEquals(if (rotated) "rotated-token" else "stored-token", token.refreshToken)
                }
            }
        }

    @Test
    fun tokenRefreshReplacesAuthorizationHeaderCaseInsensitively(): TestResult =
        runTestOnDefaultDispatcher {
            val authorizationHeaders = mutableListOf<List<String>>()
            var requests = 0

            withClient(handler = { request ->
                requests++
                authorizationHeaders += request.headers.getAll(HttpHeaders.Authorization).orEmpty()
                if (requests == 1) {
                    respond(
                        """{"error":{"status":401,"message":"The access token expired"}}""",
                        HttpStatusCode.Unauthorized,
                    )
                } else {
                    respond("""{"ok":true}""")
                }
            }) { api ->
                api.spotifyApiOptions.automaticRefresh = true
                api.spotifyApiOptions.refreshTokenProducer = {
                    Token.from("fresh-token", null, emptyList(), 3600)
                }

                val response =
                    HttpRequest(
                        url = "https://api.spotify.com/v1/test",
                        method = HttpRequestMethod.GET,
                        bodyMap = null,
                        bodyString = null,
                        contentType = null,
                        headers = listOf(HttpHeader("Authorization", "Bearer old-token")),
                        api = api,
                    ).execute(listOf(HttpHeader("authorization", "Bearer custom-token")))

                assertEquals(200, response.responseCode)
            }

            assertEquals(2, requests)
            assertEquals(
                listOf(listOf("Bearer custom-token"), listOf("Bearer fresh-token")),
                authorizationHeaders,
            )
        }

    private suspend fun withClient(
        scopes: List<SpotifyScope> = emptyList(),
        allowBulkRequests: Boolean = true,
        expectSuccess: Boolean = false,
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
        block: suspend (SpotifyClientApi) -> Unit,
    ) {
        val previousHttpClient = HttpRequest.httpClient
        val mockHttpClient =
            HttpClient(MockEngine(handler)) {
                this.expectSuccess = expectSuccess
            }
        HttpRequest.httpClient = mockHttpClient
        try {
            val api =
                spotifyClientApi {
                    authorization {
                        token = Token.from("test-token", null, scopes, 3600)
                    }
                    options {
                        proxyBaseUrl = "https://api.spotify.com/v1"
                        useCache = false
                        automaticRefresh = false
                        this.allowBulkRequests = allowBulkRequests
                    }
                }.build()
            block(api)
        } finally {
            HttpRequest.httpClient = previousHttpClient
            mockHttpClient.close()
        }
    }

    private fun HttpRequestData.record(): RecordedRequest =
        RecordedRequest(
            method = method,
            path = url.encodedPath,
            query = url.parameters.entries().associate { it.key to it.value.single() },
            body = (body as? ByteArrayContent)?.bytes()?.decodeToString(),
        )

    private data class RecordedRequest(
        val method: HttpMethod,
        val path: String,
        val query: Map<String, String>,
        val body: String?,
    )

    private data class FollowingCheckRequest(
        val path: String,
        val query: Map<String, String>,
        val authorization: String?,
    )

    private companion object {
        val trackFixture =
            """
            {
              "album": {
                "album_type": "album",
                "artists": [],
                "available_markets": ["US"],
                "external_urls": {},
                "href": "https://api.spotify.com/v1/albums/album",
                "id": "album",
                "images": [],
                "name": "Album",
                "release_date": "2026",
                "release_date_precision": "year",
                "total_tracks": 1,
                "type": "album",
                "uri": "spotify:album:album"
              },
              "artists": [],
              "disc_number": 1,
              "duration_ms": 1000,
              "explicit": false,
              "external_ids": {"isrc": "TEST"},
              "external_urls": {},
              "href": "https://api.spotify.com/v1/tracks/track",
              "id": "track",
              "is_local": false,
              "name": "Track",
              "track_number": 1,
              "type": "track",
              "uri": "spotify:track:track"
            }
            """.trimIndent()

        val playlistItemsFixture =
            """
            {
              "href": "https://api.spotify.com/v1/playlists/playlist/items",
              "items": [{
                "added_at": "2026-12-11T00:00:00Z",
                "is_local": false,
                "item": $trackFixture
              }],
              "limit": 1,
              "next": null,
              "offset": 0,
              "previous": null,
              "total": 1
            }
            """.trimIndent()

        val playlistFixture =
            """
            {
              "collaborative": false,
              "description": "Fixture",
              "external_urls": {},
              "followers": {"total": 1},
              "href": "https://api.spotify.com/v1/playlists/playlist",
              "id": "playlist",
              "images": [],
              "name": "Playlist",
              "owner": {
                "external_urls": {},
                "href": "https://api.spotify.com/v1/users/owner",
                "id": "owner",
                "type": "user",
                "uri": "spotify:user:owner"
              },
              "public": true,
              "snapshot_id": "snapshot",
              "items": $playlistItemsFixture,
              "type": "playlist",
              "uri": "spotify:playlist:playlist"
            }
            """.trimIndent()

        val editorialPlaylistFixture =
            """
            {
              "collaborative": false,
              "description": "Editorial fixture",
              "external_urls": {},
              "followers": {"total": 1},
              "href": "https://api.spotify.com/v1/playlists/editorial",
              "id": "editorial",
              "images": [],
              "name": "Editorial playlist",
              "owner": {
                "external_urls": {},
                "href": "https://api.spotify.com/v1/users/spotify",
                "id": "spotify",
                "type": "user",
                "uri": "spotify:user:spotify"
              },
              "public": true,
              "snapshot_id": "snapshot",
              "type": "playlist",
              "uri": "spotify:playlist:editorial"
            }
            """.trimIndent()

        val searchFixture =
            """
            {
              "best_match": {"items": [$trackFixture]},
              "tracks": {
                "href": "https://api.spotify.com/v1/search",
                "items": [$trackFixture],
                "limit": 10,
                "offset": 0,
                "total": 1
              },
              "artists": {
                "href": "https://api.spotify.com/v1/search",
                "items": [{
                  "external_urls": {},
                  "genres": [],
                  "href": "https://api.spotify.com/v1/artists/artist",
                  "id": "artist",
                  "images": [],
                  "name": "Artist",
                  "type": "artist",
                  "uri": "spotify:artist:artist"
                }],
                "limit": 10,
                "offset": 0,
                "total": 1
              }
            }
            """.trimIndent()

        val albumFixture =
            """
            {
              "album_type": "album",
              "artists": [],
              "available_markets": ["US"],
              "copyrights": [],
              "external_ids": {"upc": "TEST"},
              "external_urls": {},
              "genres": [],
              "href": "https://api.spotify.com/v1/albums/album",
              "id": "album",
              "images": [],
              "name": "Album",
              "release_date": "2026",
              "release_date_precision": "year",
              "total_tracks": 1,
              "tracks": {
                "href": "https://api.spotify.com/v1/albums/album/tracks",
                "items": [],
                "limit": 1,
                "offset": 0,
                "total": 0
              },
              "type": "album",
              "uri": "spotify:album:album"
            }
            """.trimIndent()
    }
}
