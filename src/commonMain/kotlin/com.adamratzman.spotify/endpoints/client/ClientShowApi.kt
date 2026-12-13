// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.endpoints.client

import com.adamratzman.spotify.GenericSpotifyApi
import com.adamratzman.spotify.SpotifyException.BadRequestException
import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.endpoints.fetchCatalogBatch
import com.adamratzman.spotify.endpoints.pub.ShowApi
import com.adamratzman.spotify.models.PagingObject
import com.adamratzman.spotify.models.Show
import com.adamratzman.spotify.models.ShowItem
import com.adamratzman.spotify.models.ShowList
import com.adamratzman.spotify.models.ShowUri
import com.adamratzman.spotify.models.SimpleEpisode
import com.adamratzman.spotify.models.SimpleShow
import com.adamratzman.spotify.models.serialization.toObject
import com.adamratzman.spotify.utils.Market
import com.adamratzman.spotify.utils.catch
import com.adamratzman.spotify.utils.encodeUrl

/**
 * Endpoints for retrieving information about one or more shows and their episodes from the Spotify catalog.
 *
 * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/shows/)**
 */
public class ClientShowApi(
    api: GenericSpotifyApi,
) : ShowApi(api) {
    /**
     * Get Spotify catalog information for a single show identified by its unique Spotify ID. The [Market] associated with
     * the user account will be used.
     *
     * **Reading the user’s resume points on episode objects requires the [SpotifyScope.UserReadPlaybackPosition] scope**
     *
     * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/tracks/get-track/)**
     *
     * @param id The Spotify ID for the show.
     *
     * @return possibly-null Show. This behavior is *not the same* as in [getShows]
     */
    public suspend fun getShow(id: String): Show? =
        catch {
            fetchShow(id, market = null).toObject(Show.serializer(), api, json)
        }

    /**
     * Get Spotify catalog information for multiple shows based on their Spotify IDs. The [Market] associated with
     * the user account will be used.
     *
     * Batch lookup is available again on the Personal tier since December 2026. On a batch 403 or 404,
     * the SDK fetches shows individually.
     *
     * **Invalid show ids will result in a [BadRequestException]
     *
     * **Reading the user’s resume points on episode objects requires the [SpotifyScope.UserReadPlaybackPosition] scope**
     *
     * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/shows/get-several-shows/)**
     *
     * @param ids The id or uri for the shows. Maximum **50**.
     *
     * @return List of possibly-null [SimpleShow] objects.
     * @throws BadRequestException If any invalid show id is provided
     */
    public suspend fun getShows(vararg ids: String): List<SimpleShow?> {
        checkBulkRequesting(50, ids.size)
        return bulkStatelessRequest(50, ids.toList()) { chunk ->
            fetchCatalogBatch(chunk, { fetchSimpleShow(it, market = null) }) {
                get(
                    endpointBuilder("/shows")
                        .with("ids", chunk.joinToString(",") { ShowUri(it).id.encodeUrl() })
                        .toString(),
                ).toObject(ShowList.serializer(), api, json).shows
            }
        }.flatten()
    }

    /**
     * Get podcast episodes and/or audiobook chapters using the user's account country.
     */
    public suspend fun getShowItems(
        id: String,
        limit: Int? = null,
        offset: Int? = null,
    ): PagingObject<ShowItem> = getShowItemsForMarket(id, limit, offset, null)

    /**
     * Get podcast episodes only using the user's account country. Paging links and counts still refer to
     * the unfiltered Spotify response. A page can be empty even when it has a next page.
     */
    @Deprecated("Use getShowItems to retrieve podcast episodes and audiobook chapters.")
    public suspend fun getShowEpisodes(
        id: String,
        limit: Int? = null,
        offset: Int? = null,
    ): PagingObject<SimpleEpisode> = getShowItems(id, limit, offset).episodesOnly()
}
