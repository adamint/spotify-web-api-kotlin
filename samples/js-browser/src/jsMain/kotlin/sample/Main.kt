package sample

import io.ktor.client.HttpClient
import io.ktor.client.engine.js.Js
import io.ktor.client.request.forms.submitForm
import io.ktor.http.parameters
import io.ktor.client.statement.bodyAsText
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.js.Promise

private const val REDIRECT_URI = "http://127.0.0.1:8080/"
private const val STATE_KEY = "spotify-sample-state"
private const val VERIFIER_KEY = "spotify-sample-verifier"
private const val TOKEN_KEY = "spotify-sample-access-token"
private val scope = MainScope()
private val http = HttpClient(Js)

fun main() {
    document.body!!.innerHTML = """
        <main>
          <h1>Currently playing</h1>
          <p id="status">Sign in to see your current Spotify playback.</p>
          <button id="sign-in">Sign in with Spotify</button>
          <button id="sign-out">Sign out</button>
        </main>
    """.trimIndent()
    document.getElementById("sign-in")!!.addEventListener("click", { beginPkceLogin() })
    document.getElementById("sign-out")!!.addEventListener("click", {
        window.sessionStorage.removeItem(TOKEN_KEY)
        status("Signed out.")
    })

    val code = searchParams().get("code") as? String
    if (code != null) {
        finishPkceLogin(code)
    } else {
        val token = window.sessionStorage.getItem(TOKEN_KEY) as? String
        if (token != null) showCurrentlyPlaying(token)
    }
}

private fun beginPkceLogin() {
    val clientId = js("window.SPOTIFY_CLIENT_ID") as? String
    if (clientId.isNullOrBlank()) {
        status("Set SPOTIFY_CLIENT_ID in config.js before signing in.")
        return
    }
    val crypto = window.asDynamic().crypto
    val randomBytes = crypto.getRandomValues(window.asDynamic().Uint8Array(48))
    val verifier = (0 until 48).joinToString("") { index ->
        (randomBytes[index] as Int).toString(16).padStart(2, '0')
    }
    val state: String = crypto.randomUUID()
    window.sessionStorage.setItem(STATE_KEY, state)
    window.sessionStorage.setItem(VERIFIER_KEY, verifier)

    val encodedVerifier = window.asDynamic().TextEncoder().encode(verifier)
    val digest = crypto.subtle.digest("SHA-256", encodedVerifier) as Promise<dynamic>
    digest.then<Unit> { hash: dynamic ->
        val hashBytes = window.asDynamic().Uint8Array(hash)
        val binary = (0 until (hashBytes.length as Int)).joinToString("") { index ->
            (hashBytes[index] as Int).toChar().toString()
        }
        val challenge = (window.asDynamic().btoa(binary) as String)
            .replace("+", "-")
            .replace("/", "_")
            .trimEnd('=')
        val url = "https://accounts.spotify.com/authorize" +
            "?response_type=code" +
            "&client_id=${encode(clientId)}" +
            "&redirect_uri=${encode(REDIRECT_URI)}" +
            "&scope=${encode("user-read-currently-playing")}" +
            "&code_challenge_method=S256" +
            "&code_challenge=${encode(challenge)}" +
            "&state=${encode(state)}"
        window.location.href = url
        Unit
    }
}

private fun finishPkceLogin(code: String) {
    val expectedState = window.sessionStorage.getItem(STATE_KEY) as? String
    val actualState = searchParams().get("state") as? String
    val verifier = window.sessionStorage.getItem(VERIFIER_KEY) as? String
    val clientId = js("window.SPOTIFY_CLIENT_ID") as? String
    if (expectedState.isNullOrBlank() || expectedState != actualState || verifier.isNullOrBlank() || clientId.isNullOrBlank()) {
        status("Sign-in state was missing or did not match. Please try again.")
        return
    }
    scope.launch {
        val response = http.submitForm(
            url = "https://accounts.spotify.com/api/token",
            formParameters = parameters {
                append("grant_type", "authorization_code")
                append("code", code)
                append("redirect_uri", REDIRECT_URI)
                append("client_id", clientId)
                append("code_verifier", verifier)
            }
        )
        val accessToken = Json.parseToJsonElement(response.bodyAsText()).jsonObject["access_token"]?.jsonPrimitive?.content
            ?: error("Spotify token response did not contain an access token")
        window.sessionStorage.setItem(TOKEN_KEY, accessToken)
        window.sessionStorage.removeItem(STATE_KEY)
        window.sessionStorage.removeItem(VERIFIER_KEY)
        window.history.replaceState(null, "", REDIRECT_URI)
        showCurrentlyPlaying(accessToken)
    }
}

private fun showCurrentlyPlaying(token: String) {
    scope.launch {
        val playing = SpotifyPlayer(http, token).currentlyPlaying()
        status(playing?.let { "${it.title} - ${it.artists}" } ?: "Nothing is playing right now.")
    }
}

private fun status(message: String) {
    document.getElementById("status")?.textContent = message
}

private fun encode(value: String): String = window.asDynamic().encodeURIComponent(value) as String

private fun searchParams(): dynamic = js("new URLSearchParams(window.location.search)")
