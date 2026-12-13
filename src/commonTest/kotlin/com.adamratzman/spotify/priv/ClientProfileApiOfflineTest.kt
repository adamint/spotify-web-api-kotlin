// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.priv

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
import kotlin.test.assertEquals

class ClientProfileApiOfflineTest {
    @Test
    fun getClientProfileUsesCurrentUserEndpointAndParsesProfile(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<RequestedRequest>()
            val previousHttpClient = HttpRequest.httpClient
            val mockHttpClient =
                HttpClient(
                    MockEngine { request ->
                        val path = request.url.encodedPath
                        requests +=
                            RequestedRequest(
                                method = request.method.value,
                                path = path,
                                authorization = request.headers["Authorization"],
                            )
                        check(path == "/v1/me") { "Unexpected current-user profile endpoint: $path" }
                        respond(profileResponse, HttpStatusCode.OK)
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

                val profile = api.users.getClientProfile()

                assertEquals("profile-user", profile.id)
                assertEquals("Ada User", profile.displayName)
                assertEquals("US", profile.country)
                assertEquals("ada@example.test", profile.email)
                assertEquals("premium", profile.product)
                assertEquals(42, profile.followers.total)
                assertEquals("user", profile.type)
                assertEquals(
                    listOf(RequestedRequest("GET", "/v1/me", "Bearer test-token")),
                    requests,
                )
            } finally {
                HttpRequest.httpClient = previousHttpClient
                mockHttpClient.close()
            }
        }

    private data class RequestedRequest(
        val method: String,
        val path: String,
        val authorization: String?,
    )

    private val profileResponse =
        """
        {
            "country": "US",
            "display_name": "Ada User",
            "email": "ada@example.test",
            "external_urls": {"spotify": "https://open.spotify.com/user/profile-user"},
            "followers": {"total": 42},
            "href": "https://api.spotify.com/v1/users/profile-user",
            "id": "profile-user",
            "product": "premium",
            "type": "user",
            "uri": "spotify:user:profile-user"
        }
        """.trimIndent()
}
