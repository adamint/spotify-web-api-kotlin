// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.endpoints.pub

import com.adamratzman.spotify.GenericSpotifyApi
import com.adamratzman.spotify.SpotifyException.BadRequestException
import com.adamratzman.spotify.http.SpotifyEndpoint
import com.adamratzman.spotify.models.PlaylistUri
import com.adamratzman.spotify.models.UserUri
import com.adamratzman.spotify.models.serialization.toList
import com.adamratzman.spotify.utils.encodeUrl
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/**
 * This endpoint allow you check the playlists that a Spotify user follows.
 *
 * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/follow/)**
 */
public open class FollowingApi(
    api: GenericSpotifyApi,
) : SpotifyEndpoint(api) {
    /**
     * Check whether the signed-in user follows a specified playlist. This legacy route is Business-only.
     *
     * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/follow/check-user-following-playlist/)**
     *
     * @param playlist playlist id or uri
     * @param users Optional signed-in user's ID or URI. At most one value is accepted.
     *
     * @return A one-element list indicating whether the signed-in user follows the playlist.
     *
     * @throws [BadRequestException] if more than one ID is provided or Spotify rejects the request
     */
    @Deprecated("Legacy Business-only route checks only the signed-in user; use ClientFollowingApi.isFollowingPlaylist(playlist).")
    public suspend fun areFollowingPlaylist(
        playlist: String,
        vararg users: String,
    ): List<Boolean> {
        if (users.size > 1) throw BadRequestException("Playlist follower checks accept at most one signed-in user ID.")
        return get(
            endpointBuilder("/playlists/${PlaylistUri(playlist).id.encodeUrl()}/followers/contains")
                .with("ids", users.singleOrNull()?.let { UserUri(it).id.encodeUrl() })
                .toString(),
        ).toList(ListSerializer(Boolean.serializer()), api, json)
    }

    /**
     * Check whether the signed-in user follows the specified playlist. This legacy route is Business-only.
     *
     * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/follow/check-user-following-playlist/)**
     *
     * @param playlist playlist id or uri
     * @param user The signed-in user's Spotify ID or URI
     *
     * @return Whether the signed-in user follows the playlist.
     *
     * @throws [BadRequestException] if the playlist is not found or if the user does not exist
     */
    @Deprecated("Legacy Business-only route checks only the signed-in user; use ClientFollowingApi.isFollowingPlaylist(playlist).")
    @Suppress("DEPRECATION")
    public suspend fun isFollowingPlaylist(
        playlist: String,
        user: String,
    ): Boolean =
        areFollowingPlaylist(
            playlist,
            users = arrayOf(user),
        )[0]
}
