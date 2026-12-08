package sample

import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

class SpotifyPlaylist(private val http: HttpClient, private val accessToken: String) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun createPrivatePlaylistFromTopTracks(name: String, limit: Int = 10): String {
        require(name.isNotBlank()) { "Playlist name must not be blank" }
        require(limit in 1..50) { "Track limit must be between 1 and 50" }

        val topTracks = http.get("https://api.spotify.com/v1/me/top/tracks?limit=$limit") {
            bearerAuth(accessToken)
        }.bodyAsText()
        val uris = json.parseToJsonElement(topTracks)
            .jsonObject["items"]?.jsonArray
            ?.mapNotNull { it.jsonObject["uri"]?.jsonPrimitive?.content }
            .orEmpty()
        require(uris.isNotEmpty()) { "Spotify returned no top tracks" }

        val playlist = http.post("https://api.spotify.com/v1/me/playlists") {
            bearerAuth(accessToken)
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                put("name", name)
                put("description", "Created from my top tracks with spotify-web-api-kotlin")
                put("public", false)
            }.toString())
        }.bodyAsText()
        val playlistId = json.parseToJsonElement(playlist).jsonObject["id"]?.jsonPrimitive?.content
            ?: error("Create playlist response did not contain an id")

        http.post("https://api.spotify.com/v1/playlists/$playlistId/items") {
            bearerAuth(accessToken)
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                put("uris", kotlinx.serialization.json.JsonArray(uris.map { kotlinx.serialization.json.JsonPrimitive(it) }))
            }.toString())
        }
        return playlistId
    }
}
