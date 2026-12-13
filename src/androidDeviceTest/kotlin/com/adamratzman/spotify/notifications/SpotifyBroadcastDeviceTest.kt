package com.adamratzman.spotify.notifications

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class SpotifyBroadcastDeviceTest {
    @Test
    fun dispatchesSpotifyMetadataPlaybackAndQueueBroadcasts() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val received = LinkedBlockingQueue<SpotifyBroadcastEventData>()
        val receiver = object : AbstractSpotifyBroadcastReceiver() {
            override fun onMetadataChanged(data: SpotifyMetadataChangedData) { received.add(data) }
            override fun onPlaybackStateChanged(data: SpotifyPlaybackStateChangedData) { received.add(data) }
            override fun onQueueChanged(data: SpotifyQueueChangedData) { received.add(data) }
        }
        context.registerSpotifyBroadcastReceiver(receiver, *SpotifyBroadcastType.entries.toTypedArray())
        try {
            fun send(intent: Intent) {
                context.sendBroadcast(intent.setPackage(context.packageName))
            }
            send(Intent("com.spotify.music.metadatachanged"))
            send(Intent("com.spotify.music.metadatachanged")
                .putExtra("id", "spotify:track:fixture")
                .putExtra("artist", "Fixture Artist")
                .putExtra("album", "Fixture Album")
                .putExtra("track", "Fixture Track")
                .putExtra("length", 180)
                .putExtra("timeSent", 100L))
            val metadata = received.poll(5, TimeUnit.SECONDS) as SpotifyMetadataChangedData
            assertEquals("spotify:track:fixture", metadata.playableUri.uri)
            assertEquals("Fixture Artist", metadata.artistName)
            assertEquals("Fixture Album", metadata.albumName)
            assertEquals("Fixture Track", metadata.trackName)
            assertEquals(180, metadata.trackLengthInSec)
            assertEquals(100L, metadata.timeSentInMs)
            send(Intent("com.spotify.music.playbackstatechanged")
                .putExtra("playing", true).putExtra("playbackPosition", 1234).putExtra("timeSent", 200L))
            assertEquals(SpotifyPlaybackStateChangedData(true, 1234, 200L), received.poll(5, TimeUnit.SECONDS))
            send(Intent("com.spotify.music.queuechanged").putExtra("timeSent", 300L))
            val queue = received.poll(5, TimeUnit.SECONDS) as SpotifyQueueChangedData
            assertEquals(300L, queue.timeSentInMs)
        } finally {
            context.unregisterReceiver(receiver)
        }
    }
}
