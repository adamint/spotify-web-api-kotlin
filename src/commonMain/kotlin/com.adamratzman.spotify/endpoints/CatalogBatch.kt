// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.endpoints

import com.adamratzman.spotify.SpotifyException.BadRequestException
import com.adamratzman.spotify.utils.catch

internal suspend fun <T> fetchCatalogBatch(
    ids: List<String>,
    fetchOne: suspend (String) -> T?,
    fetchBatch: suspend () -> List<T?>,
): List<T?> =
    try {
        fetchBatch()
    } catch (e: BadRequestException) {
        if (e.statusCode != 403 && e.statusCode != 404) throw e
        ids.map { id -> catch(catchBadRequest = false) { fetchOne(id) } }
    }
