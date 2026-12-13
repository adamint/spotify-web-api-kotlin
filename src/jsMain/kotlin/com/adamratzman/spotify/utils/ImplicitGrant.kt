/* Spotify Web API, Kotlin Wrapper; MIT License, 2017-2022; Original author: Adam Ratzman */
@file:Suppress("unused")

package com.adamratzman.spotify.utils

import com.adamratzman.spotify.models.Token
import kotlinx.browser.window
import org.w3c.dom.url.URLSearchParams

/**
 * Parse a legacy Implicit Grant token from the current URL fragment.
 */
@Deprecated(
    "Spotify removed Implicit Grant. Read the PKCE callback code from the query string and exchange it with spotifyClientPkceApi.",
    level = DeprecationLevel.ERROR
)
public fun parseSpotifyCallbackHashToToken(): Token = parseImplicitGrantHash(window.location.hash.substring(1))

/**
 * Parse a legacy Implicit Grant token from the supplied URL fragment.
 *
 * @param hashString The Spotify hash string containing access_token, token_type, and expires_in.
 */
@Deprecated(
    "Spotify removed Implicit Grant. Read the PKCE callback code from the query string and exchange it with spotifyClientPkceApi.",
    level = DeprecationLevel.ERROR
)
public fun parseSpotifyCallbackHashToToken(hashString: String): Token = parseImplicitGrantHash(hashString)

private fun parseImplicitGrantHash(hashString: String): Token {
    val hash = URLSearchParams(hashString)

    return Token(
        hash.get("access_token") ?: throw IllegalStateException("access_token is not part of the hash!"),
        hash.get("token_type") ?: throw IllegalStateException("token_type is not part of the hash!"),
        hash.get("expires_in")?.toIntOrNull() ?: throw IllegalStateException("expires_in is not part of the hash!")
    )
}
