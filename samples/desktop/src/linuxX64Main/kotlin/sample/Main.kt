@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package sample

import io.ktor.client.HttpClient
import io.ktor.client.engine.curl.Curl
import kotlinx.coroutines.runBlocking
import platform.posix.getenv
import kotlinx.cinterop.toKString

fun main() = runBlocking {
    val clientId = getenv("SPOTIFY_CLIENT_ID")?.toKString()
        ?: error("Set SPOTIFY_CLIENT_ID for your registered PKCE application")
    val accessToken = getenv("SPOTIFY_ACCESS_TOKEN")?.toKString()
        ?: error("Set SPOTIFY_ACCESS_TOKEN to a user token with user-top-read and playlist-modify-private")
    require(clientId.isNotBlank()) { "SPOTIFY_CLIENT_ID must not be blank" }
    val name = getenv("SPOTIFY_PLAYLIST_NAME")?.toKString() ?: "My top tracks"
    val client = HttpClient(Curl) { expectSuccess = true }
    try {
        val playlistId = SpotifyPlaylist(client, accessToken).createPrivatePlaylistFromTopTracks(name)
        println("Created private playlist: https://open.spotify.com/playlist/$playlistId")
    } finally {
        client.close()
    }
}
