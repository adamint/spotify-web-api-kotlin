package com.adamratzman.spotify

import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.models.Token
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AuthApiOfflineTest {
    @Test
    fun tokenProbeUsesSearchForApplicationAndUserTokens() = offline {
        var requests = 0
        withMockHttp(MockEngine { request ->
            requests++
            assertEquals(HttpMethod.Get, request.method)
            assertEquals("/v1/search", request.url.encodedPath)
            assertEquals("US", request.url.parameters["market"])
            assertEquals("1", request.url.parameters["limit"])
            assertEquals("Bearer test-token", request.headers[HttpHeaders.Authorization])
            respond("{}", HttpStatusCode.OK)
        }) {
            val token = Token("test-token", "Bearer", 3600)
            val app = spotifyAppApi { authorization { this.token = token } }.build()
            val user = spotifyClientApi { authorization { this.token = token } }.build()
            assertTrue(app.isTokenValid().isValid)
            assertTrue(user.isTokenValid().isValid)
            assertEquals(2, requests)
        }
    }

    @Test
    fun entitlementAndQuotaFailuresDoNotTriggerRefresh() = offline {
        for (expectSuccess in listOf(false, true)) {
            for (status in listOf(HttpStatusCode.Forbidden, HttpStatusCode.NotFound, HttpStatusCode.TooManyRequests)) {
                var requests = 0
                withMockHttp(MockEngine {
                    requests++
                    respond("""{"error":{"status":${status.value},"message":"Unavailable"}}""", status)
                }, expectSuccess) {
                    val api = spotifyClientApi {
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
    fun unauthorizedProbeRejectsToken() = offline {
        withMockHttp(MockEngine {
            respond("""{"error":{"status":401,"message":"Invalid access token"}}""", HttpStatusCode.Unauthorized)
        }) {
            val api = spotifyClientApi {
                authorization { token = Token("test-token", "Bearer", 3600) }
            }.build()
            assertFalse(api.isTokenValid().isValid)
        }
    }

    private fun offline(block: suspend CoroutineScope.() -> Unit) = runTestOnDefaultDispatcher(block, shouldRetry = false)

    private suspend fun withMockHttp(engine: MockEngine, expectSuccess: Boolean = false, block: suspend () -> Unit) {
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
