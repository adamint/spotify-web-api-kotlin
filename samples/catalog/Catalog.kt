// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.spotifyClientApi

internal suspend fun browseCatalog(
    baseUrl: String,
    query: String,
): String? {
    val api =
        spotifyClientApi {
            authorization { token = Token("offline-sample-token", "Bearer", 3600) }
            options {
                proxyBaseUrl = baseUrl
                automaticRefresh = false
            }
        }.build()
    val first = api.search.searchArtist(query, limit = 1)
    val firstArtist = first.items.firstOrNull() ?: return null
    val artists = first.items + first.getNext()?.items.orEmpty()
    val details = checkNotNull(api.artists.getArtist(firstArtist.id)) { "Artist details not found." }
    val genres = details.genres.joinToString().ifBlank { "not available" }
    return "${artists.joinToString { it.name ?: it.id }}. Genres: $genres"
}
