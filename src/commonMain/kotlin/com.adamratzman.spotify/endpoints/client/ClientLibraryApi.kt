// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.endpoints.client

import com.adamratzman.spotify.GenericSpotifyApi
import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.http.SpotifyEndpoint
import com.adamratzman.spotify.models.AlbumUri
import com.adamratzman.spotify.models.AudiobookUri
import com.adamratzman.spotify.models.EpisodeUri
import com.adamratzman.spotify.models.PagingObject
import com.adamratzman.spotify.models.SavedAlbum
import com.adamratzman.spotify.models.SavedEpisode
import com.adamratzman.spotify.models.SavedShow
import com.adamratzman.spotify.models.SavedTrack
import com.adamratzman.spotify.models.ShowUri
import com.adamratzman.spotify.models.SimpleAudiobook
import com.adamratzman.spotify.models.SpotifyTrackUri
import com.adamratzman.spotify.models.serialization.toList
import com.adamratzman.spotify.models.serialization.toNonNullablePagingObject
import com.adamratzman.spotify.utils.Market
import com.adamratzman.spotify.utils.getSpotifyId
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/**
 * Endpoints for retrieving information about, and managing, tracks and albums that the current user has saved in their “Your Music” library.
 *
 * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/library/)**
 */
public class ClientLibraryApi(
    api: GenericSpotifyApi,
) : SpotifyEndpoint(api) {
    /**
     * Get a list of the songs saved in the current Spotify user’s ‘Your Music’ library.
     *
     * **Requires** the [SpotifyScope.UserLibraryRead] scope
     *
     * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/library/get-users-saved-tracks/)**
     *
     * @param limit The number of objects to return. Default: 50 (or api limit). Minimum: 1. Maximum: 50.
     * @param offset The index of the first item to return. Default: 0. Use with limit to get the next set of items
     * @param market Provide this parameter if you want the list of returned items to be relevant to a particular country.
     * If omitted, the returned items will be relevant to all countries.
     *
     * @return [PagingObject] of [SavedTrack] ordered by position in library
     */
    public suspend fun getSavedTracks(
        limit: Int? = api.spotifyApiOptions.defaultLimit,
        offset: Int? = null,
        market: Market? = null,
    ): PagingObject<SavedTrack> {
        requireScopes(SpotifyScope.UserLibraryRead)

        return get(
            endpointBuilder("/me/tracks")
                .with("limit", limit)
                .with("offset", offset)
                .with("market", market?.getSpotifyId())
                .toString(),
        ).toNonNullablePagingObject(SavedTrack.serializer(), api = api, json = json)
    }

    /**
     * Get a list of the albums saved in the current Spotify user’s ‘Your Music’ library.
     *
     * **Requires** the [SpotifyScope.UserLibraryRead] scope
     *
     * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/library/get-users-saved-albums/)**
     *
     * @param limit The number of objects to return. Default: 50 (or api limit). Minimum: 1. Maximum: 50.
     * @param offset The index of the first item to return. Default: 0. Use with limit to get the next set of items
     * @param market Provide this parameter if you want the list of returned items to be relevant to a particular country.
     * If omitted, the returned items will be relevant to all countries.
     *
     * @return Paging Object of [SavedAlbum] ordered by position in library
     */
    public suspend fun getSavedAlbums(
        limit: Int? = api.spotifyApiOptions.defaultLimit,
        offset: Int? = null,
        market: Market? = null,
    ): PagingObject<SavedAlbum> {
        requireScopes(SpotifyScope.UserLibraryRead)

        return get(
            endpointBuilder("/me/albums")
                .with("limit", limit)
                .with("offset", offset)
                .with("market", market?.getSpotifyId())
                .toString(),
        ).toNonNullablePagingObject(SavedAlbum.serializer(), api = api, json = json)
    }

    /**
     * Get a list of shows saved in the current Spotify user’s library.
     * Optional parameters can be used to limit the number of shows returned.
     *
     * **Requires** the [SpotifyScope.UserLibraryRead] scope
     *
     * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/library/get-users-saved-albums/)**
     *
     * @param limit The number of objects to return. Default: 50 (or api limit). Minimum: 1. Maximum: 50.
     * @param offset The index of the first item to return. Default: 0. Use with limit to get the next set of items
     *
     * @return Paging Object of [SavedShow] ordered by position in library
     */
    public suspend fun getSavedShows(
        limit: Int? = api.spotifyApiOptions.defaultLimit,
        offset: Int? = null,
    ): PagingObject<SavedShow> {
        requireScopes(SpotifyScope.UserLibraryRead)

        return get(
            endpointBuilder("/me/shows").with("limit", limit).with("offset", offset).toString(),
        ).toNonNullablePagingObject(SavedShow.serializer(), api = api, json = json)
    }

    /**
     * Get a list of the episodes saved in the current Spotify user’s library.
     * This API endpoint is in beta and could change without warning.
     *
     * **Requires** the [SpotifyScope.UserLibraryRead] scope
     *
     * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/library/get-users-saved-albums/)**
     *
     * @param limit The number of objects to return. Default: 50 (or api limit). Minimum: 1. Maximum: 50.
     * @param offset The index of the first item to return. Default: 0. Use with limit to get the next set of items
     * @param market Provide this parameter if you want the list of returned items to be relevant to a particular country.
     * If omitted, the returned items will be relevant to all countries.
     *
     * @return Paging Object of [SavedEpisode] ordered by position in library
     */
    public suspend fun getSavedEpisodes(
        limit: Int? = api.spotifyApiOptions.defaultLimit,
        offset: Int? = null,
        market: Market? = null,
    ): PagingObject<SavedEpisode> {
        requireScopes(SpotifyScope.UserLibraryRead)

        return get(
            endpointBuilder("/me/episodes")
                .with("limit", limit)
                .with("offset", offset)
                .with("market", market)
                .toString(),
        ).toNonNullablePagingObject(SavedEpisode.serializer(), api = api, json = json)
    }

    /**
     * Get the current user's saved audiobooks. Spotify returns simplified audiobooks directly, without
     * a saved-at wrapper. Requires [SpotifyScope.UserLibraryRead].
     *
     * [Spotify API reference](https://developer.spotify.com/personal/documentation/web-api/reference/get-users-saved-audiobooks)
     */
    public suspend fun getSavedAudiobooks(
        limit: Int? = api.spotifyApiOptions.defaultLimit,
        offset: Int? = null,
    ): PagingObject<SimpleAudiobook> {
        requireScopes(SpotifyScope.UserLibraryRead)
        return get(
            endpointBuilder("/me/audiobooks").with("limit", limit).with("offset", offset).toString(),
        ).toNonNullablePagingObject(SimpleAudiobook.serializer(), api = api, json = json)
    }

    /**
     * Check whether URI-addressed items are in the current user's library.
     *
     * Spotify accepts at most 40 URIs per request. With bulk requests enabled, larger inputs are chunked.
     */
    public suspend fun contains(vararg uris: String): List<Boolean> = containsUris(40, *uris)

    internal suspend fun containsLegacy(vararg uris: String): List<Boolean> = containsUris(50, *uris)

    private suspend fun containsUris(
        maxItemsWithoutBulk: Int,
        vararg uris: String,
    ): List<Boolean> {
        validateLibraryUris(uris)
        requireLibraryScopes(uris, modify = false)
        checkBulkRequesting(maxItemsWithoutBulk, uris.size)
        return uris.toList().chunked(40).flatMap { chunk ->
            get(
                endpointBuilder("/me/library/contains")
                    .with("uris", chunk.joinToString(","))
                    .toString(),
            ).toList(ListSerializer(Boolean.serializer()), api, json)
        }
    }

    /**
     * Save URI-addressed items to the current user's library.
     *
     * Spotify accepts at most 40 URIs per request. With bulk requests enabled, larger inputs are chunked.
     */
    public suspend fun save(vararg uris: String) {
        saveUris(40, *uris)
    }

    internal suspend fun saveLegacy(vararg uris: String) {
        saveUris(50, *uris)
    }

    private suspend fun saveUris(
        maxItemsWithoutBulk: Int,
        vararg uris: String,
    ) {
        validateLibraryUris(uris)
        requireLibraryScopes(uris, modify = true)
        checkBulkRequesting(maxItemsWithoutBulk, uris.size)
        uris.toList().chunked(40).forEach { chunk ->
            put(endpointBuilder("/me/library").with("uris", chunk.joinToString(",")).toString())
        }
    }

    /**
     * Remove URI-addressed items from the current user's library.
     *
     * Spotify accepts at most 40 URIs per request. With bulk requests enabled, larger inputs are chunked.
     */
    public suspend fun remove(vararg uris: String) {
        removeUris(40, *uris)
    }

    internal suspend fun removeLegacy(vararg uris: String) {
        removeUris(50, *uris)
    }

    private suspend fun removeUris(
        maxItemsWithoutBulk: Int,
        vararg uris: String,
    ) {
        validateLibraryUris(uris)
        requireLibraryScopes(uris, modify = true)
        checkBulkRequesting(maxItemsWithoutBulk, uris.size)
        uris.toList().chunked(40).forEach { chunk ->
            delete(endpointBuilder("/me/library").with("uris", chunk.joinToString(",")).toString())
        }
    }

    @Deprecated("Use contains with a Spotify URI.")
    public suspend fun contains(
        type: LibraryType,
        id: String,
    ): Boolean = contains(type.uri(id))[0]

    @Deprecated("Use contains with Spotify URIs.")
    public suspend fun contains(
        type: LibraryType,
        vararg ids: String,
    ): List<Boolean> = containsLegacy(*ids.map { type.uri(it) }.toTypedArray())

    @Deprecated("Use save with a Spotify URI.")
    public suspend fun add(
        type: LibraryType,
        id: String,
    ): Unit = save(type.uri(id))

    @Deprecated("Use save with Spotify URIs.")
    public suspend fun add(
        type: LibraryType,
        vararg ids: String,
    ): Unit = saveLegacy(*ids.map { type.uri(it) }.toTypedArray())

    @Deprecated("Use remove with a Spotify URI.")
    public suspend fun remove(
        type: LibraryType,
        id: String,
    ): Unit = remove(type.uri(id))

    @Deprecated("Use remove with Spotify URIs.")
    public suspend fun remove(
        type: LibraryType,
        vararg ids: String,
    ): Unit = removeLegacy(*ids.map { type.uri(it) }.toTypedArray())

    private fun validateLibraryUris(uris: Array<out String>) {
        require(uris.isNotEmpty()) { "At least one Spotify URI must be provided" }
        uris.forEach { uri ->
            require(uriType(uri) in libraryUriTypes) { "Unsupported Spotify library URI: $uri" }
        }
    }

    private fun requireLibraryScopes(
        uris: Array<out String>,
        modify: Boolean,
    ) {
        val types = uris.map(::uriType).toSet()
        if (types.any { it in mediaUriTypes }) {
            requireScopes(if (modify) SpotifyScope.UserLibraryModify else SpotifyScope.UserLibraryRead)
        }
        if (types.any { it == "artist" || it == "user" }) {
            requireScopes(if (modify) SpotifyScope.UserFollowModify else SpotifyScope.UserFollowRead)
        }
        if ("playlist" in types) {
            requireScopes(if (modify) SpotifyScope.PlaylistModifyPublic else SpotifyScope.PlaylistReadPrivate)
        }
    }

    private fun uriType(uri: String): String {
        val parts = uri.split(":")
        require(parts.size >= 3 && parts[0] == "spotify" && parts[2].isNotBlank()) {
            "Invalid Spotify URI: $uri"
        }
        return parts[1]
    }

    private companion object {
        val mediaUriTypes = setOf("track", "album", "episode", "show", "audiobook")
        val libraryUriTypes = mediaUriTypes + setOf("artist", "user", "playlist")
    }
}

/**
 * Type of object in a user's Spotify library
 *
 * @param value Spotify id for the type
 * @param id How to transform an id (or uri) input into its Spotify id
 */
public enum class LibraryType(
    private val value: String,
    internal val id: (String) -> String,
    internal val uri: (String) -> String,
) {
    Track("tracks", { SpotifyTrackUri(it).id }, { SpotifyTrackUri(it).uri }),
    Album("albums", { AlbumUri(it).id }, { AlbumUri(it).uri }),
    Episode("episodes", { EpisodeUri(it).id }, { EpisodeUri(it).uri }),
    Show("shows", { ShowUri(it).id }, { ShowUri(it).uri }),
    Audiobook("audiobooks", { AudiobookUri(it).id }, { AudiobookUri(it).uri }),
    ;

    override fun toString(): String = value
}
