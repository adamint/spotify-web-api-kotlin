// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2023; Original author: Adam Ratzman
package com.adamratzman.spotify.samples.pkce

import android.app.Activity
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.Toast
import com.adamratzman.spotify.SpotifyClientApi
import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.auth.pkce.AbstractSpotifyPkceLoginActivity
import com.adamratzman.spotify.auth.pkce.startSpotifyClientPkceLoginActivity

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(
            Button(this).apply {
                isEnabled = BuildConfig.SPOTIFY_CLIENT_ID.isNotEmpty()
                text = if (isEnabled) "Sign in with Spotify" else "Set spotifySampleClientId to sign in"
                setOnClickListener {
                    startSpotifyClientPkceLoginActivity(CallbackActivity::class.java)
                }
            },
        )
    }
}

class CallbackActivity : AbstractSpotifyPkceLoginActivity() {
    override val clientId = BuildConfig.SPOTIFY_CLIENT_ID
    override val redirectUri = BuildConfig.SPOTIFY_REDIRECT_URI_PKCE
    override val scopes = emptyList<SpotifyScope>()

    override fun onSuccess(api: SpotifyClientApi) = showResult("Spotify sign-in completed")

    override fun onFailure(exception: Exception) = showResult("Spotify sign-in did not complete")

    private fun showResult(message: String) {
        Log.i("SpotifyPkceSample", message)
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
