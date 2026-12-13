// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify

import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.http.HttpRequestMethod
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.models.serialization.nonstrictJson
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AuthApiOfflineTest {
    @Test
    fun tokenProbeUsesSearchForApplicationAndUserTokens() =
        offline {
            var requests = 0
            withMockHttp(
                MockEngine { request ->
                    requests++
                    assertEquals(HttpMethod.Get, request.method)
                    assertEquals("/v1/search", request.url.encodedPath)
                    assertEquals("US", request.url.parameters["market"])
                    assertEquals("1", request.url.parameters["limit"])
                    assertEquals("Bearer test-token", request.headers[HttpHeaders.Authorization])
                    respond("{}", HttpStatusCode.OK)
                },
            ) {
                val token = Token("test-token", "Bearer", 3600)
                val app = spotifyAppApi { authorization { this.token = token } }.build()
                val user = spotifyClientApi { authorization { this.token = token } }.build()
                assertTrue(app.isTokenValid().isValid)
                assertTrue(user.isTokenValid().isValid)
                assertEquals(2, requests)
            }
        }

    @Test
    fun entitlementAndQuotaFailuresDoNotTriggerRefresh() =
        offline {
            for (expectSuccess in listOf(false, true)) {
                for (status in listOf(HttpStatusCode.Forbidden, HttpStatusCode.NotFound, HttpStatusCode.TooManyRequests)) {
                    var requests = 0
                    withMockHttp(
                        MockEngine {
                            requests++
                            respond("""{"error":{"status":${status.value},"message":"Unavailable"}}""", status)
                        },
                        expectSuccess,
                    ) {
                        val api =
                            spotifyClientApi {
                                authorization { token = Token("test-token", "Bearer", 3600) }
                                options {
                                    testTokenValidity = true
                                    refreshTokenProducer = { error("Must not refresh after $status") }
                                }
                            }.build()
                        assertTrue(api.isTokenValid().isValid, status.toString())
                        assertEquals(2, requests)
                    }
                }
            }
        }

    @Test
    fun unauthorizedProbeRejectsToken() =
        offline {
            withMockHttp(
                MockEngine {
                    respond("""{"error":{"status":401,"message":"Invalid access token"}}""", HttpStatusCode.Unauthorized)
                },
            ) {
                val api =
                    spotifyClientApi {
                        authorization { token = Token("test-token", "Bearer", 3600) }
                    }.build()
                assertFalse(api.isTokenValid().isValid)
            }
        }

    @Test
    fun expiredRefreshGrantIsRejectedOnceAndNewGrantCanRefresh() =
        offline {
            for (expectSuccess in listOf(false, true)) {
                var refreshRequests = 0
                withMockHttp(
                    MockEngine { request ->
                        assertEquals(HttpMethod.Post, request.method)
                        assertEquals("/api/token", request.url.encodedPath)
                        if (++refreshRequests == 1) {
                            respond(
                                """{"error":"invalid_grant","error_description":"Refresh token expired"}""",
                                HttpStatusCode.BadRequest,
                            )
                        } else {
                            respond("""{"access_token":"fresh-token","token_type":"Bearer","expires_in":3600}""")
                        }
                    },
                    expectSuccess,
                ) {
                    val api =
                        spotifyClientPkceApi(
                            "client",
                            "example://callback",
                            Token("test-token", "Bearer", 3600, "expired-grant"),
                        ).build()
                    repeat(2) {
                        val error = assertFailsWith<SpotifyException.ReAuthenticationNeededException> { api.refreshToken() }
                        val cause = error.cause as SpotifyException.BadRequestException
                        assertEquals(400, cause.statusCode)
                        assertEquals("invalid_grant", cause.reason)
                    }
                    assertEquals(1, refreshRequests)

                    api.token = Token("test-token", "Bearer", 3600, "replacement-grant")
                    api.refreshToken()
                    assertEquals("fresh-token", api.token.accessToken)
                    assertEquals("replacement-grant", api.token.refreshToken)
                    assertEquals(2, refreshRequests)
                }
            }
        }

    @Test
    fun otherOAuthErrorsKeepTheActualStatusAndDoNotDiscardTheGrant() =
        offline {
            for (expectSuccess in listOf(false, true)) {
                var refreshRequests = 0
                withMockHttp(
                    MockEngine {
                        refreshRequests++
                        respond("""{"error":"invalid_client","error_description":"Unknown client"}""", HttpStatusCode.BadRequest)
                    },
                    expectSuccess,
                ) {
                    val api =
                        spotifyClientPkceApi(
                            "client",
                            "example://callback",
                            Token("test-token", "Bearer", 3600, "test-grant"),
                        ).build()
                    repeat(2) {
                        val error = assertFailsWith<SpotifyException.BadRequestException> { api.refreshToken() }
                        assertEquals(400, error.statusCode)
                        assertEquals("invalid_client", error.reason)
                    }
                    assertEquals(2, refreshRequests)
                }
            }
        }

    @Test
    fun issuedTokenKeepsTheSameExpiryAcrossReadsAndPersistence() =
        offline {
            withMockHttp(
                MockEngine { request ->
                    assertEquals("/api/token", request.url.encodedPath)
                    respond("""{"access_token":"token","token_type":"Bearer","expires_in":3600}""")
                },
            ) {
                val token = spotifyAppApi("client", "secret").build().token
                val issuedExpiry = token.expiresAt
                val saved = nonstrictJson.encodeToString(Token.serializer(), token)
                delay(25)
                assertEquals(issuedExpiry, token.expiresAt)
                assertEquals(issuedExpiry, token.copy().expiresAt)
                assertEquals(issuedExpiry, nonstrictJson.decodeFromString(Token.serializer(), saved).expiresAt)
            }
        }

    @Test
    fun restoringTokenKeepsItsOriginalDeadline() {
        val restored =
            nonstrictJson.decodeFromString(
                Token.serializer(),
                """{"access_token":"token","token_type":"Bearer","expires_in":3600,"received_at_ms":1000}""",
            )
        assertEquals(3_601_000L, restored.expiresAt)
        assertTrue(restored.shouldRefresh())
        assertEquals(3_601_000L, Token.restore("token", 3_601_000L).expiresAtOrNull)
    }

    @Test
    fun rawAccessTokensHaveUnknownExpiryAndCanBeProbed() =
        offline {
            withMockHttp(MockEngine { respond("{}", HttpStatusCode.OK) }) {
                val app = spotifyAppApi { authorization { tokenString = "test-token" } }.build()
                val user = spotifyClientApi { authorization { tokenString = "test-token" } }.build()
                for (api in listOf(app, user)) {
                    assertEquals(Long.MAX_VALUE, api.expireTime)
                    assertEquals(null, api.expireTimeOrNull)
                    val saved = nonstrictJson.encodeToString(Token.serializer(), api.token)
                    val restored = nonstrictJson.decodeFromString(Token.serializer(), saved)
                    assertEquals(Long.MAX_VALUE, restored.expiresAt)
                    assertFalse(restored.shouldRefresh())
                    assertTrue(api.isTokenValid().isValid)
                }
            }
        }

    @Test
    fun authorizationUrlValuesSurviveOneQueryDecode() =
        offline {
            val redirectUri = "https://example.test/callback?next=%2F&mode=one+two#anchor"
            val state = "a&b+%?# ü"
            val challenge = "challenge+%= &ñ"
            val scopes = arrayOf(SpotifyScope.UserReadPrivate, SpotifyScope.UserReadEmail)
            val expectedScope = "user-read-private user-read-email"
            var requests = 0
            withMockHttp(
                MockEngine { request ->
                    requests++
                    val params = request.url.parameters
                    assertEquals("code", params["response_type"])
                    assertEquals(redirectUri, params["redirect_uri"])
                    assertEquals(state, params["state"])
                    assertEquals(expectedScope, params["scope"])
                    assertEquals(null, params["mode"])
                    if (requests == 2) {
                        assertEquals("S256", params["code_challenge_method"])
                        assertEquals(challenge, params["code_challenge"])
                    }
                    respond("")
                },
            ) {
                val code = getSpotifyAuthorizationUrl(*scopes, clientId = "client", redirectUri = redirectUri, state = state)
                val pkce =
                    getSpotifyPkceAuthorizationUrl(
                        *scopes,
                        clientId = "client",
                        redirectUri = redirectUri,
                        codeChallenge = challenge,
                        state = state,
                    )
                for (url in listOf(code, pkce)) HttpRequest(url, HttpRequestMethod.GET, null, null, null).execute()
                assertEquals(2, requests)
            }
        }

    @Test
    fun authorizationUrlShowsDialogWithoutScopes() =
        offline {
            withMockHttp(
                MockEngine { request ->
                    assertEquals("true", request.url.parameters["show_dialog"])
                    assertEquals(null, request.url.parameters["scope"])
                    respond("")
                },
            ) {
                val url =
                    getSpotifyAuthorizationUrl(
                        clientId = "client",
                        redirectUri = "example://callback",
                        shouldShowDialog = true,
                    )
                HttpRequest(url, HttpRequestMethod.GET, null, null, null).execute()
            }
        }

    private fun offline(block: suspend CoroutineScope.() -> Unit) = runTestOnDefaultDispatcher(block, shouldRetry = false)

    private suspend fun withMockHttp(
        engine: MockEngine,
        expectSuccess: Boolean = false,
        block: suspend () -> Unit,
    ) {
        val previous = HttpRequest.httpClient
        val mock = HttpClient(engine) { this.expectSuccess = expectSuccess }
        HttpRequest.httpClient = mock
        try {
            block()
        } finally {
            HttpRequest.httpClient = previous
            mock.close()
        }
    }
}
