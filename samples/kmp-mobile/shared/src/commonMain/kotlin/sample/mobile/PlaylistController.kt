package sample.mobile

import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

class PlaylistController(private val http: HttpClient) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val json = Json { ignoreUnknownKeys = true }

    fun createPlaylist(
        accessToken: String,
        playlistName: String,
        onComplete: (String?, String?) -> Unit
    ) {
        scope.launch {
            try {
                val url = createPrivatePlaylistFromTopTracks(http, json, accessToken, playlistName)
                onComplete(url, null)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                onComplete(null, exception.message ?: "Playlist creation failed")
            }
        }
    }
}

suspend fun createPrivatePlaylistFromTopTracks(
    http: HttpClient,
    json: Json,
    accessToken: String,
    playlistName: String,
    limit: Int = 10
): String {
    require(accessToken.isNotBlank()) { "Access token must not be blank" }
    require(playlistName.isNotBlank()) { "Playlist name must not be blank" }
    require(limit in 1..50) { "Track limit must be between 1 and 50" }

    val tracksResponse = http.get("https://api.spotify.com/v1/me/top/tracks?limit=$limit") {
        bearerAuth(accessToken)
    }.bodyAsText()
    val trackUris = json.parseToJsonElement(tracksResponse).jsonObject["items"]?.jsonArray
        ?.mapNotNull { it.jsonObject["uri"]?.jsonPrimitive?.content }
        .orEmpty()
    require(trackUris.isNotEmpty()) { "Spotify returned no top tracks" }

    val playlistResponse = http.post("https://api.spotify.com/v1/me/playlists") {
        bearerAuth(accessToken)
        contentType(ContentType.Application.Json)
        setBody(buildJsonObject {
            put("name", playlistName)
            put("description", "Created from my top tracks")
            put("public", false)
        }.toString())
    }.bodyAsText()
    val playlistId = json.parseToJsonElement(playlistResponse).jsonObject["id"]?.jsonPrimitive?.content
        ?: error("Create playlist response did not contain an id")

    http.post("https://api.spotify.com/v1/playlists/$playlistId/items") {
        bearerAuth(accessToken)
        contentType(ContentType.Application.Json)
        setBody(buildJsonObject {
            put("uris", kotlinx.serialization.json.JsonArray(trackUris.map { kotlinx.serialization.json.JsonPrimitive(it) }))
        }.toString())
    }
    return "https://open.spotify.com/playlist/$playlistId"
}
