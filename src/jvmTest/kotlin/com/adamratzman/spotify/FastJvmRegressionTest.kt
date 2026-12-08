/* Spotify Web API, Kotlin Wrapper; MIT License, 2017-2023; Original author: Adam Ratzman */
package com.adamratzman.spotify

import com.adamratzman.spotify.SpotifyException.BadRequestException
import com.adamratzman.spotify.SpotifyException.RefreshTokenRejectedException
import com.adamratzman.spotify.SpotifyException.SpotifyQuotaExceededException
import com.adamratzman.spotify.SpotifyException.SpotifyScopesNeededException
import com.adamratzman.spotify.endpoints.client.LibraryType
import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.http.HttpRequestMethod
import com.adamratzman.spotify.models.PagingObject
import com.adamratzman.spotify.models.PlayableUri
import com.adamratzman.spotify.models.SimplePlaylist
import com.adamratzman.spotify.models.SpotifyCategory
import com.adamratzman.spotify.models.SpotifyRatelimitedException
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.models.serialization.nonstrictJson
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.yield
import kotlinx.serialization.decodeFromString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FastJvmRegressionTest {
    @Test
    fun tokenExpiryIsStableAndRefreshRetainsRefreshTokenAndScopes() = runTestOnDefaultDispatcher(shouldRetry = false) {
        val scopes = listOf(SpotifyScope.UserLibraryRead)
        val api = clientApi(scopes)
        val expiredToken = Token.from("expired", "refresh-token", scopes, expiresIn = -1)

        assertTrue(expiredToken.shouldRefresh())
        val expiryTime = api.token.expiresAt
        delay(5)
        assertEquals(expiryTime, api.token.expiresAt)
        api.spotifyApiOptions.refreshTokenProducer = {
            Token("new-access-token", "Bearer", 3600)
        }

        api.refreshToken()

        assertEquals("refresh-token", api.token.refreshToken)
        assertEquals(scopes, api.token.scopes)
        assertTrue(api.token.expiresAt > expiryTime)
    }

    @Test
    fun rejectedRefreshTokenRequiresReauthorization() = runTestOnDefaultDispatcher(shouldRetry = false) {
        val api = clientApi(emptyList())
        api.spotifyApiOptions.refreshTokenProducer = {
            throw BadRequestException("Authentication error: invalid_grant", statusCode = 400)
        }

        assertFailsWithSuspend<RefreshTokenRejectedException> {
            api.refreshToken()
        }
    }

    @Test
    fun pkceRefreshUsesEncodedFormAndNoClientSecretAuthorization() = runTestOnDefaultDispatcher(shouldRetry = false) {
        var method: HttpMethod? = null
        var authorization: String? = null
        var formBody: String? = null
        val engine = MockEngine { request ->
            method = request.method
            authorization = request.headers[HttpHeaders.Authorization]
            formBody = (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
            respond(
                """{"access_token":"access","token_type":"Bearer","expires_in":3600,"scope":"user-library-read"}""",
                status = HttpStatusCode.OK
            )
        }

        withMockEngine(engine) {
            refreshSpotifyClientToken("client-id", null, "refresh+token", usesPkceAuth = true)
        }

        assertEquals(HttpMethod.Post, method)
        assertNull(authorization)
        assertTrue(formBody.orEmpty().contains("grant_type=refresh_token"))
        assertTrue(formBody.orEmpty().contains("client_id=client-id"))
        assertTrue(formBody.orEmpty().contains("refresh_token=refresh%2Btoken"))
    }

    @Test
    fun pkceAuthorizationUrlEncodesClientIdAndRedirectUri() {
        val url = getSpotifyPkceAuthorizationUrl(
            clientId = "client id",
            redirectUri = "myapp://callback",
            codeChallenge = "challenge+/=",
            state = "state+value"
        )

        assertTrue(url.contains("client_id=client+id"))
        assertTrue(url.contains("redirect_uri=myapp%3A%2F%2Fcallback"))
        assertTrue(url.contains("code_challenge=challenge%2B%2F%3D"))
        assertTrue(url.contains("state=state%2Bvalue"))
    }

    @Test
    fun quota429IsNotRetriedAndShortRateLimitsHaveABoundedRetryCount() =
        runTestOnDefaultDispatcher(shouldRetry = false) {
            var quotaRequests = 0
            val quotaApi = clientApi(emptyList(), retryWhenRateLimited = true)
            val quotaEngine = MockEngine {
                quotaRequests++
                respond(
                    """{"error":{"status":429,"message":"Too many requests","reason":"QUOTA_EXCEEDED"}}""",
                    status = HttpStatusCode.TooManyRequests,
                    headers = headersOf("Retry-After", "0")
                )
            }

            withMockEngine(quotaEngine) {
                assertFailsWithSuspend<SpotifyQuotaExceededException> {
                    HttpRequest(
                        "https://api.spotify.com/v1/test",
                        HttpRequestMethod.GET,
                        null,
                        null,
                        null,
                        api = quotaApi
                    ).execute()
                }
            }
            assertEquals(1, quotaRequests)

            var rateLimitRequests = 0
            val rateLimitEngine = MockEngine {
                rateLimitRequests++
                respond(
                    """{"error":{"status":429,"message":"Too many requests"}}""",
                    status = HttpStatusCode.TooManyRequests,
                    headers = headersOf("Retry-After", "0")
                )
            }

            withMockEngine(rateLimitEngine) {
                assertFailsWithSuspend<SpotifyRatelimitedException> {
                    HttpRequest(
                        "https://api.spotify.com/v1/test",
                        HttpRequestMethod.GET,
                        null,
                        null,
                        null,
                        api = quotaApi
                    ).execute()
                }
            }
            assertEquals(3, rateLimitRequests)
        }

    @Test
    fun unauthorizedRequestRefreshesAndReplaysAtMostOnce() = runTestOnDefaultDispatcher(shouldRetry = false) {
        var refreshCount = 0
        var requestCount = 0
        val api = clientApi(emptyList()).apply {
            spotifyApiOptions.automaticRefresh = true
            spotifyApiOptions.refreshTokenProducer = {
                refreshCount++
                Token("new-access-token", "Bearer", 3600)
            }
        }
        val engine = MockEngine {
            requestCount++
            respond(
                """{"error":{"status":401,"message":"Unauthorized"}}""",
                status = HttpStatusCode.Unauthorized
            )
        }

        val response = withMockEngine(engine) {
            HttpRequest(
                "https://api.spotify.com/v1/test",
                HttpRequestMethod.GET,
                null,
                null,
                null,
                api = api
            ).execute()
        }

        assertEquals(401, response.responseCode)
        assertEquals(1, refreshCount)
        assertEquals(2, requestCount)
    }

    @Test
    fun playlistLookupUsesOneDirectRequest() = runTestOnDefaultDispatcher(shouldRetry = false) {
        val requests = mutableListOf<String>()
        val engine = MockEngine { request ->
            requests.add(request.url.encodedPath)
            respond(
                """{"error":{"status":404,"message":"Not found"}}""",
                status = HttpStatusCode.NotFound
            )
        }

        withMockEngine(engine) {
            assertNull(clientApi(emptyList()).playlists.getClientPlaylist("playlist-id"))
        }

        assertEquals(listOf("/v1/playlists/playlist-id"), requests)
    }

    @Test
    fun playlistCreationAndItemReadsUseCurrentRoutes() = runTestOnDefaultDispatcher(shouldRetry = false) {
        val requests = mutableListOf<Triple<HttpMethod, String, String?>>()
        val engine = MockEngine { request ->
            val body = (request.body as? OutgoingContent.ByteArrayContent)?.bytes()?.decodeToString()
            requests.add(Triple(request.method, request.url.encodedPath, body))
            if (request.method == HttpMethod.Post) {
                if (request.url.encodedPath == "/v1/me/playlists") {
                    respond(
                        """{"error":{"status":404,"message":"Not found"}}""",
                        status = HttpStatusCode.NotFound
                    )
                } else {
                    respond("", status = HttpStatusCode.OK)
                }
            } else {
                respond(
                    """{"href":"https://api.spotify.com/v1/playlists/playlist-id/items","items":[],"limit":50,"offset":0,"total":0}""",
                    status = HttpStatusCode.OK
                )
            }
        }
        val api = clientApi(listOf(SpotifyScope.PlaylistModifyPublic))

        withMockEngine(engine) {
            assertFailsWithSuspend<BadRequestException> {
                api.playlists.createClientPlaylist("Playlist")
            }
            api.playlists.getPlaylistItems("playlist-id")
            api.playlists.addPlayableToClientPlaylist(
                "playlist-id",
                PlayableUri("spotify:track:track000000000000000000")
            )
        }

        assertEquals(HttpMethod.Post, requests[0].first)
        assertEquals("/v1/me/playlists", requests[0].second)
        assertTrue(requests[0].third.orEmpty().contains("\"name\":\"Playlist\""))
        assertEquals(HttpMethod.Get, requests[1].first)
        assertEquals("/v1/playlists/playlist-id/items", requests[1].second)
        assertEquals(HttpMethod.Post, requests[2].first)
        assertEquals("/v1/playlists/playlist-id/items", requests[2].second)
    }

    @Test
    fun libraryWritesUseCurrentUriEndpointAndChunkAtDocumentedLimit() =
        runTestOnDefaultDispatcher(shouldRetry = false) {
            val requests = mutableListOf<Triple<HttpMethod, String, String?>>()
            val engine = MockEngine { request ->
                requests.add(Triple(request.method, request.url.encodedPath, request.url.parameters["uris"]))
                respond(
                    if (request.method == HttpMethod.Get) "[true]" else "",
                    status = HttpStatusCode.OK
                )
            }
            val api = clientApi(
                listOf(SpotifyScope.UserLibraryModify, SpotifyScope.UserLibraryRead),
                allowBulkRequests = true
            )
            val ids = (1..41).map { "spotify:track:track${it.toString().padStart(17, '0')}" }

            withMockEngine(engine) {
                api.library.add(LibraryType.Track, *ids.toTypedArray())
                assertEquals(listOf(true), api.library.contains(LibraryType.Track, ids.first()))
            }

            assertEquals(3, requests.size)
            assertTrue(requests.take(2).all { it.first == HttpMethod.Put })
            assertEquals(HttpMethod.Get, requests[2].first)
            assertTrue(requests.take(2).all { it.second == "/v1/me/library" })
            assertEquals("/v1/me/library/contains", requests[2].second)
            assertTrue(requests.all { it.third.orEmpty().split(',').size <= 40 })
        }

    @Test
    fun playbackEndpointsRequireTheirSpecificScopes() = runTestOnDefaultDispatcher(shouldRetry = false) {
        var requests = 0
        val engine = MockEngine {
            requests++
            respond("{}", status = HttpStatusCode.OK)
        }
        val noScopesApi = clientApi(emptyList())
        val playbackStateOnlyApi = clientApi(listOf(SpotifyScope.UserReadPlaybackState))

        withMockEngine(engine) {
            assertFailsWithSuspend<SpotifyScopesNeededException> {
                noScopesApi.player.getUserQueue()
            }
            assertFailsWithSuspend<SpotifyScopesNeededException> {
                playbackStateOnlyApi.player.getCurrentlyPlaying()
            }
        }

        assertEquals(0, requests)
    }

    @Test
    fun searchDefaultsToFiveAndRejectsLimitsAboveTen() = runTestOnDefaultDispatcher(shouldRetry = false) {
        var requestedLimit: String? = null
        var requests = 0
        val engine = MockEngine { request ->
            requests++
            requestedLimit = request.url.parameters["limit"]
            respond(
                """{"tracks":{"href":"https://api.spotify.com/v1/search","items":[],"limit":5,"offset":0,"total":0}}""",
                status = HttpStatusCode.OK
            )
        }
        val api = clientApi(emptyList())

        withMockEngine(engine) {
            api.search.searchTrack("hello")
            assertFailsWithSuspend<IllegalArgumentException> {
                api.search.searchTrack("hello", limit = 11)
            }
        }

        assertEquals("5", requestedLimit)
        assertEquals(1, requests)
    }

    @Test
    fun playlistModelAcceptsNewAndLegacyItemFieldNames() {
        val playlistJson = """
            {
              "external_urls": {},
              "href": "https://api.spotify.com/v1/playlists/playlist-id",
              "id": "playlist-id",
              "uri": "spotify:playlist:playlist-id",
              "collaborative": false,
              "name": "Playlist",
              "owner": {
                "external_urls": {},
                "href": "https://api.spotify.com/v1/users/user-id",
                "id": "user-id",
                "uri": "spotify:user:user-id",
                "type": "user"
              },
              "snapshot_id": "snapshot",
              "%s": {"href": "https://api.spotify.com/v1/playlists/playlist-id/items", "total": 3},
              "type": "playlist"
            }
        """.trimIndent()

        val current = nonstrictJson.decodeFromString<SimplePlaylist>(playlistJson.format("items"))
        val legacy = nonstrictJson.decodeFromString<SimplePlaylist>(playlistJson.format("tracks"))

        assertEquals(3, current.items.total)
        assertEquals(3, legacy.items.total)
    }

    @Test
    fun takeTraversesPagesOnlyUntilRequestedItemCount() = runTestOnDefaultDispatcher(shouldRetry = false) {
        val nextUrl = "https://api.spotify.com/v1/page-2"
        var pageRequests = 0
        val engine = MockEngine {
            pageRequests++
            respond(
                """{"href":"$nextUrl","items":[{"href":"category-2","id":"category-2","icons":[],"name":"Second"}],"limit":1,"next":"https://api.spotify.com/v1/page-3","offset":1,"total":3}""",
                status = HttpStatusCode.OK
            )
        }
        val api = clientApi(emptyList())
        val firstCategory = SpotifyCategory("category-1", "category-1", emptyList(), "First")
        val page = PagingObject(
            href = "https://api.spotify.com/v1/page-1",
            items = listOf(firstCategory),
            limit = 1,
            next = nextUrl,
            offset = 0,
            total = 3
        ).apply {
            this.api = api
            itemClass = SpotifyCategory::class
        }

        val results = withMockEngine(engine) {
            page.take(2)
        }

        assertEquals(listOf("First", "Second"), results.map { it.name })
        assertEquals(1, pageRequests)
    }

    @Test
    fun pagingStopsAtRepeatedNextLinkAndDoesNotFetchForZeroItems() =
        runTestOnDefaultDispatcher(shouldRetry = false) {
            val nextUrl = "https://api.spotify.com/v1/page-2"
            var pageRequests = 0
            val engine = MockEngine {
                pageRequests++
                respond(
                    """{"href":"$nextUrl","items":[],"limit":1,"next":"$nextUrl","offset":1,"total":2}""",
                    status = HttpStatusCode.OK
                )
            }
            val api = clientApi(emptyList())
            val page = PagingObject<SpotifyCategory>(
                href = "https://api.spotify.com/v1/page-1",
                items = emptyList(),
                limit = 1,
                next = nextUrl,
                offset = 0
            ).apply {
                this.api = api
                itemClass = SpotifyCategory::class
            }

            withMockEngine(engine) {
                assertTrue(page.take(0).isEmpty())
                assertEquals(2, page.getAllPagingObjects().size)
            }

            assertEquals(1, pageRequests)
        }

    @Test
    fun externalCancellationIsNotConvertedToTimeout() = runTestOnDefaultDispatcher(shouldRetry = false) {
        val api = clientApi(emptyList())
        val engine = MockEngine {
            kotlinx.coroutines.awaitCancellation()
        }

        withMockEngine(engine) {
            val job = async { api.search.searchTrack("wait") }
            yield()
            job.cancelAndJoin()
            assertTrue(job.isCancelled)
        }
    }

    private fun clientApi(
        scopes: List<SpotifyScope>,
        retryWhenRateLimited: Boolean = false,
        allowBulkRequests: Boolean = false
    ): SpotifyClientApi {
        val options = SpotifyApiOptions().apply {
            automaticRefresh = false
            this.retryWhenRateLimited = retryWhenRateLimited
            retryOnInternalServerErrorTimes = 0
            testTokenValidity = false
            useCache = false
            this.allowBulkRequests = allowBulkRequests
        }
        return SpotifyClientApi(
            "client-id",
            null,
            Token.from("test-access-token", "test-refresh-token", scopes, expiresIn = 3600),
            options
        )
    }

    private suspend fun <T> withMockEngine(engine: MockEngine, block: suspend () -> T): T {
        val previousClient = HttpRequest.httpClient
        val mockClient = HttpClient(engine) {
            expectSuccess = false
        }
        HttpRequest.httpClient = mockClient

        return try {
            block()
        } finally {
            mockClient.close()
            HttpRequest.httpClient = previousClient
        }
    }
}
