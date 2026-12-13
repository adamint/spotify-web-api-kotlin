// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.auth

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.adamratzman.spotify.SpotifyClientApi
import com.adamratzman.spotify.SpotifyException.ReAuthenticationNeededException
import com.adamratzman.spotify.auth.pkce.AbstractSpotifyPkceLoginActivity
import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.spotifyClientApi
import io.ktor.client.HttpClient
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.http.takeFrom
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

private const val CLIENT = "device-fixture"
private const val REDIRECT = "spotify-device-test://callback"
private const val VERIFIER = "device-test-verifier"

class DevicePkceActivity : AbstractSpotifyPkceLoginActivity() {
    override val clientId = CLIENT
    override val redirectUri = REDIRECT
    override val scopes = emptyList<com.adamratzman.spotify.SpotifyScope>()

    override fun onSuccess(api: SpotifyClientApi) {
        outcomes.add(Result.success(api.token))
    }

    override fun onFailure(exception: Exception) {
        outcomes.add(Result.failure(exception))
    }

    companion object {
        internal val outcomes = LinkedBlockingQueue<Result<Token>>()
    }
}

@RunWith(AndroidJUnit4::class)
class AndroidAuthDeviceTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun store() = SpotifyDefaultCredentialStore(CLIENT, REDIRECT, context)

    private val server = MockWebServer()
    private val originalClient = HttpRequest.httpClient
    private val fixtureClient by lazy {
        HttpClient {
            expectSuccess = false
            install(
                createClientPlugin("LocalSpotifyTokenFixture") {
                    onRequest { request, _ ->
                        check(request.url.buildString() == "https://accounts.spotify.com/api/token")
                        request.url.takeFrom("http://127.0.0.1:${server.port}/api/token")
                    }
                },
            )
        }
    }

    @Before
    fun setup() {
        assertTrue(store().clear())
        DevicePkceActivity.outcomes.clear()
        server.start()
        HttpRequest.httpClient = fixtureClient
    }

    @After
    fun cleanup() {
        HttpRequest.httpClient = originalClient
        fixtureClient.close()
        server.close()
        assertTrue(store().clear())
    }

    @Test
    fun encryptedCredentialsRoundTripAndClear() =
        runBlocking {
            val token = Token("stored-access", "Bearer", 3600, "stored-grant", "user-read-private")
            val api =
                spotifyClientApi {
                    authorization { this.token = token }
                }.build()
            store().setSpotifyApi(api)
            val reopened = store()
            assertEquals(CredentialType.Pkce, reopened.credentialTypeStored)
            assertEquals(token.accessToken, reopened.spotifyToken?.accessToken)
            assertEquals(token.refreshToken, reopened.spotifyToken?.refreshToken)
            assertEquals(token.scopeString, reopened.spotifyToken?.scopeString)
            assertEquals(token.expiresAtOrNull, reopened.spotifyTokenExpiresAt)
            reopened.spotifyToken = Token("access-only", "Bearer", 3600)
            assertEquals(CredentialType.ImplicitGrant, store().credentialTypeStored)
            assertTrue(reopened.clear())
            assertNull(reopened.credentialTypeStored)
            assertNull(store().spotifyToken)
            assertNull(store().spotifyTokenExpiresAt)
        }

    @Test
    fun verifierCanOnlyBeConsumedOnceWithMatchingState() {
        store().saveSpotifyPkceAttempt(VERIFIER, "right")
        assertNull(store().consumeSpotifyPkceCodeVerifier("wrong"))
        assertNull(store().consumeSpotifyPkceCodeVerifier(null))
        assertEquals(VERIFIER, store().consumeSpotifyPkceCodeVerifier("right"))
        assertNull(store().consumeSpotifyPkceCodeVerifier("right"))
    }

    @Test
    fun restoresUnexpiredClientWithoutNetwork() =
        runBlocking {
            store().spotifyToken = Token("stored-access", "Bearer", 3600, "stored-grant")
            val client = store().getSpotifyClientPkceApi()
            assertEquals("stored-access", client?.token?.accessToken)
            assertEquals("stored-grant", client?.token?.refreshToken)
            assertEquals(0, server.requestCount)
        }

    @Test
    fun expiredTokenRefreshesAndPersistsRotatedGrant() =
        runBlocking {
            expireToken()
            tokenResponse()
            val client = withTimeout(10_000) { store().getSpotifyClientPkceApi() }
            assertEquals("fixture-access", client?.token?.accessToken)
            assertEquals("fixture-access", store().spotifyToken?.accessToken)
            assertEquals("fixture-grant", store().spotifyRefreshToken)
            assertTrue(store().spotifyTokenExpiresAt!! > System.currentTimeMillis())
            assertTokenRequest("grant_type=refresh_token", "refresh_token=stored-grant")
        }

    @Test
    fun invalidGrantIsRemovedAndRequiresReauthentication() =
        runBlocking {
            expireToken()
            rejectedGrantResponse()
            val failure = runCatching { withTimeout(10_000) { store().getSpotifyClientPkceApi() } }.exceptionOrNull()
            assertTrue("Expected reauthentication, got $failure", failure is ReAuthenticationNeededException)
            assertEquals("invalid_grant", (failure as ReAuthenticationNeededException).oauthErrorCode)
            assertEquals(400, failure.statusCode)
            val reopened = store()
            assertNull(reopened.spotifyRefreshToken)
            assertNull(reopened.credentialTypeStored)
            assertNull(reopened.getSpotifyClientPkceApi())
            assertTokenRequest("grant_type=refresh_token", "refresh_token=stored-grant")
        }

    @Test
    fun rejectedGrantLeavesUsableAccessTokenWithoutPkceCredentials() =
        runBlocking {
            store().spotifyToken = Token("stored-access", "Bearer", 3600, "stored-grant")
            val client = checkNotNull(store().getSpotifyClientPkceApi())
            rejectedGrantResponse()
            val failure = runCatching { withTimeout(10_000) { client.refreshToken() } }.exceptionOrNull()
            assertTrue("Expected reauthentication, got $failure", failure is ReAuthenticationNeededException)
            val reopened = store()
            assertNull(reopened.spotifyRefreshToken)
            assertEquals(CredentialType.ImplicitGrant, reopened.credentialTypeStored)
            assertEquals("stored-access", reopened.spotifyToken?.accessToken)
            assertTokenRequest("grant_type=refresh_token", "refresh_token=stored-grant")
        }

    @Test
    fun validCallbackExchangesCodeAndPersistsToken() {
        store().saveSpotifyPkceAttempt(VERIFIER, "right")
        tokenResponse()
        callback("code=device-code&state=right").use {
            assertEquals("fixture-access", outcome().getOrThrow().accessToken)
            assertEquals("fixture-access", store().spotifyToken?.accessToken)
            assertNull(store().consumeSpotifyPkceCodeVerifier("right"))
            assertTokenRequest("grant_type=authorization_code", "code=device-code", "code_verifier=$VERIFIER")
        }
    }

    @Test
    fun wrongStateFailsWithoutExchangingOrConsumingVerifier() {
        store().saveSpotifyPkceAttempt(VERIFIER, "right")
        callback("code=device-code&state=wrong").use {
            assertTrue(
                outcome()
                    .exceptionOrNull()
                    ?.message
                    .orEmpty()
                    .contains("callback state"),
            )
            assertEquals(0, server.requestCount)
            assertEquals(VERIFIER, store().consumeSpotifyPkceCodeVerifier("right"))
        }
    }

    @Test
    fun deniedCallbackFailsWithoutExchanging() {
        store().saveSpotifyPkceAttempt(VERIFIER, "right")
        callback("error=access_denied&state=right").use {
            assertTrue(outcome().isFailure)
            assertEquals(0, server.requestCount)
            assertNull(store().spotifyToken)
        }
    }

    @Test
    fun backDuringExchangeFinishesWithoutInvokingEitherCallback() {
        store().saveSpotifyPkceAttempt(VERIFIER, "right")
        val releaseResponse = java.util.concurrent.CountDownLatch(1)
        server.dispatcher =
            object : mockwebserver3.Dispatcher() {
                override fun dispatch(request: mockwebserver3.RecordedRequest): MockResponse {
                    releaseResponse.await(10, TimeUnit.SECONDS)
                    return fixtureToken()
                }
            }
        try {
            callback("code=device-code&state=right").use { scenario ->
                assertTokenRequest("grant_type=authorization_code")
                scenario.onActivity {
                    it.onBackPressedDispatcher.onBackPressed()
                    assertTrue("Back should finish the PKCE activity", it.isFinishing)
                }
            }
        } finally {
            releaseResponse.countDown()
        }
        assertNull(DevicePkceActivity.outcomes.poll(500, TimeUnit.MILLISECONDS))
        assertNull(store().spotifyToken)
    }

    private fun callback(query: String): ActivityScenario<DevicePkceActivity> =
        ActivityScenario.launch(
            Intent(Intent.ACTION_VIEW, Uri.parse("$REDIRECT?$query"), context, DevicePkceActivity::class.java),
        )

    private fun outcome(): Result<Token> =
        checkNotNull(DevicePkceActivity.outcomes.poll(10, TimeUnit.SECONDS)) {
            "No PKCE callback delivered"
        }

    private fun expireToken() {
        store().spotifyToken = Token("expired-access", "Bearer", 3600, "stored-grant")
        store().spotifyTokenExpiresAt = System.currentTimeMillis() - 1
    }

    private fun fixtureToken() =
        MockResponse
            .Builder()
            .body("""{"access_token":"fixture-access","token_type":"Bearer","expires_in":3600,"refresh_token":"fixture-grant"}""")
            .build()

    private fun tokenResponse() = server.enqueue(fixtureToken())

    private fun rejectedGrantResponse() {
        server.enqueue(
            MockResponse
                .Builder()
                .code(400)
                .body("""{"error":"invalid_grant","error_description":"revoked"}""")
                .build(),
        )
    }

    private fun assertTokenRequest(vararg fields: String) {
        val request = checkNotNull(server.takeRequest(10, TimeUnit.SECONDS))
        assertEquals("POST", request.method)
        assertEquals("/api/token", request.url.encodedPath)
        val body = request.body!!.utf8().split('&')
        fields.forEach { assertTrue("$it missing in $body", it in body) }
        assertTrue("client_id=$CLIENT" in body)
    }
}
