// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.auth.pkce

import android.app.Activity
import android.content.Intent
import android.os.Build
import androidx.annotation.RequiresApi

public fun Intent?.isSpotifyPkceAuthIntent(redirectUri: String): Boolean = this?.dataString.matchesSpotifyPkceCallback(redirectUri)

internal fun String?.matchesSpotifyPkceCallback(redirectUri: String): Boolean {
    if (this == null || !startsWith(redirectUri)) return false

    val response = substring(redirectUri.length).removePrefix("/")
    if (!response.startsWith("?")) return false

    return response
        .substring(1)
        .substringBefore('#')
        .splitToSequence('&')
        .any { it.startsWith("code=") || it.startsWith("error=") }
}

/**
 * Start Spotify PKCE login activity within an existing activity.
 *
 * @param spotifyLoginImplementationClass Your implementation of [AbstractSpotifyPkceLoginActivity], defining what to do on Spotify PKCE login
 */
@RequiresApi(Build.VERSION_CODES.M)
public fun Activity.startSpotifyClientPkceLoginActivity(spotifyLoginImplementationClass: Class<out AbstractSpotifyPkceLoginActivity>) {
    val intent = Intent(this, spotifyLoginImplementationClass)
    startActivity(intent)
}
