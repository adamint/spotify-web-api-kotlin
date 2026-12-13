// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.samples.swiftui

import com.adamratzman.spotify.SpotifyClientApi
import com.adamratzman.spotify.SpotifyException
import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.http.HttpRequestMethod
import com.adamratzman.spotify.http.HttpResponse
import com.adamratzman.spotify.models.Episode
import com.adamratzman.spotify.models.LocalTrack
import com.adamratzman.spotify.models.PagingObject
import com.adamratzman.spotify.models.PodcastEpisodeTrack
import com.adamratzman.spotify.models.SavedTrack
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.models.Track
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.coroutines.cancellation.CancellationException

public class SampleToken(
    val accessToken: String,
    val refreshToken: String?,
    val expiryMillis: Long,
    val scopes: List<String>,
)

public class SampleRow(
    val title: String,
    val subtitle: String?,
)

public class SampleProfile(
    val displayName: String,
    val userId: String,
    val product: String?,
)

public class SamplePlayback(
    val title: String,
    val isPlaying: Boolean,
)

public class SampleTrackPage internal constructor(
    internal val source: PagingObject<SavedTrack>,
) {
    public val tracks: List<SampleRow> = source.items.map { it.track.toRow() }
    public val hasNext: Boolean = source.next != null
}

public class SampleSession internal constructor(
    private val api: SpotifyClientApi,
    scopes: List<String>,
    private val playbackResponses: PlayerCommandResponses,
) {
    private var grantedScopes = scopes
    public var needsSignIn: Boolean = false
        private set

    public fun tokenSnapshot(): SampleToken {
        val token = api.token
        // The SDK's raw granted scopes are serialized but not exposed as a public getter.
        Json
            .encodeToJsonElement(Token.serializer(), token)
            .jsonObject["scope"]
            ?.jsonPrimitive
            ?.contentOrNull
            ?.let { grantedScopes = it.split(" ").filter(String::isNotBlank) }
        return SampleToken(token.accessToken, token.refreshToken, token.expiresAt, grantedScopes)
    }

    @Throws(SampleSignInException::class, CancellationException::class)
    public suspend fun profile(): SampleProfile =
        request("Couldn't load your Spotify profile.") {
            val profile = api.users.getClientProfile()
            SampleProfile(profile.displayName?.takeIf(String::isNotBlank) ?: profile.id, profile.id, profile.product)
        }

    @Throws(SampleSignInException::class, CancellationException::class)
    public suspend fun savedTracks(): SampleTrackPage =
        request("Couldn't load your saved tracks.") {
            SampleTrackPage(api.library.getSavedTracks(limit = 10))
        }

    @Throws(SampleSignInException::class, CancellationException::class)
    public suspend fun nextSavedTracks(page: SampleTrackPage): SampleTrackPage? =
        request("Couldn't load the next page of saved tracks.") { page.source.getNext()?.let(::SampleTrackPage) }

    @Throws(SampleSignInException::class, CancellationException::class)
    public suspend fun topArtists(): List<SampleRow> =
        request("Couldn't load your top artists.") {
            api.personalization.getTopArtists(limit = 10).items.mapNotNull { artist ->
                artist.name?.let { SampleRow(it, null) }
            }
        }

    @Throws(SampleSignInException::class, CancellationException::class)
    public suspend fun playlists(): List<SampleRow> =
        request("Couldn't load your playlists.") {
            api.playlists
                .getClientPlaylists(limit = 10)
                .items
                .map { SampleRow(it.name, it.description) }
        }

    @Throws(SampleSignInException::class, CancellationException::class)
    public suspend fun search(query: String): List<SampleRow> =
        request("Couldn't search for tracks.") {
            api.search
                .searchTrack(query, limit = 10)
                .items
                .map(Track::toRow)
        }

    @Throws(SampleSignInException::class, CancellationException::class)
    public suspend fun nowPlaying(): SamplePlayback =
        request("Couldn't load playback.", playback = true) {
            val playback = api.player.getCurrentlyPlaying()
            val title =
                when (val item = playback?.item) {
                    is Track -> item.name
                    is Episode -> item.name
                    is PodcastEpisodeTrack -> item.name
                    is LocalTrack -> item.name?.takeIf(String::isNotBlank) ?: "Local track"
                    null -> "Nothing playing"
                    else -> "Unknown playback item"
                }
            SamplePlayback(title, playback?.isPlaying == true)
        }

    @Throws(SampleSignInException::class, CancellationException::class)
    public suspend fun playerCommand(command: SamplePlayerCommand): SamplePlayback =
        request("Couldn't change playback.", playback = true) {
            playbackResponses.run(command) {
                when (command) {
                    SamplePlayerCommand.Play -> {
                        api.player.resume()
                    }

                    SamplePlayerCommand.Pause -> {
                        api.player.pause()
                    }

                    SamplePlayerCommand.Next -> {
                        api.player.skipForward()
                    }
                }
            }
            nowPlaying()
        }

    @Throws(SampleSignInException::class, CancellationException::class)
    public suspend fun forceRefresh(): SampleToken =
        request("Couldn't refresh the Spotify token.") {
            api.refreshToken()
            tokenSnapshot()
        }

    public fun close() {
        api.shutdown()
    }

    private suspend fun <T> request(
        message: String,
        playback: Boolean = false,
        block: suspend () -> T,
    ): T =
        try {
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: SpotifyException.ReAuthenticationNeededException) {
            needsSignIn = true
            throw SampleSignInException("Your Spotify session expired. Sign in again.")
        } catch (error: SpotifyException.BadRequestException) {
            if (error.statusCode == 400 && error.reason == "invalid_grant") {
                needsSignIn = true
                throw SampleSignInException("Your Spotify session expired. Sign in again.")
            }
            throw SampleSignInException(
                when {
                    playback && error.statusCode == 404 -> {
                        "No active Spotify device. Start Spotify on a device and try again."
                    }

                    playback && (error.reason == "PREMIUM_REQUIRED" || error.statusCode == 403) -> {
                        "Playback control needs Spotify Premium and access to this device."
                    }

                    else -> {
                        message
                    }
                },
            )
        } catch (error: SampleSignInException) {
            throw error
        } catch (_: Exception) {
            throw SampleSignInException(message)
        }
}

public enum class SamplePlayerCommand(
    internal val path: String,
    internal val method: HttpRequestMethod,
) {
    Play("/me/player/play", HttpRequestMethod.PUT),
    Pause("/me/player/pause", HttpRequestMethod.PUT),
    Next("/me/player/next", HttpRequestMethod.POST),
}

internal class PlayerCommandResponses {
    private val mutex = Mutex()
    private var pending: SamplePlayerCommand? = null
    private var acknowledged = false

    fun observe(
        request: HttpRequest,
        response: HttpResponse,
    ) {
        val command = pending ?: return
        if (response.responseCode == 204 && request.method == command.method &&
            request.url.substringBefore('?').endsWith(command.path)
        ) {
            acknowledged = true
        }
    }

    suspend fun run(
        command: SamplePlayerCommand,
        send: suspend () -> Unit,
    ) = mutex.withLock {
        pending = command
        acknowledged = false
        try {
            send()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            // The Native SDK's non-null write path can throw after Spotify has accepted a 204.
            if (!acknowledged || error is SpotifyException) throw error
        } finally {
            pending = null
        }
    }
}

private fun Track.toRow(): SampleRow = SampleRow(name, artists.mapNotNull { it.name }.joinToString(", "))
