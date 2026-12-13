// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.samples.swiftui

import com.adamratzman.spotify.SpotifyException
import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.getSpotifyPkceAuthorizationUrl
import com.adamratzman.spotify.getSpotifyPkceCodeChallenge
import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.http.HttpRequestMethod
import com.adamratzman.spotify.models.AuthenticationError
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.spotifyClientPkceApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.serialization.json.Json
import platform.Foundation.NSURLComponents
import platform.Foundation.NSURLQueryItem
import kotlin.coroutines.cancellation.CancellationException

public class SampleSignInException(
    message: String,
) : Exception(message)

public class SpotifySampleClient private constructor(
    private val clientId: String,
    private val fixturePort: Int?,
) {
    public constructor(clientId: String) : this(clientId, null)

    private val scheme = "spotify-api-kotlin-sample"
    private val host = "callback"
    private val redirectUri = "$scheme://$host"

    @Throws(IllegalArgumentException::class)
    public fun authorizationUrl(
        verifier: String,
        state: String,
    ): String =
        getSpotifyPkceAuthorizationUrl(
            *sampleScopes.toTypedArray(),
            clientId = clientId,
            redirectUri = redirectUri,
            codeChallenge = getSpotifyPkceCodeChallenge(verifier),
            state = state,
        )

    @OptIn(ExperimentalForeignApi::class)
    @Throws(SampleSignInException::class)
    public fun authorizationCode(
        callbackUrl: String,
        expectedState: String,
    ): String {
        val callback = NSURLComponents.componentsWithString(callbackUrl)
        if (callback == null || callback.scheme != scheme || callback.host != host ||
            callback.path.orEmpty() !in setOf("", "/") || callback.port != null ||
            callback.user != null || callback.password != null || callback.fragment != null
        ) {
            throw SampleSignInException("Spotify returned an unexpected callback URL.")
        }

        val query =
            callback.queryItems
                .orEmpty()
                .filterIsInstance<NSURLQueryItem>()
                .groupBy { it.name }
        if (expectedState.isBlank() || query["state"]?.singleOrNull()?.value != expectedState) {
            throw SampleSignInException("Spotify sign-in state did not match. Try signing in again.")
        }
        if ("error" in query) {
            throw SampleSignInException("Spotify did not authorize sign-in.")
        }
        return query["code"]?.singleOrNull()?.value?.takeIf { it.isNotBlank() }
            ?: throw SampleSignInException("Spotify did not return an authorization code.")
    }

    @Throws(SampleSignInException::class, CancellationException::class)
    public suspend fun signIn(
        authorizationCode: String,
        verifier: String,
    ): SampleSession {
        if (fixturePort != null) throw SampleSignInException("Use a fixture session instead of Spotify sign-in.")
        try {
            val playback = PlayerCommandResponses()
            val api =
                spotifyClientPkceApi(clientId, redirectUri, authorizationCode, verifier) {
                    useCache = false
                    httpResponseSubscriber = { request, response -> playback.observe(request, response) }
                }.build()
            return SampleSession(api, sampleScopes.map { it.uri }, playback)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            throw SampleSignInException("Couldn't exchange the Spotify authorization code.")
        }
    }

    @Throws(SampleSignInException::class, CancellationException::class)
    public suspend fun restore(token: SampleToken): SampleSession =
        try {
            val sdkToken =
                Token.restore(
                    token.accessToken,
                    token.expiryMillis.takeUnless { it == Long.MAX_VALUE },
                    token.refreshToken,
                    SpotifyScope.entries.filter { it.uri in token.scopes },
                )
            val playback = PlayerCommandResponses()
            val api =
                spotifyClientPkceApi(clientId, redirectUri, sdkToken) {
                    useCache = false
                    httpResponseSubscriber = { request, response -> playback.observe(request, response) }
                    fixturePort?.let { port ->
                        val origin = "http://127.0.0.1:$port"
                        proxyBaseUrl = "$origin/v1"
                        refreshTokenProducer = { fixtureRefresh(origin, it.token.refreshToken) }
                    }
                }.build()
            SampleSession(api, token.scopes, playback)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            throw SampleSignInException("Couldn't restore the Spotify session.")
        }

    public companion object {
        public fun fixture(port: Int): SpotifySampleClient = SpotifySampleClient("fixture-client", port)

        public fun fixtureToken(grant: String): SampleToken = SampleToken("fixture-expired-token", grant, 0, sampleScopes.map { it.uri })
    }

    private suspend fun fixtureRefresh(
        origin: String,
        refreshToken: String?,
    ): Token {
        val response =
            HttpRequest(
                "$origin/api/token",
                HttpRequestMethod.POST,
                mapOf("grant_type" to "refresh_token", "refresh_token" to refreshToken, "client_id" to clientId),
                null,
                "application/x-www-form-urlencoded",
            ).execute()
        if (response.responseCode !in 200..299) {
            val error =
                SpotifyException.BadRequestException(
                    fixtureJson.decodeFromString(AuthenticationError.serializer(), response.body),
                    response.responseCode,
                )
            if (error.statusCode == 400 && error.reason == "invalid_grant") {
                throw SpotifyException.ReAuthenticationNeededException(error)
            }
            throw error
        }
        return fixtureJson.decodeFromString(Token.serializer(), response.body)
    }
}

private val fixtureJson = Json { ignoreUnknownKeys = true }

private val sampleScopes =
    listOf(
        SpotifyScope.UserReadPrivate,
        SpotifyScope.UserLibraryRead,
        SpotifyScope.UserTopRead,
        SpotifyScope.PlaylistReadPrivate,
        SpotifyScope.PlaylistReadCollaborative,
        SpotifyScope.UserReadPlaybackState,
        SpotifyScope.UserModifyPlaybackState,
    )
