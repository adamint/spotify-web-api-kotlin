package com.adamratzman.spotify

import com.adamratzman.spotify.http.HttpHeader
import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.http.HttpRequestMethod
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.models.serialization.nonstrictJson
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.request
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.decodeFromString
import kotlin.test.Test
import kotlin.test.assertEquals

class FastJvmRegressionTest {
    @Test
    fun sdkRequestBuilderWorksWithKtorMockEngine() = runBlocking {
        val request = HttpRequest(
            "https://api.spotify.com/v1/me",
            HttpRequestMethod.GET,
            null,
            null,
            null,
            listOf(HttpHeader("Authorization", "Bearer test"))
        )
        val client = HttpClient(MockEngine { incoming ->
            assertEquals("/v1/me", incoming.url.encodedPath)
            assertEquals("Bearer test", incoming.headers["Authorization"])
            respond("""{"id":"test-user"}""", HttpStatusCode.OK)
        })
        try {
            assertEquals("""{"id":"test-user"}""", client.request(request.buildRequest(null)).bodyAsText())
        } finally {
            client.close()
        }
    }

    @Test
    fun tokenResponseDeserializesWithUpgradedSerialization() {
        val token = nonstrictJson.decodeFromString<Token>(
            """{"access_token":"test","token_type":"Bearer","expires_in":3600,"scope":"user-library-read"}"""
        )
        assertEquals("test", token.accessToken)
        assertEquals(listOf(SpotifyScope.UserLibraryRead), token.scopes)
    }
}
