// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.notifications

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class SpotifyBroadcastDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val received = LinkedBlockingQueue<SpotifyBroadcastEventData>()
    private val receiver =
        object : AbstractSpotifyBroadcastReceiver() {
            override fun onMetadataChanged(data: SpotifyMetadataChangedData) {
                received.add(data)
            }

            override fun onPlaybackStateChanged(data: SpotifyPlaybackStateChangedData) {
                received.add(data)
            }

            override fun onQueueChanged(data: SpotifyQueueChangedData) {
                received.add(data)
            }
        }

    @Before
    fun registerReceiver() {
        context.registerSpotifyBroadcastReceiver(receiver, *SpotifyBroadcastType.entries.toTypedArray())
    }

    @After
    fun unregisterReceiver() {
        context.unregisterReceiver(receiver)
    }

    @Test
    fun dispatchesSpotifyMetadataPlaybackAndQueueBroadcasts() {
        send(metadataIntent())
        val metadata = nextEvent() as SpotifyMetadataChangedData
        assertEquals("spotify:track:fixture", metadata.playableUri.uri)
        assertEquals("Fixture Artist", metadata.artistName)
        assertEquals("Fixture Album", metadata.albumName)
        assertEquals("Fixture Track", metadata.trackName)
        assertEquals(180, metadata.trackLengthInSec)
        assertEquals(100L, metadata.timeSentInMs)
        send(
            Intent("com.spotify.music.playbackstatechanged")
                .putExtra("playing", true)
                .putExtra("playbackPosition", 1234)
                .putExtra("timeSent", 200L),
        )
        assertEquals(SpotifyPlaybackStateChangedData(true, 1234, 200L), nextEvent())
        send(Intent("com.spotify.music.queuechanged").putExtra("timeSent", 300L))
        assertEquals(300L, (nextEvent() as SpotifyQueueChangedData).timeSentInMs)
    }

    @Test
    fun ignoresMetadataMissingAnyRequiredExtra() {
        for (extra in listOf("id", "artist", "album", "track")) {
            send(metadataIntent().apply { removeExtra(extra) })
        }
        send(Intent("com.spotify.music.metadatachanged"))
        send(Intent("com.spotify.music.queuechanged").putExtra("timeSent", 300L))
        assertEquals(300L, (nextEvent() as SpotifyQueueChangedData).timeSentInMs)
        assertNull(received.poll(250, TimeUnit.MILLISECONDS))
    }

    @Test
    fun usesDefaultsForMissingOptionalExtras() {
        send(
            metadataIntent().apply {
                removeExtra("length")
                removeExtra("timeSent")
            },
        )
        val metadata = nextEvent() as SpotifyMetadataChangedData
        assertEquals(0, metadata.trackLengthInSec)
        assertEquals(0L, metadata.timeSentInMs)
        send(Intent("com.spotify.music.playbackstatechanged"))
        assertEquals(SpotifyPlaybackStateChangedData(false, 0, 0L), nextEvent())
        send(Intent("com.spotify.music.queuechanged"))
        assertEquals(0L, (nextEvent() as SpotifyQueueChangedData).timeSentInMs)
    }

    private fun send(intent: Intent) {
        context.sendBroadcast(intent.setPackage(context.packageName))
    }

    private fun nextEvent(): SpotifyBroadcastEventData =
        checkNotNull(received.poll(5, TimeUnit.SECONDS)) {
            "No Spotify broadcast callback received"
        }

    private fun metadataIntent() =
        Intent("com.spotify.music.metadatachanged")
            .putExtra("id", "spotify:track:fixture")
            .putExtra("artist", "Fixture Artist")
            .putExtra("album", "Fixture Album")
            .putExtra("track", "Fixture Track")
            .putExtra("length", 180)
            .putExtra("timeSent", 100L)
}
