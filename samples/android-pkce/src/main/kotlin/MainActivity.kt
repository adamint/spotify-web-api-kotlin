// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.samples.pkce

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.adamratzman.spotify.SpotifyClientApi
import com.adamratzman.spotify.SpotifyException.BadRequestException
import com.adamratzman.spotify.SpotifyException.ReAuthenticationNeededException
import com.adamratzman.spotify.auth.SpotifyDefaultCredentialStore
import com.adamratzman.spotify.auth.pkce.startSpotifyClientPkceLoginActivity
import com.adamratzman.spotify.models.PagingObject
import com.adamratzman.spotify.models.SavedTrack
import com.adamratzman.spotify.notifications.AbstractSpotifyBroadcastReceiver
import com.adamratzman.spotify.notifications.SpotifyBroadcastType
import com.adamratzman.spotify.notifications.SpotifyMetadataChangedData
import com.adamratzman.spotify.notifications.SpotifyPlaybackStateChangedData
import com.adamratzman.spotify.notifications.SpotifyQueueChangedData
import com.adamratzman.spotify.notifications.registerSpotifyBroadcastReceiver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.text.DateFormat
import java.util.Date

class MainActivity : AppCompatActivity() {
    private val offline = (BuildConfig.DEBUG || BuildConfig.OFFLINE_SMOKE) && BuildConfig.SPOTIFY_CLIENT_ID.isEmpty()
    private val store by lazy {
        SpotifyDefaultCredentialStore(
            BuildConfig.SPOTIFY_CLIENT_ID,
            BuildConfig.SPOTIFY_REDIRECT_URI_PKCE,
            if (offline) OfflinePreferences(applicationContext) else applicationContext,
        )
    }
    private lateinit var screen: LinearLayout
    private lateinit var output: TextView
    private lateinit var signOut: Button
    private var broadcastOutput: TextView? = null
    private var broadcastTrack: SpotifyMetadataChangedData? = null
    private var broadcastPlayback: SpotifyPlaybackStateChangedData? = null
    private var broadcastQueue: SpotifyQueueChangedData? = null
    private var savedPage: PagingObject<SavedTrack>? = null
    private val savedNames = mutableListOf<String>()
    private var request: Job? = null
    private val receiver =
        object : AbstractSpotifyBroadcastReceiver() {
            override fun onMetadataChanged(data: SpotifyMetadataChangedData) {
                broadcastTrack = data
                showBroadcast()
            }

            override fun onPlaybackStateChanged(data: SpotifyPlaybackStateChangedData) {
                broadcastPlayback = data
                showBroadcast()
            }

            override fun onQueueChanged(data: SpotifyQueueChangedData) {
                broadcastQueue = data
                showBroadcast()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = column()
        val header = row()
        header
            .action(if (offline) "Offline profile" else "Sign in with Spotify") {
                if (offline) profile() else startSpotifyClientPkceLoginActivity(CallbackActivity::class.java)
            }.isEnabled = offline || BuildConfig.SPOTIFY_CLIENT_ID.isNotEmpty()
        signOut =
            header
                .action("Sign out") {
                    resetSessionViews()
                    store.clear()
                    signOut.isEnabled = false
                    open("Profile")
                    output.text = "Signed out on this device."
                }.apply { isEnabled = false }
        root.addView(header)
        root.addView(
            row().apply {
                action("Profile", ::profile)
                action("Saved", ::saved)
                action("Top artists", ::topArtists)
                action("Playlists", ::playlists)
            },
        )
        root.addView(
            row().apply {
                action("Search", ::search)
                action("Player", ::player)
                action("Broadcasts", ::broadcasts)
            },
        )
        screen = column()
        root.addView(screen)
        setContentView(
            ScrollView(this).apply {
                addView(root)
                ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
                    val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                    val margin = (12 * resources.displayMetrics.density).toInt()
                    view.setPadding(bars.left + margin, bars.top, bars.right + margin, bars.bottom)
                    insets
                }
            },
        )
        open("Profile")
        output.text =
            if (offline) {
                "Using the local fixture. No Spotify account required."
            } else {
                "Sign in with Spotify. Set spotifySampleClientId at build time."
            }
        signOut.isEnabled = !offline && hasCredentials()
        if (offline || signOut.isEnabled) profile()
    }

    override fun onStart() {
        super.onStart()
        registerSpotifyBroadcastReceiver(receiver, *SpotifyBroadcastType.entries.toTypedArray())
    }

    override fun onResume() {
        super.onResume()
        signOut.isEnabled = !offline && hasCredentials()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == SIGN_IN_COMPLETED) {
            resetSessionViews()
            signOut.isEnabled = !offline && hasCredentials()
            profile()
        }
    }

    override fun onStop() {
        unregisterReceiver(receiver)
        super.onStop()
    }

    private fun hasCredentials() =
        BuildConfig.SPOTIFY_CLIENT_ID.isNotEmpty() &&
            (store.spotifyToken != null || store.spotifyRefreshToken != null)

    private fun resetSessionViews() {
        request?.cancel()
        request = null
        savedPage = null
        savedNames.clear()
    }

    private fun profile() {
        open("Profile") {
            action("Force token refresh") {
                load("Refresh") { api ->
                    api.refreshToken()
                    val expiry = store.spotifyTokenExpiresAt?.let { DateFormat.getDateTimeInstance().format(Date(it)) }
                    "Token refreshed. Expires: ${expiry ?: "unknown"}"
                }
            }
        }
        load("Profile") { api ->
            val profile = api.users.getClientProfile()
            "Signed in as ${profile.displayName ?: profile.id}"
        }
    }

    private fun saved() {
        savedPage = null
        savedNames.clear()
        lateinit var more: Button
        open("Saved tracks") {
            more = action("Load more") { savedTracks(firstPage = false, more) }
        }
        savedTracks(firstPage = true, more)
    }

    private fun savedTracks(
        firstPage: Boolean,
        more: Button,
    ) {
        more.isEnabled = false
        load("Saved tracks") { api ->
            try {
                val next = if (firstPage) api.library.getSavedTracks(limit = 5) else savedPage?.getNext()
                savedPage = next
                savedNames += next?.items.orEmpty().map { it.track.name }
                savedNames.asListText("No saved tracks.")
            } finally {
                more.isEnabled = savedPage?.next != null
            }
        }
    }

    private fun topArtists() {
        open("Top artists")
        load("Top artists") { api ->
            api.personalization
                .getTopArtists(limit = 10)
                .items
                .mapNotNull { it.name }
                .asListText("No top artists yet.")
        }
    }

    private fun playlists() {
        open("Playlists")
        load("Playlists") { api ->
            api.playlists
                .getClientPlaylists(limit = 10)
                .items
                .map { it.name }
                .asListText("No playlists.")
        }
    }

    private fun search() {
        open("Track search") {
            val query =
                EditText(context).apply {
                    hint = "Track name"
                    inputType = InputType.TYPE_CLASS_TEXT
                    if (offline) setText("sample")
                }
            addView(query)
            action("Search tracks") {
                val term = query.text.toString().trim()
                if (term.isEmpty()) {
                    output.text = "Enter a track name."
                    return@action
                }
                load("Search") { api ->
                    api.search
                        .searchTrack(term, limit = 5)
                        .items
                        .map { it.name }
                        .asListText("No tracks found.")
                }
            }
        }
    }

    private fun player() {
        open("Now playing") {
            addView(
                row().apply {
                    action("Play") { control("Play requested") { player.resume() } }
                    action("Pause") { control("Pause requested") { player.pause() } }
                    action("Next") { control("Next requested") { player.skipForward() } }
                },
            )
            action("Reload now playing") { load("Player", playback = true) { it.nowPlaying() } }
        }
        load("Player", playback = true) { it.nowPlaying() }
    }

    private suspend fun SpotifyClientApi.nowPlaying(): String {
        val current = player.getCurrentlyPlaying() ?: return "Nothing playing. Open Spotify on an active device."
        val item = current.item ?: return "Nothing playing. Open Spotify on an active device."
        val name = item.asTrack?.name ?: item.asPodcastEpisodeTrack?.name ?: item.asLocalTrack?.name ?: item.uri.uri
        return "$name — ${if (current.isPlaying) "Playing" else "Paused"}"
    }

    private fun control(
        label: String,
        action: suspend SpotifyClientApi.() -> Unit,
    ) {
        load(label, playback = true) { api ->
            api.action()
            "$label\n${api.nowPlaying()}"
        }
    }

    private fun broadcasts() {
        open("Now playing (broadcasts)") {
            addView(
                TextView(context).apply {
                    text = "Enable Device Broadcast Status in Spotify Settings and play something on this device."
                },
            )
            broadcastOutput = TextView(context).also(::addView)
        }
        showBroadcast()
    }

    private fun showBroadcast() {
        broadcastOutput?.text =
            listOf(
                broadcastTrack?.let {
                    "${it.trackName} — ${it.artistName}\nAlbum: ${it.albumName}\nLength: ${it.trackLengthInSec} s"
                } ?: "Waiting for Spotify broadcasts",
                broadcastPlayback?.let {
                    "${if (it.playing) "Playing" else "Paused"} at ${it.positionInMs} ms"
                } ?: "No playback state yet",
                broadcastQueue?.let {
                    if (it.timeSentInMs > 0) {
                        "Queue changed at ${DateFormat.getTimeInstance().format(Date(it.timeSentInMs))}"
                    } else {
                        "Queue changed"
                    }
                } ?: "No queue change yet",
            ).joinToString("\n\n")
    }

    private fun open(
        title: String,
        controls: LinearLayout.() -> Unit = {},
    ) {
        request?.cancel()
        broadcastOutput = null
        screen.removeAllViews()
        screen.addView(
            TextView(this).apply {
                text = title
                textSize = 22f
            },
        )
        screen.controls()
        output = TextView(this).apply { textSize = 16f }
        screen.addView(output)
    }

    private fun load(
        label: String,
        playback: Boolean = false,
        action: suspend (SpotifyClientApi) -> String,
    ) {
        request?.cancel()
        output.text = "Loading…"
        val resultView = output
        request =
            lifecycleScope.launch {
                resultView.text =
                    try {
                        withTimeout(15_000) {
                            val api = if (offline) store.offlineClient() else store.getSpotifyClientPkceApi()
                            if (api == null) "Sign in with Spotify first." else action(api)
                        }
                    } catch (_: TimeoutCancellationException) {
                        "$label timed out. Try again."
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: ReAuthenticationNeededException) {
                        "Spotify needs you to sign in again."
                    } catch (error: BadRequestException) {
                        when {
                            playback && error.statusCode == 404 -> "No active Spotify device. Start playback in Spotify."
                            playback && error.statusCode == 403 -> "Playback control needs Spotify Premium and playback permission."
                            else -> "$label failed (Spotify HTTP ${error.statusCode ?: "unknown"}). Try signing in again."
                        }
                    } catch (error: Exception) {
                        "$label failed (${error.javaClass.simpleName}). ${if (offline) "Check the fixture server." else "Try again."}"
                    }
            }
    }

    private fun List<String>.asListText(empty: String) = if (isEmpty()) empty else joinToString("\n")

    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun row() = LinearLayout(this)

    private fun LinearLayout.action(
        label: String,
        click: () -> Unit,
    ): Button =
        Button(context).apply {
            text = label
            isAllCaps = false
            setOnClickListener { click() }
            if (orientation == LinearLayout.HORIZONTAL) {
                addView(this, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            } else {
                addView(this)
            }
        }
}
