/* Spotify Web API, Kotlin Wrapper; MIT License, 2017-2022; Original author: Adam Ratzman */
@file:Suppress("DEPRECATION_ERROR") // The legacy entry points still reference the legacy activity and redirect property.

package com.adamratzman.spotify.auth.implicit

import android.app.Activity
import android.content.Intent
import com.adamratzman.spotify.SpotifyException
import com.adamratzman.spotify.auth.SpotifyDefaultCredentialStore.Companion.activityBackOnImplicitAuth

// Starting implicit login activity

/**
 * Start Spotify implicit login activity within an existing activity.
 */
@Deprecated(
    "Spotify removed Implicit Grant. Use startSpotifyClientPkceLoginActivity with an AbstractSpotifyPkceLoginActivity subclass.",
    level = DeprecationLevel.ERROR
)
public inline fun <reified T : SpotifyImplicitLoginActivity> Activity.startSpotifyImplicitLoginActivity() {
    startSpotifyImplicitLoginActivity(T::class.java)
}

/**
 * Start Spotify implicit login activity within an existing activity.
 *
 * @param spotifyLoginImplementationClass Your implementation of [SpotifyImplicitLoginActivity], defining what to do on Spotify login
 */
@Deprecated(
    "Spotify removed Implicit Grant. Use startSpotifyClientPkceLoginActivity with an AbstractSpotifyPkceLoginActivity subclass.",
    ReplaceWith(
        "startSpotifyClientPkceLoginActivity(spotifyLoginImplementationClass)",
        "com.adamratzman.spotify.auth.pkce.startSpotifyClientPkceLoginActivity"
    ),
    level = DeprecationLevel.ERROR
)
public fun <T : SpotifyImplicitLoginActivity> Activity.startSpotifyImplicitLoginActivity(spotifyLoginImplementationClass: Class<T>) {
    startActivity(Intent(this, spotifyLoginImplementationClass))
}

/**
 * Legacy implicit authentication guard that handles re-authentication and redirects back to the activity.
 *
 * Note: this should only be used for small applications.
 *
 * @param spotifyImplicitLoginImplementationClass Your implementation of [SpotifyImplicitLoginActivity], defining what to do on Spotify login
 * @param classBackTo The activity to return to if re-authentication is necessary
 * @block The code block to execute
 */
@Deprecated(
    "Spotify removed Implicit Grant. Read credentials with getSpotifyClientPkceApi and reauthorize with startSpotifyClientPkceLoginActivity.",
    level = DeprecationLevel.ERROR
)
public fun <T> Activity.guardValidImplicitSpotifyApi(
    spotifyImplicitLoginImplementationClass: Class<out SpotifyImplicitLoginActivity>,
    classBackTo: Class<out Activity>? = null,
    block: () -> T
): T? {
    return try {
        block()
    } catch (e: SpotifyException.ReAuthenticationNeededException) {
        activityBackOnImplicitAuth = classBackTo
        startSpotifyImplicitLoginActivity(spotifyImplicitLoginImplementationClass)
        null
    }
}
