// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.auth

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.adamratzman.spotify.GenericSpotifyApi
import com.adamratzman.spotify.SpotifyApi
import com.adamratzman.spotify.SpotifyApiOptions
import com.adamratzman.spotify.SpotifyClientApi
import com.adamratzman.spotify.SpotifyException.ReAuthenticationNeededException
import com.adamratzman.spotify.SpotifyImplicitGrantApi
import com.adamratzman.spotify.SpotifyUserAuthorization
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.refreshSpotifyClientToken
import com.adamratzman.spotify.spotifyClientPkceApi
import com.adamratzman.spotify.spotifyImplicitGrantApi
import com.adamratzman.spotify.utils.logToConsole

/**
 * Provided credential store for holding current Spotify token credentials, allowing you to easily store and retrieve
 * Spotify tokens. Recommended in most use-cases.
 *
 * @param clientId The client id associated with your application
 * @param applicationContext The application context - you can obtain this by storing your application context statically (such as with a companion object)
 *
 */
@RequiresApi(Build.VERSION_CODES.M)
public class SpotifyDefaultCredentialStore(
    private val clientId: String,
    private val redirectUri: String,
    applicationContext: Context,
) {
    public companion object {
        private val pkceVerifierLock = Any()
        private const val pkceStateKey = "spotifyCurrentPkceState"
        private const val credentialTypeKey = "spotifyCredentialType"

        /**
         * The key used with spotify scope string in [EncryptedSharedPreferences]
         */
        public const val SpotifyScopeStringKey: String = "spotifyTokenScopes"

        /**
         * The key used with spotify token expiry in [EncryptedSharedPreferences]
         */
        public const val SpotifyTokenExpiryKey: String = "spotifyTokenExpiry"

        /**
         * The key used with spotify access token in [EncryptedSharedPreferences]
         */
        public const val SpotifyAccessTokenKey: String = "spotifyAccessToken"

        /**
         * The key used with spotify refresh token in [EncryptedSharedPreferences]
         */
        public const val SpotifyRefreshTokenKey: String = "spotifyRefreshToken"

        /**
         * The PKCE code verifier key currently being used in [EncryptedSharedPreferences]
         */
        public const val SpotifyCurrentPkceCodeVerifierKey: String =
            "spotifyCurrentPkceCodeVerifier"

        /**
         * The activity to return to if re-authentication is necessary on implicit authentication. Null except during authentication when using [guardValidImplicitSpotifyApi]
         */
        @Deprecated(
            "Spotify removed Implicit Grant. Handle navigation in AbstractSpotifyPkceLoginActivity.onSuccess.",
            level = DeprecationLevel.ERROR,
        )
        public var activityBackOnImplicitAuth: Class<out Activity>? = null
    }

    public var credentialTypeStored: CredentialType?
        get() =
            encryptedPreferences.getString(credentialTypeKey, null)?.let(CredentialType::valueOf)
                ?: when {
                    spotifyRefreshToken != null -> CredentialType.Pkce
                    spotifyToken != null -> CredentialType.ImplicitGrant
                    else -> null
                }
        set(value) {
            encryptedPreferences.edit().putString(credentialTypeKey, value?.name).apply()
        }

    // Keep the existing key and preference format so stored tokens remain readable.
    @Suppress("DEPRECATION")
    private val masterKeyForEncryption =
        MasterKey.Builder(applicationContext).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()

    /**
     * The [EncryptedSharedPreferences] that this API saves to/retrieves from.
     */
    public val encryptedPreferences: SharedPreferences =
        @Suppress("DEPRECATION")
        EncryptedSharedPreferences.create(
            applicationContext,
            "spotify-api-encrypted-preferences",
            masterKeyForEncryption,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )

    /**
     * Get/set the access token expiry in epoch milliseconds, or null if unknown.
     */
    public var spotifyTokenExpiresAt: Long?
        get() {
            val expiry = encryptedPreferences.getLong(SpotifyTokenExpiryKey, -1)
            return if (expiry == -1L) null else expiry
        }
        set(value) {
            if (value == null) {
                encryptedPreferences.edit().remove(SpotifyTokenExpiryKey).apply()
            } else {
                encryptedPreferences.edit().putLong(SpotifyTokenExpiryKey, value).apply()
            }
        }

    /**
     * Get/set the Spotify access token (the access token string, not the wrapped [Token]).
     */
    public var spotifyAccessToken: String?
        get() = encryptedPreferences.getString(SpotifyAccessTokenKey, null)
        set(value) = encryptedPreferences.edit().putString(SpotifyAccessTokenKey, value).apply()

    /**
     * Get/set the Spotify refresh token.
     */
    public var spotifyRefreshToken: String?
        get() = encryptedPreferences.getString(SpotifyRefreshTokenKey, null)
        set(value) = encryptedPreferences.edit().putString(SpotifyRefreshTokenKey, value).apply()

    /**
     * Get/set the Spotify scope string.
     */
    public var spotifyScopeString: String?
        get() = encryptedPreferences.getString(SpotifyScopeStringKey, null)
        set(value) = encryptedPreferences.edit().putString(SpotifyScopeStringKey, value).apply()

    /**
     * Get/set the current Spotify PKCE code verifier.
     */
    public var currentSpotifyPkceCodeVerifier: String?
        get() = encryptedPreferences.getString(SpotifyCurrentPkceCodeVerifierKey, null)
        set(value) {
            synchronized(pkceVerifierLock) {
                encryptedPreferences
                    .edit()
                    .putString(SpotifyCurrentPkceCodeVerifierKey, value)
                    .remove(pkceStateKey)
                    .apply()
            }
        }

    internal fun saveSpotifyPkceAttempt(
        verifier: String,
        state: String,
    ) {
        synchronized(pkceVerifierLock) {
            encryptedPreferences
                .edit()
                .putString(SpotifyCurrentPkceCodeVerifierKey, verifier)
                .putString(pkceStateKey, state)
                .apply()
        }
    }

    internal fun consumeSpotifyPkceCodeVerifier(callbackState: String?): String? =
        synchronized(pkceVerifierLock) {
            val verifier = currentSpotifyPkceCodeVerifier ?: return@synchronized null
            val expectedState = encryptedPreferences.getString(pkceStateKey, null) ?: return@synchronized null
            if (callbackState != expectedState) return@synchronized null
            val cleared =
                encryptedPreferences
                    .edit()
                    .remove(SpotifyCurrentPkceCodeVerifierKey)
                    .remove(pkceStateKey)
                    .commit()
            check(cleared) {
                "Could not clear the Spotify PKCE verifier. Start Spotify login again."
            }
            verifier
        }

    /**
     * Get/set the Spotify [Token] obtained from [spotifyToken].
     * If the token has expired according to [spotifyTokenExpiresAt], this will return null.
     */
    public var spotifyToken: Token?
        get() {
            val tokenExpiresAt = spotifyTokenExpiresAt
            val accessToken = spotifyAccessToken ?: return null
            if (tokenExpiresAt != null && tokenExpiresAt <= System.currentTimeMillis()) return null
            return Token
                .restore(
                    accessToken,
                    expiresAtMillis = tokenExpiresAt,
                    refreshToken = spotifyRefreshToken,
                ).apply { scopeString = spotifyScopeString }
        }
        set(token) {
            if (token == null) {
                spotifyAccessToken = null
                spotifyTokenExpiresAt = null
                spotifyRefreshToken = null

                credentialTypeStored = null
                spotifyScopeString = null
            } else {
                spotifyAccessToken = token.accessToken
                spotifyTokenExpiresAt = token.expiresAtOrNull
                spotifyRefreshToken = token.refreshToken
                spotifyScopeString = token.scopeString

                credentialTypeStored =
                    if (token.refreshToken != null) CredentialType.Pkce else CredentialType.ImplicitGrant
            }
        }

    /**
     * Create a new [SpotifyImplicitGrantApi] instance using the [spotifyToken] stored using this credential store.
     *
     * @param block Applied configuration to the [SpotifyImplicitGrantApi]
     */
    @Deprecated(
        "For PKCE credentials, use getSpotifyClientPkceApi. To wrap only the stored access token, use spotifyToken with SpotifyClientApi.",
        level = DeprecationLevel.WARNING,
    )
    @Suppress("DEPRECATION")
    public fun getSpotifyImplicitGrantApi(block: ((SpotifyApiOptions).() -> Unit)? = null): SpotifyImplicitGrantApi? {
        val token = spotifyToken ?: return null
        return spotifyImplicitGrantApi(clientId, token, block ?: {})
    }

    /**
     * Create a new [SpotifyClientApi] instance using the [spotifyToken] stored using this credential store.
     *
     * @param block Applied configuration to the [SpotifyClientApi]
     */
    public suspend fun getSpotifyClientPkceApi(block: ((SpotifyApiOptions).() -> Unit)? = null): SpotifyClientApi? {
        val token =
            spotifyToken ?: run {
                val grant = spotifyRefreshToken ?: return null
                val newToken =
                    try {
                        refreshSpotifyClientToken(clientId, null, grant, true)
                    } catch (e: ReAuthenticationNeededException) {
                        discardRejectedRefreshGrant(grant, e)
                        throw e
                    }
                spotifyToken = newToken
                newToken
            }

        return spotifyClientPkceApi(
            clientId,
            redirectUri,
            SpotifyUserAuthorization(token = token),
            block ?: {},
        ).build().apply {
            spotifyApiOptions.refreshTokenProducer?.let { previousProducer ->
                spotifyApiOptions.refreshTokenProducer = { api ->
                    val grant = api.token.refreshToken
                    try {
                        previousProducer(api)
                    } catch (e: ReAuthenticationNeededException) {
                        discardRejectedRefreshGrant(grant, e)
                        throw e
                    }
                }
            }
            val previousAfterTokenRefresh = spotifyApiOptions.afterTokenRefresh
            spotifyApiOptions.afterTokenRefresh = {
                spotifyToken = this.token
                logToConsole("Refreshed Spotify PKCE token in credential store.")
                previousAfterTokenRefresh?.invoke(this)
            }
        }
    }

    private fun discardRejectedRefreshGrant(
        grant: String?,
        error: ReAuthenticationNeededException,
    ) {
        if (grant != null && error.statusCode == 400 && error.oauthErrorCode == "invalid_grant" &&
            spotifyRefreshToken == grant
        ) {
            encryptedPreferences
                .edit()
                .remove(SpotifyRefreshTokenKey)
                .remove(credentialTypeKey)
                .apply()
        }
    }

    /**
     * Sets [spotifyToken] using [SpotifyApi.token]. This wraps around [spotifyToken]'s setter.
     *
     * @param api A valid [GenericSpotifyApi]
     */
    public fun setSpotifyApi(api: GenericSpotifyApi) {
        spotifyToken = api.token
    }

    /**
     * Returns whether the [Token] stored in this Credential Store is refreshable (whether there is a refresh token associated
     * with it).
     */
    public fun canApiBeRefreshed(): Boolean = spotifyRefreshToken != null

    /**
     * Clear the [SharedPreferences] instance corresponding to the Spotify credentials.
     */
    @SuppressLint("ApplySharedPref")
    public fun clear(): Boolean =
        try {
            encryptedPreferences.edit().clear().commit()
        } catch (e: Exception) {
            // This might crash, encrypted preferences is still alpha...
            false
        }
}

public enum class CredentialType {
    ImplicitGrant,
    Pkce,
}

@RequiresApi(Build.VERSION_CODES.M)
public fun Application.getDefaultCredentialStore(
    clientId: String,
    redirectUri: String,
): SpotifyDefaultCredentialStore = SpotifyDefaultCredentialStore(clientId, redirectUri, applicationContext)
