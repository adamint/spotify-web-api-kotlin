/* Spotify Web API, Kotlin Wrapper; MIT License, 2017-2023; Original author: Adam Ratzman */
@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

import com.adamratzman.spotify.getSpotifyPkceCodeChallenge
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
    check(
        getSpotifyPkceCodeChallenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk") ==
            "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
    ) { "PKCE challenge did not match the RFC 7636 test vector" }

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
