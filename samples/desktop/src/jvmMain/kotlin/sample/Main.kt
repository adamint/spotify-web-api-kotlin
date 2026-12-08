package sample

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import kotlinx.coroutines.runBlocking

fun main() = runBlocking {
    val clientId = System.getenv("SPOTIFY_CLIENT_ID")
        ?: error("Set SPOTIFY_CLIENT_ID for your registered PKCE application")
    val accessToken = System.getenv("SPOTIFY_ACCESS_TOKEN")
        ?: error("Set SPOTIFY_ACCESS_TOKEN to a user token with user-top-read and playlist-modify-private")
    require(clientId.isNotBlank()) { "SPOTIFY_CLIENT_ID must not be blank" }
    val name = System.getenv("SPOTIFY_PLAYLIST_NAME") ?: "My top tracks"
    val client = HttpClient(CIO) { expectSuccess = true }
    try {
        val playlistId = SpotifyPlaylist(client, accessToken).createPrivatePlaylistFromTopTracks(name)
        println("Created private playlist: https://open.spotify.com/playlist/$playlistId")
    } finally {
        client.close()
    }
}
