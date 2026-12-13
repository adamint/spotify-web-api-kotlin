package com.adamratzman.spotify.samples.swiftui

import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.getSpotifyPkceAuthorizationUrl
import com.adamratzman.spotify.getSpotifyPkceCodeChallenge
import com.adamratzman.spotify.spotifyClientPkceApi
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSURLComponents
import platform.Foundation.NSURLQueryItem
import kotlin.coroutines.cancellation.CancellationException

public class SampleTrack(val title: String, val artists: String)

public class SampleLibrary(val displayName: String, val tracks: List<SampleTrack>)

public class SampleSignInException(message: String) : Exception(message)

public class SpotifySampleClient(private val clientId: String) {
    private val scheme = "spotify-api-kotlin-sample"
    private val host = "callback"
    private val redirectUri = "$scheme://$host"

    @Throws(IllegalArgumentException::class)
    public fun authorizationUrl(verifier: String, state: String): String = getSpotifyPkceAuthorizationUrl(
        SpotifyScope.UserLibraryRead,
        clientId = clientId,
        redirectUri = redirectUri,
        codeChallenge = getSpotifyPkceCodeChallenge(verifier),
        state = state
    )

    @OptIn(ExperimentalForeignApi::class)
    @Throws(SampleSignInException::class)
    public fun authorizationCode(callbackUrl: String, expectedState: String): String {
        val callback = NSURLComponents.componentsWithString(callbackUrl)
        if (callback == null || callback.scheme != scheme || callback.host != host ||
            !callback.path.isNullOrEmpty() || callback.port != null ||
            callback.user != null || callback.password != null || callback.fragment != null
        ) {
            throw SampleSignInException("Spotify returned an unexpected callback URL.")
        }

        val query = callback.queryItems.orEmpty().filterIsInstance<NSURLQueryItem>().groupBy { it.name }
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
    public suspend fun loadLibrary(authorizationCode: String, verifier: String): SampleLibrary {
        val api = request("Couldn't exchange the Spotify authorization code.") {
            spotifyClientPkceApi(clientId, redirectUri, authorizationCode, verifier).build()
        }
        try {
            val profile = request("Couldn't load your Spotify profile.") { api.users.getClientProfile() }
            val tracks = request("Couldn't load your saved tracks.") { api.library.getSavedTracks(limit = 20) }
            return SampleLibrary(profile.displayName?.takeIf { it.isNotBlank() } ?: profile.id, tracks.items.map {
                SampleTrack(it.track.name, it.track.artists.mapNotNull { artist -> artist.name }.joinToString(", "))
            })
        } finally {
            api.shutdown()
        }
    }

    private suspend fun <T> request(message: String, block: suspend () -> T): T = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        throw SampleSignInException(message)
    }
}
