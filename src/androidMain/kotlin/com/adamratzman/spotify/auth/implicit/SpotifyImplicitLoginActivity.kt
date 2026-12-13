// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
@file:Suppress("DEPRECATION_ERROR") // Preserve the legacy interface and its default implementations.

package com.adamratzman.spotify.auth.implicit

import android.app.Activity
import android.content.Intent
import com.adamratzman.spotify.SpotifyApiOptions
import com.adamratzman.spotify.SpotifyImplicitGrantApi
import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.auth.SpotifyDefaultCredentialStore
import com.adamratzman.spotify.auth.SpotifyDefaultCredentialStore.Companion.activityBackOnImplicitAuth
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.utils.logToConsole
import com.spotify.sdk.android.auth.AuthorizationClient
import com.spotify.sdk.android.auth.AuthorizationRequest
import com.spotify.sdk.android.auth.AuthorizationResponse
import com.spotify.sdk.android.auth.LoginActivity

/**
 * Wrapper around spotify-auth's [LoginActivity] that allows configuration of the authentication process, along with
 * callbacks on successful and failed authentication. Pair this with [SpotifyDefaultCredentialStore] to easily store credentials.
 * To use, you must extend from either [AbstractSpotifyAppImplicitLoginActivity] or [AbstractSpotifyAppCompatImplicitLoginActivity]
 *
 * @property state The state to use to verify the login request.
 * @property clientId Your application's Spotify client id.
 * @property redirectUri Your application's Spotify redirect id - NOTE that this should be an android scheme (such as spotifyapp://authback)
 * and that this must be registered in your manifest.
 * @property useDefaultRedirectHandler Whether to use [SpotifyDefaultCredentialStore.activityBackOnImplicitAuth].
 */
@Deprecated("Spotify removed Implicit Grant. Extend AbstractSpotifyPkceLoginActivity instead.", level = DeprecationLevel.ERROR)
public interface SpotifyImplicitLoginActivity {
    public val activity: Activity

    public val state: Int
    public val clientId: String
    public val redirectUri: String
    public val useDefaultRedirectHandler: Boolean

    /**
     * Return the scopes that you are going to request from the user here.
     */
    public fun getRequestingScopes(): List<SpotifyScope>

    /**
     * Override this to define what to do after authentication has been successfully completed. A valid, usable
     * [spotifyApi] is provided to you. You may likely want to use [SpotifyDefaultCredentialStore] to store/retrieve this token.
     *
     * @param spotifyApi Valid, usable [SpotifyImplicitGrantApi] that you can use to make requests.
     */
    @Suppress("DEPRECATION")
    public fun onSuccess(spotifyApi: SpotifyImplicitGrantApi)

    /**
     * Override this to define what to do after authentication has failed. You may want to use [SpotifyDefaultCredentialStore] to remove any stored token.
     */
    public fun onFailure(errorMessage: String)

    /**
     * Override this to define what to do after [onSuccess] has run.
     * The default behavior is to finish the activity, and redirect the user back to the activity set on [SpotifyDefaultCredentialStore.activityBackOnImplicitAuth]
     * only if [guardValidImplicitSpotifyApi] has been used or if [SpotifyDefaultCredentialStore.activityBackOnImplicitAuth] has been set.
     */
    @Deprecated(
        "Spotify removed Implicit Grant. Handle navigation in AbstractSpotifyPkceLoginActivity.onSuccess.",
        level = DeprecationLevel.ERROR,
    )
    public fun redirectAfterOnSuccessAuthentication() {
        if (useDefaultRedirectHandler && activityBackOnImplicitAuth != null) {
            activity.startActivity(Intent(activity, activityBackOnImplicitAuth))
            activityBackOnImplicitAuth = null
        }
        activity.finish()
    }

    /**
     * Trigger the actual spotify-auth login activity to authenticate the user.
     */
    @Deprecated("Spotify removed Implicit Grant. Use startSpotifyClientPkceLoginActivity instead.", level = DeprecationLevel.ERROR)
    public fun triggerLoginActivity() {
        val authorizationRequest =
            AuthorizationRequest
                .Builder(clientId, AuthorizationResponse.Type.TOKEN, redirectUri)
                .setScopes(getRequestingScopes().map { it.uri }.toTypedArray())
                .setState(state.toString())
                .build()
        logToConsole("Triggering spotify-auth login for url ${authorizationRequest.toUri().path}")
        AuthorizationClient.openLoginActivity(activity, state, authorizationRequest)
    }

    /**
     * Processes the result of [LoginActivity], invokes callbacks, then finishes.
     */
    @Deprecated(
        "Spotify removed Implicit Grant. Handle the callback with AbstractSpotifyPkceLoginActivity.",
        level = DeprecationLevel.ERROR,
    )
    public fun processActivityResult(
        requestCode: Int,
        resultCode: Int,
        intent: Intent?,
    ) {
        if (requestCode == state) {
            val response = AuthorizationClient.getResponse(resultCode, intent)
            logToConsole("Got implicit auth response of ${response.type}")
            when (response.type) {
                AuthorizationResponse.Type.TOKEN -> {
                    val accessToken = response.accessToken
                    if (accessToken.isNullOrBlank()) {
                        onFailure(response.error ?: "Authentication returned no access token")
                    } else {
                        val token = Token(accessToken, response.type.name, response.expiresIn)

                        @Suppress("DEPRECATION")
                        val api = SpotifyImplicitGrantApi(clientId, token, SpotifyApiOptions())
                        logToConsole("Built implicit grant api. Executing success handler..")
                        onSuccess(api)
                        redirectAfterOnSuccessAuthentication()
                    }
                }

                else -> {
                    logToConsole("Got ${response.type} in authorization... executing error handler")
                    dispatchImplicitLoginFailure(response.type, response.error, ::onFailure)
                }
            }
            activity.finish()
        }
    }
}

internal fun dispatchImplicitLoginFailure(
    responseType: AuthorizationResponse.Type,
    error: String?,
    onFailure: (String) -> Unit,
) {
    val message =
        when (responseType) {
            AuthorizationResponse.Type.ERROR -> error ?: "Generic authentication error"
            AuthorizationResponse.Type.EMPTY -> error ?: "Authentication empty"
            AuthorizationResponse.Type.CANCELLED -> error ?: "Authentication cancelled"
            AuthorizationResponse.Type.CODE -> "Authorization code responses are not supported in the implicit flow"
            AuthorizationResponse.Type.UNKNOWN -> "Unknown response from implicit authentication"
            AuthorizationResponse.Type.TOKEN -> return
        }
    onFailure(message)
}
