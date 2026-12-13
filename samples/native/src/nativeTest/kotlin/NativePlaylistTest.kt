// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.models.toTrackUri
import com.adamratzman.spotify.spotifyClientApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals

class NativePlaylistTest {
    @Test
    fun sendsPlaylistEditAndRemovalOverNativeHttp() =
        runBlocking {
            withTimeout(20_000) {
                val api =
                    spotifyClientApi {
                        authorization {
                            token =
                                Token.from(
                                    "offline-native-token",
                                    null,
                                    listOf(SpotifyScope.PlaylistModifyPrivate),
                                    expiresIn = 3600,
                                )
                        }
                        options {
                            proxyBaseUrl = "http://127.0.0.1:8766/v1"
                            automaticRefresh = false
                            useCache = false
                        }
                    }.build()
                api.playlists.changeClientPlaylistDetails(
                    "sample-playlist",
                    name = "Edited playlist",
                    description = "Edited on Native",
                )
                val result =
                    api.playlists.removePlayablesFromClientPlaylist(
                        "sample-playlist",
                        "spotify:track:sample-track".toTrackUri(),
                        snapshotId = "old-snapshot",
                    )
                assertEquals("new-snapshot", result.snapshotId)
            }
        }
}
