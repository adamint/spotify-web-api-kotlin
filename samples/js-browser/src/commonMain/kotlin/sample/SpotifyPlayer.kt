package sample

import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class CurrentlyPlaying(val title: String, val artists: String)

class SpotifyPlayer(private val http: HttpClient, private val accessToken: String) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun currentlyPlaying(): CurrentlyPlaying? {
        val response = http.get("https://api.spotify.com/v1/me/player/currently-playing") {
            bearerAuth(accessToken)
        }
        if (response.status == HttpStatusCode.NoContent) return null

        val root = json.parseToJsonElement(response.bodyAsText()).jsonObject
        val item = root["item"]?.jsonObject ?: return null
        val title = item["name"]?.jsonPrimitive?.content ?: return null
        val artists = item["artists"]?.jsonArray
            ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.content }
            .orEmpty()
        return CurrentlyPlaying(title, artists.joinToString(", "))
    }
}
