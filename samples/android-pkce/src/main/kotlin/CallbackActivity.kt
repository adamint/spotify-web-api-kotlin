// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.samples.pkce

import android.content.Intent
import android.util.Log
import android.widget.Toast
import com.adamratzman.spotify.SpotifyClientApi
import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.auth.pkce.AbstractSpotifyPkceLoginActivity

class CallbackActivity : AbstractSpotifyPkceLoginActivity() {
    override val clientId = BuildConfig.SPOTIFY_CLIENT_ID
    override val redirectUri = BuildConfig.SPOTIFY_REDIRECT_URI_PKCE
    override val scopes = sampleScopes

    override fun onSuccess(api: SpotifyClientApi) {
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                action = SIGN_IN_COMPLETED
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
        )
        showResult("Spotify sign-in completed")
    }

    override fun onFailure(exception: Exception) = showResult("Spotify sign-in did not complete")

    private fun showResult(message: String) {
        Log.i("SpotifyPkceSample", message)
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}

internal const val SIGN_IN_COMPLETED = "com.adamratzman.spotify.samples.pkce.SIGN_IN_COMPLETED"

internal val sampleScopes =
    listOf(
        SpotifyScope.UserReadPrivate,
        SpotifyScope.UserLibraryRead,
        SpotifyScope.UserTopRead,
        SpotifyScope.PlaylistReadPrivate,
        SpotifyScope.PlaylistReadCollaborative,
        SpotifyScope.UserReadCurrentlyPlaying,
        SpotifyScope.UserModifyPlaybackState,
    )
