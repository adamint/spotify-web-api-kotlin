/* Spotify Web API, Kotlin Wrapper; MIT License, 2017-2023; Original author: Adam Ratzman */
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.spotifyClientApi
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

@JsFun("() => location.origin")
private external fun origin(): String

@JsFun("(text) => { document.getElementById('result').textContent = text; }")
private external fun setResult(text: String)

fun main() {
    MainScope().launch {
        withTimeout(15_000) {
            val api = spotifyClientApi {
                authorization { token = Token("offline-sample-token", "Bearer", 3600) }
                options {
                    proxyBaseUrl = "${origin()}/v1"
                    automaticRefresh = false
                }
            }.build()
            val artist = checkNotNull(api.artists.getArtist("sample-artist"))
            check(artist.id == "sample-artist" && artist.name == "Offline Sample Artist")
            setResult("PASS: Wasm SDK HTTP; ${artist.name}")
        }
    }
}
