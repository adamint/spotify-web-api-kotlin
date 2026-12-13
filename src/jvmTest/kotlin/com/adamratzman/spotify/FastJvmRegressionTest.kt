// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify

import com.adamratzman.spotify.http.HttpHeader
import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.http.HttpRequestMethod
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.models.serialization.nonstrictJson
import com.adamratzman.spotify.utils.urlEncodeBase64String
import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.request
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.decodeFromString
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FastJvmRegressionTest {
    @Test
    fun authorizationCodeUrlDoesNotRequireTheLegacyFlowSelector() {
        val redirectUri = "http://127.0.0.1:8888/callback"
        val url =
            getSpotifyAuthorizationUrl(
                SpotifyScope.UserReadPrivate,
                clientId = "test-client",
                redirectUri = redirectUri,
                shouldShowDialog = true,
                state = "test-state",
            )
        val params = Url(url).parameters
        assertEquals("code", params["response_type"])
        assertEquals(redirectUri, params["redirect_uri"])
        assertEquals("test-state", params["state"])
        assertEquals("user-read-private", params["scope"])
        assertEquals("true", params["show_dialog"])
    }

    @Test
    fun pkceBase64UrlEncodingReplacesSymbolsAndStripsPadding() {
        assertEquals("-_8", "+/8=".urlEncodeBase64String())
        assertEquals("_w", "/w==".urlEncodeBase64String())
        assertEquals("2a_Z-0", "2a_Z-0".urlEncodeBase64String())
    }

    @Test
    fun additionalHeadersOverrideOriginalsRegardlessOfCase() {
        val request =
            HttpRequest(
                "https://api.spotify.com/v1/me",
                HttpRequestMethod.GET,
                null,
                null,
                null,
                listOf(HttpHeader("Authorization", "Bearer original"), HttpHeader("Accept", "application/json")),
            )

        val headers = request.buildRequest(listOf(HttpHeader("authorization", "Bearer replacement"))).headers

        assertEquals(listOf("Bearer replacement"), headers.getAll("Authorization"))
        assertEquals("application/json", headers["Accept"])
    }

    @Test
    fun additionalHeadersPreserveRepeatedValuesAndUnchangedOriginals() {
        val request =
            HttpRequest(
                "https://api.spotify.com/v1/me",
                HttpRequestMethod.GET,
                null,
                null,
                null,
                listOf(HttpHeader("X-Sample", "original")),
            )

        assertEquals("original", request.buildRequest(null).headers["X-Sample"])
        assertEquals("original", request.buildRequest(emptyList()).headers["X-Sample"])
        assertEquals(
            listOf("first", "second"),
            request
                .buildRequest(listOf(HttpHeader("x-sample", "first"), HttpHeader("X-SAMPLE", "second")))
                .headers
                .getAll("X-Sample"),
        )
    }

    @Test
    fun sdkRequestBuilderWorksWithKtorMockEngine() =
        runBlocking {
            val request =
                HttpRequest(
                    "https://api.spotify.com/v1/me",
                    HttpRequestMethod.GET,
                    null,
                    null,
                    null,
                    listOf(HttpHeader("Authorization", "Bearer test")),
                )
            val client =
                HttpClient(
                    MockEngine { incoming ->
                        assertEquals("/v1/me", incoming.url.encodedPath)
                        assertEquals("Bearer test", incoming.headers["Authorization"])
                        respond("""{"id":"test-user"}""", HttpStatusCode.OK)
                    },
                )
            try {
                assertEquals("""{"id":"test-user"}""", client.request(request.buildRequest(null)).bodyAsText())
            } finally {
                client.close()
            }
        }

    @Test
    fun tokenResponseDeserializesWithUpgradedSerialization() {
        val token =
            nonstrictJson.decodeFromString<Token>(
                """{"access_token":"test","token_type":"Bearer","expires_in":3600,"scope":"user-library-read"}""",
            )
        assertEquals("test", token.accessToken)
        assertEquals(listOf(SpotifyScope.UserLibraryRead), token.scopes)
    }

    @Test
    fun userProfileDecodesControlledResponseFromRequestedPath() =
        runBlocking {
            val requestPath = AtomicReference<String?>()
            val server =
                controlledResponseServer(
                    200,
                    """{"external_urls":{"spotify":"https://open.spotify.com/user/profile-user"},"href":"https://api.spotify.com/v1/users/profile-user","id":"profile-user","uri":"spotify:user:profile-user","display_name":"Test User","followers":{"total":23},"type":"user"}""",
                    requestPath,
                )
            try {
                val api =
                    spotifyClientApi("test-client", null, null, Token("test-token", "Bearer", 3600)) {
                        proxyBaseUrl = "http://127.0.0.1:${server.address.port}/v1"
                        useCache = false
                        retryOnInternalServerErrorTimes = 0
                    }.build(enableDefaultTokenRefreshProducerIfNoneExists = false)

                val profile = api.users.getProfile("spotify:user:profile-user")

                assertEquals("/v1/users/profile-user", requestPath.get())
                assertEquals("profile-user", profile?.id)
                assertEquals("Test User", profile?.displayName)
                assertEquals(23, profile?.followers?.total)
            } finally {
                server.stop(0)
            }
        }

    @Test
    fun userProfileReturnsNullForControlledInternalServerError() =
        runBlocking {
            val requestPath = AtomicReference<String?>()
            val server =
                controlledResponseServer(
                    500,
                    """{"error":{"status":500,"message":"Invalid user ID"}}""",
                    requestPath,
                )
            try {
                val api =
                    spotifyClientApi("test-client", null, null, Token("test-token", "Bearer", 3600)) {
                        proxyBaseUrl = "http://127.0.0.1:${server.address.port}/v1"
                        useCache = false
                        retryOnInternalServerErrorTimes = 0
                    }.build(enableDefaultTokenRefreshProducerIfNoneExists = false)

                assertNull(api.users.getProfile("profile-user"))
                assertEquals("/v1/users/profile-user", requestPath.get())
            } finally {
                server.stop(0)
            }
        }

    private fun controlledResponseServer(
        statusCode: Int,
        responseBody: String,
        requestPath: AtomicReference<String?>,
    ): HttpServer =
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/v1/users") { exchange ->
                requestPath.set(exchange.requestURI.path)
                val responseBytes = responseBody.toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(statusCode, responseBytes.size.toLong())
                exchange.responseBody.use { it.write(responseBytes) }
            }
            start()
        }
}
