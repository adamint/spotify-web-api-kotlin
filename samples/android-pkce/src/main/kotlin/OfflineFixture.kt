// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.samples.pkce

import android.content.Context
import android.content.ContextWrapper
import com.adamratzman.spotify.auth.SpotifyDefaultCredentialStore
import com.adamratzman.spotify.models.Token
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private val fixtureBase = "http://127.0.0.1:${if (BuildConfig.OFFLINE_SMOKE) 8766 else 8765}"

internal class OfflinePreferences(
    context: Context,
) : ContextWrapper(context) {
    override fun getApplicationContext(): Context = this

    override fun getSharedPreferences(
        name: String,
        mode: Int,
    ) = super.getSharedPreferences("offline-$name", mode)
}

internal suspend fun SpotifyDefaultCredentialStore.offlineClient() =
    run {
        if (spotifyToken == null) {
            spotifyToken = Token.from("offline-sample-token", "offline-sample-grant", sampleScopes, expiresIn = 3600)
        }
        checkNotNull(
            getSpotifyClientPkceApi {
                proxyBaseUrl = "$fixtureBase/v1"
                automaticRefresh = false
                refreshTokenProducer = { refreshOfflineToken() }
            },
        )
    }

private suspend fun refreshOfflineToken(): Token =
    withContext(Dispatchers.IO) {
        val connection = URL("$fixtureBase/api/token").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            connection.instanceFollowRedirects = false
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            connection.outputStream.use { it.write("grant_type=refresh_token&refresh_token=offline-sample-grant".toByteArray()) }
            check(connection.responseCode == 200) { "Offline token refresh failed" }
            val json = connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
            Token.from(json.getString("access_token"), json.getString("refresh_token"), sampleScopes, json.getInt("expires_in"))
        } finally {
            connection.disconnect()
        }
    }
