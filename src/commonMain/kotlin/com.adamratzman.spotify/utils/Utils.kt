// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.utils

import com.adamratzman.spotify.SpotifyException
import com.adamratzman.spotify.models.ResultEnum
import kotlinx.serialization.json.JsonElement

/**
 * The current time in milliseconds since UNIX epoch.
 */
public expect fun getCurrentTimeMs(): Long

/**
 * Format date to ISO 8601 format
 */
internal expect fun formatDate(date: Long): String

internal fun jsonMap(vararg pairs: Pair<String, JsonElement>) = pairs.toMap().toMutableMap()

internal suspend inline fun <T> catch(
    catchInternalServerError: Boolean = false,
    catchBadRequest: Boolean = true,
    crossinline function: suspend () -> T,
): T? =
    try {
        function()
    } catch (e: SpotifyException.BadRequestException) {
        val shouldCatch =
            e.statusCode == 404 || (catchBadRequest && e.statusCode == 400) ||
                (catchInternalServerError && e.statusCode in 500..599)
        if (!shouldCatch) throw e
        null
    }

internal fun <T : ResultEnum> Array<T>.match(identifier: String) =
    firstOrNull { it.retrieveIdentifier().toString().equals(identifier, true) }

public expect fun <T> runBlockingOnJvmAndNative(block: suspend () -> T): T
