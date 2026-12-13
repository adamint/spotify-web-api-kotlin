// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
import com.adamratzman.spotify.SpotifyClientApi
import com.adamratzman.spotify.SpotifyException
import com.adamratzman.spotify.endpoints.pub.SearchApi.SearchType
import com.adamratzman.spotify.models.Episode
import com.adamratzman.spotify.models.LocalTrack
import com.adamratzman.spotify.models.PagingObject
import com.adamratzman.spotify.models.PodcastEpisodeTrack
import com.adamratzman.spotify.models.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val NO_DEVICE = "No active Spotify device. Open Spotify and start playing on a device."
private const val PREMIUM = "Playback controls require Spotify Premium."

internal class BrowserDashboard(
    private val ui: LoginBrowser,
    private val api: SpotifyClientApi,
    private val scope: CoroutineScope,
    private val signOut: (String) -> Unit,
) {
    private val requests = Mutex()

    fun start() {
        for (id in listOf("saved-list", "playlist-list", "top-list", "search-artists", "search-tracks", "profile-name")) {
            ui.text(id, "")
        }
        ui.image("profile-avatar", null)
        run("profile-status") {
            val profile = api.users.getClientProfile()
            ui.text("profile-name", profile.displayName ?: profile.id)
            ui.image(
                "profile-avatar",
                profile.images
                    .orEmpty()
                    .firstOrNull()
                    ?.url,
            )
        }
        paged("saved", { api.library.getSavedTracks(limit = 20) }) { it.track.label() }
        paged("playlist", { api.playlists.getClientPlaylists(limit = 20) }) { it.name }
        run("top-status") {
            val artists = api.personalization.getTopArtists(limit = 10).items
            artists.forEach { ui.appendItem("top-list", it.name ?: it.id) }
            if (artists.isEmpty()) ui.text("top-status", "No top artists yet.")
        }
        ui.text("search-status", "")
        action("run-sample", "search-status") {
            ui.text("search-artists", "")
            ui.text("search-tracks", "")
            val query = ui.input("artist-query").trim()
            if (query.isEmpty()) {
                ui.text("search-status", "Enter a track or artist name.")
            } else {
                val results = api.search.search(query, SearchType.Artist, SearchType.Track, limit = 10)
                val artists = results.artists?.items.orEmpty()
                val tracks = results.tracks?.items.orEmpty()
                artists.forEach { ui.appendItem("search-artists", it.name ?: it.id) }
                tracks.forEach { ui.appendItem("search-tracks", it.label()) }
                ui.text("search-status", if (artists.isEmpty() && tracks.isEmpty()) "No tracks or artists found." else "")
            }
        }
        action("player-update", "player-status", ::updatePlayer)
        action("player-play", "player-status") {
            api.player.resume()
            updatePlayer()
        }
        action("player-pause", "player-status") {
            api.player.pause()
            updatePlayer()
        }
        action("player-next", "player-status") {
            api.player.skipForward()
            updatePlayer()
        }
        run("player-status", block = ::updatePlayer)
        ui.text("refresh-status", "")
        action("force-refresh", "refresh-status") {
            api.refreshToken()
            ui.text("refresh-status", "Token refreshed.")
        }
        scope.launch {
            while (isActive) {
                delay(5_000)
                requests.withLock {
                    if (api.token.shouldRefresh()) {
                        guarded("refresh-status") {
                            api.refreshToken()
                            ui.text("refresh-status", "Token refreshed automatically.")
                        }
                    }
                }
            }
        }
    }

    private fun Track.label(): String = if (artists.isEmpty()) name else "$name — ${artists.joinToString { it.name ?: it.id }}"

    private fun <T : Any> paged(
        id: String,
        first: suspend () -> PagingObject<T>,
        label: (T) -> String,
    ) {
        var page: PagingObject<T>? = null
        val status = "$id-status"
        val more = "$id-more"

        fun append(result: PagingObject<T>?) {
            page = result
            result?.items.orEmpty().forEach { ui.appendItem("$id-list", label(it)) }
            ui.visible(more, result?.next != null)
        }
        ui.visible(more, false)
        run(status) {
            val result = first()
            append(result)
            if (result.items.isEmpty()) ui.text(status, "No items yet.")
        }
        action(more, status) { append(page?.getNext()) }
    }

    private suspend fun updatePlayer() {
        val current = api.player.getCurrentlyPlaying()
        val item = current?.item
        val name =
            when (item) {
                is Track -> item.label()
                is Episode -> item.name
                is PodcastEpisodeTrack -> item.name
                is LocalTrack -> item.name
                else -> null
            }
        val message =
            when {
                name != null -> "${if (current?.isPlaying == true) "Playing" else "Paused"}: $name"
                api.player.getDevices().none { it.isActive } -> NO_DEVICE
                else -> "Nothing is playing."
            }
        ui.text("player-status", message)
    }

    private fun action(
        id: String,
        status: String,
        block: suspend () -> Unit,
    ) {
        ui.disabled(id, false)
        ui.onClick(id) { run(status, id, block) }
    }

    private fun run(
        status: String,
        button: String? = null,
        block: suspend () -> Unit,
    ) {
        scope.launch {
            if (button != null) ui.disabled(button, true)
            try {
                requests.withLock { guarded(status, block) }
            } finally {
                if (isActive && button != null) ui.disabled(button, false)
            }
        }
    }

    private suspend fun guarded(
        status: String,
        block: suspend () -> Unit,
    ) {
        ui.text(status, "")
        try {
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: SpotifyException.ReAuthenticationNeededException) {
            signOut("Spotify session needs authorization again. Sign in again.")
        } catch (error: SpotifyException.BadRequestException) {
            val details = "${error.reason.orEmpty()} ${error.message.orEmpty()}"
            when {
                error.statusCode == 400 && error.reason == "invalid_grant" -> {
                    signOut("Spotify rejected the refresh token. Sign in again.")
                }

                status == "player-status" && (
                    details.contains("NO_ACTIVE_DEVICE", true) ||
                        details.contains("no active device", true) || error.statusCode == 404
                ) -> {
                    ui.text(status, NO_DEVICE)
                }

                status == "player-status" && (details.contains("premium", true) || error.statusCode == 403) -> {
                    ui.text(
                        status,
                        if (details.contains("premium", true)) {
                            PREMIUM
                        } else {
                            "Spotify refused playback access. Check your Premium subscription and app permissions."
                        },
                    )
                }

                else -> {
                    ui.text(status, "Spotify request failed${error.statusCode?.let { " (HTTP $it)" }.orEmpty()}. Try again.")
                }
            }
        } catch (_: Exception) {
            ui.text(status, "Could not complete this Spotify request. Try again.")
        }
    }
}

internal val dashboardHtml =
    """
    <style>
        :root { color-scheme: light dark; font: 16px/1.5 system-ui, sans-serif; }
        body { max-width: 72rem; margin: auto; padding: 1.5rem; }
        h1, h2, h3 { line-height: 1.2; }
        #dashboard:not([hidden]) { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 21rem), 1fr)); gap: 1rem; }
        section { padding: 1rem; border: 1px solid GrayText; border-radius: .6rem; overflow-wrap: anywhere; }
        header, .wide { margin-bottom: 1rem; }
        .wide { grid-column: 1 / -1; }
        section h2 { margin-top: 0; }
        button, input { font: inherit; padding: .35rem .65rem; margin: .2rem 0; }
        button:not(:disabled) { cursor: pointer; }
        ul { padding-inline-start: 1.5rem; }
        li + li { margin-top: .3rem; }
        [role=status]:empty, ul:empty { display: none; }
        #profile-avatar { width: 64px; height: 64px; object-fit: cover; border-radius: 50%; }
    </style>
    <header>
        <h1>Spotify browser sample</h1>
        <p id="fixture-mode" hidden>Uses a local HTTP fixture, not a live Spotify account.</p>
        <button id="spotify-sign-in" type="button" hidden>Sign in with Spotify</button>
        <button id="spotify-sign-out" type="button" hidden>Sign out</button>
        <button id="retry-fixture" type="button" hidden>Restart fixture session</button>
        <p id="spotify-login-status" role="status"></p>
    </header>
    <main id="dashboard" hidden>
        <section aria-labelledby="profile-heading">
            <h2 id="profile-heading">Profile</h2>
            <img id="profile-avatar" alt="Profile avatar" hidden>
            <p id="profile-name"></p>
            <p id="profile-status" role="status"></p>
        </section>
        <section aria-labelledby="saved-heading">
            <h2 id="saved-heading">Saved tracks</h2>
            <ul id="saved-list"></ul>
            <button id="saved-more" type="button" hidden>Load more saved tracks</button>
            <p id="saved-status" role="status"></p>
        </section>
        <section aria-labelledby="top-heading">
            <h2 id="top-heading">Top artists</h2>
            <ul id="top-list"></ul>
            <p id="top-status" role="status"></p>
        </section>
        <section aria-labelledby="playlist-heading">
            <h2 id="playlist-heading">Your playlists</h2>
            <ul id="playlist-list"></ul>
            <button id="playlist-more" type="button" hidden>Load more playlists</button>
            <p id="playlist-status" role="status"></p>
        </section>
        <section aria-labelledby="search-heading">
            <h2 id="search-heading">Search tracks and artists</h2>
            <label for="artist-query">Track or artist name</label>
            <input id="artist-query" value="sample">
            <button id="run-sample" type="button">Search</button>
            <p id="search-status" role="status"></p>
            <h3>Tracks</h3><ul id="search-tracks"></ul>
            <h3>Artists</h3><ul id="search-artists"></ul>
        </section>
        <section aria-labelledby="player-heading">
            <h2 id="player-heading">Now playing</h2>
            <button id="player-update" type="button">Check playback</button>
            <button id="player-play" type="button">Play</button>
            <button id="player-pause" type="button">Pause</button>
            <button id="player-next" type="button">Next</button>
            <p id="player-status" role="status"></p>
        </section>
        <section aria-labelledby="token-heading" class="wide">
            <h2 id="token-heading">Session token</h2>
            <p id="token-expiry"></p>
            <button id="force-refresh" type="button">Force token refresh</button>
            <p id="refresh-status" role="status"></p>
        </section>
    </main>
    """.trimIndent()
