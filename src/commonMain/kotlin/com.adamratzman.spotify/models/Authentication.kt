// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.models

import com.adamratzman.spotify.SpotifyApi
import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.utils.getCurrentTimeMs
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlin.jvm.JvmOverloads

private const val UNKNOWN_RECEIPT_TIME = Long.MIN_VALUE

/**
 * Represents a Spotify Token, retrieved through instantiating a [SpotifyApi]
 *
 * @param accessToken An access token that can be provided in subsequent calls,
 * for example to Spotify Web API services.
 * @param tokenType How the access token may be used: always Bearer”.
 * @param expiresIn The time period (in seconds) for which the access token is valid.
 * @param refreshToken A token that can be sent to the Spotify Accounts service in place of an authorization code,
 * null if the token was created using a method that does not support token refresh
 *
 * @property scopes A list of scopes granted access for this [accessToken]. An
 * empty list means that the token can only be used to access public information.
 * @property expiresAt The expiry in epoch milliseconds, or [Long.MAX_VALUE] if unknown.
 * @property expiresAtOrNull The expiry in epoch milliseconds, or null if unknown.
 */
@Serializable
public data class Token
    @JvmOverloads
    constructor(
        @SerialName("access_token") var accessToken: String,
        @SerialName("token_type") val tokenType: String,
        @SerialName("expires_in") var expiresIn: Int,
        @SerialName("refresh_token") var refreshToken: String? = null,
        @SerialName("scope") internal var scopeString: String? = null,
        @EncodeDefault @SerialName("received_at_ms") private val receivedAtMillis: Long = getCurrentTimeMs(),
    ) {
        public val expiresAtOrNull: Long?
            get() = receivedAtMillis.takeUnless { it == UNKNOWN_RECEIPT_TIME }?.plus(expiresIn.toLong() * 1000)

        public val expiresAt: Long get() = expiresAtOrNull ?: Long.MAX_VALUE

        val scopes: List<SpotifyScope>? get() =
            scopeString?.let { str ->
                str.split(" ").mapNotNull { scope -> SpotifyScope.entries.find { it.uri.equals(scope, true) } }
            }

        public fun shouldRefresh(): Boolean = expiresAtOrNull?.let { getCurrentTimeMs() >= it } ?: false

        // Tokens end up in logs and exception messages, so never print the secrets.
        override fun toString(): String =
            "Token(accessToken=<redacted>, tokenType=$tokenType, expiresIn=$expiresIn, " +
                "refreshToken=${if (refreshToken == null) "null" else "<redacted>"}, scopeString=$scopeString, " +
                "receivedAtMillis=$receivedAtMillis)"

        public companion object {
            public fun from(
                accessToken: String?,
                refreshToken: String?,
                scopes: List<SpotifyScope>,
                expiresIn: Int = 1,
            ): Token = Token(accessToken ?: "", "Bearer", expiresIn, refreshToken, scopes.joinToString(" ") { it.uri })

            /**
             * Restore a bearer token with a known absolute expiry, or pass null if the expiry is unknown.
             * The SDK does not automatically refresh tokens of unknown age until Spotify rejects them.
             */
            public fun restore(
                accessToken: String,
                expiresAtMillis: Long?,
                refreshToken: String? = null,
                scopes: List<SpotifyScope>? = null,
            ): Token =
                Token(
                    accessToken,
                    "Bearer",
                    expiresIn = 0,
                    refreshToken,
                    scopeString = scopes?.joinToString(" ") { it.uri },
                    receivedAtMillis = expiresAtMillis ?: UNKNOWN_RECEIPT_TIME,
                )
        }
    }

@Serializable
public data class TokenValidityResponse(
    val isValid: Boolean,
    @Transient val exception: Exception? = null,
)
