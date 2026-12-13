// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.endpoints.pub

import com.adamratzman.spotify.GenericSpotifyApi
import com.adamratzman.spotify.SpotifyAppApi
import com.adamratzman.spotify.SpotifyException.BadRequestException
import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.endpoints.fetchCatalogBatch
import com.adamratzman.spotify.http.SpotifyEndpoint
import com.adamratzman.spotify.models.AudiobookUri
import com.adamratzman.spotify.models.PagingObject
import com.adamratzman.spotify.models.Show
import com.adamratzman.spotify.models.ShowItem
import com.adamratzman.spotify.models.ShowList
import com.adamratzman.spotify.models.ShowUri
import com.adamratzman.spotify.models.SimpleEpisode
import com.adamratzman.spotify.models.SimpleShow
import com.adamratzman.spotify.models.SpotifyUri
import com.adamratzman.spotify.models.serialization.instantiateLateinitsForPagingObject
import com.adamratzman.spotify.models.serialization.toNonNullablePagingObject
import com.adamratzman.spotify.models.serialization.toObject
import com.adamratzman.spotify.utils.Market
import com.adamratzman.spotify.utils.catch
import com.adamratzman.spotify.utils.encodeUrl
import com.adamratzman.spotify.utils.getSpotifyId

/**
 * Endpoints for retrieving information about one or more shows and their episodes from the Spotify catalog.
 *
 * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/shows/)**
 */
public open class ShowApi(
    api: GenericSpotifyApi,
) : SpotifyEndpoint(api) {
    /**
     * Get Spotify catalog information for a single show identified by its unique Spotify ID.
     *
     * **Reading the user’s resume points on episode objects requires the [SpotifyScope.UserReadPlaybackPosition] scope**
     *
     * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/tracks/get-track/)**
     *
     * @param id The Spotify ID for the show.
     * @param market If a country code is specified, only shows and episodes that are available in that market will be returned.
     * If a valid user access token is specified in the request header, the country associated with the user account will take priority over this parameter.
     * Note: If neither market or user country are provided, the content is considered unavailable for the client.
     * Users can view the country that is associated with their account in the account settings. Required for [SpotifyAppApi], but **you may use [Market.FROM_TOKEN] to get the user market**
     *
     * @return possibly-null Show. This behavior is *not the same* as in [getShows]
     */
    public suspend fun getShow(
        id: String,
        market: Market,
    ): Show? =
        catch {
            fetchShow(id, market).toObject(Show.serializer(), api, json)
        }

    internal suspend fun fetchShow(
        id: String,
        market: Market?,
    ): String =
        get(
            endpointBuilder("/shows/${ShowUri(id).id.encodeUrl()}").with("market", market?.getSpotifyId()).toString(),
        )

    internal suspend fun fetchSimpleShow(
        id: String,
        market: Market?,
    ): SimpleShow = fetchShow(id, market).toObject(SimpleShow.serializer(), api, json)

    /**
     * Get Spotify catalog information for multiple shows based on their Spotify IDs.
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
     * @param market If a country code is specified, only shows and episodes that are available in that market will be returned.
     * If a valid user access token is specified in the request header, the country associated with the user account will take priority over this parameter.
     * Note: If neither market or user country are provided, the content is considered unavailable for the client.
     * Users can view the country that is associated with their account in the account settings. Required for [SpotifyAppApi], but **you may use [Market.FROM_TOKEN] to get the user market**
     *
     * @return List of possibly-null [SimpleShow] objects, if the show was not found or invalid ids were provided.
     */
    public suspend fun getShows(
        vararg ids: String,
        market: Market,
    ): List<SimpleShow?> {
        checkBulkRequesting(50, ids.size)
        return bulkStatelessRequest(50, ids.toList()) { chunk ->
            fetchCatalogBatch(chunk, { fetchSimpleShow(it, market) }) {
                get(
                    endpointBuilder("/shows")
                        .with("ids", chunk.joinToString(",") { ShowUri(it).id.encodeUrl() })
                        .with("market", market.getSpotifyId())
                        .toString(),
                ).toObject(ShowList.serializer(), api, json).shows
            }
        }.flatten()
    }

    /**
     * Get a page of podcast episodes and/or audiobook chapters. Spotify's `type` field determines the item type.
     *
     * **Reading the user’s resume points on episode objects requires the [SpotifyScope.UserReadPlaybackPosition] scope**
     *
     * **[Api Reference](https://developer.spotify.com/personal/documentation/web-api/reference/get-a-shows-episodes)**
     *
     * @param id The Spotify ID or URI for the show or audiobook.
     * @param market If a country code is specified, only shows and episodes that are available in that market will be returned.
     * If a valid user access token is specified in the request header, the country associated with the user account will take priority over this parameter.
     * Note: If neither market or user country are provided, the content is considered unavailable for the client.
     * Users can view the country that is associated with their account in the account settings. Required for [SpotifyAppApi], but **you may use [Market.FROM_TOKEN] to get the user market**
     * @param limit The number of objects to return. Default: 20 (or api limit). Minimum: 1. Maximum: 50.
     * @param offset The index of the first item to return. Default: 0. Use with limit to get the next set of items
     *
     * @throws BadRequestException if the show cannot be found
     */
    public suspend fun getShowItems(
        id: String,
        limit: Int? = null,
        offset: Int? = null,
        market: Market,
    ): PagingObject<ShowItem> = getShowItemsForMarket(id, limit, offset, market)

    /**
     * Get podcast episodes only. Paging links and counts still refer to the unfiltered Spotify response.
     * A page can be empty even when it has a next page.
     */
    @Deprecated("Use getShowItems to retrieve podcast episodes and audiobook chapters.")
    public suspend fun getShowEpisodes(
        id: String,
        limit: Int? = null,
        offset: Int? = null,
        market: Market,
    ): PagingObject<SimpleEpisode> = getShowItems(id, limit, offset, market).episodesOnly()

    internal suspend fun getShowItemsForMarket(
        id: String,
        limit: Int?,
        offset: Int?,
        market: Market?,
    ): PagingObject<ShowItem> {
        val showId = (SpotifyUri.safeInitiate(id, ::ShowUri) ?: AudiobookUri(id)).id
        return get(
            endpointBuilder("/shows/${showId.encodeUrl()}/episodes")
                .with("limit", limit)
                .with("offset", offset)
                .with("market", market?.getSpotifyId())
                .toString(),
        ).toNonNullablePagingObject(ShowItem.serializer(), api = api, json = json)
    }

    internal fun PagingObject<ShowItem>.episodesOnly(): PagingObject<SimpleEpisode> =
        PagingObject(href, items.filterIsInstance<SimpleEpisode>(), limit, next, offset, previous, total).also { page ->
            page.instantiateLateinitsForPagingObject(SimpleEpisode::class, api)
            page.pageDecoder = { response ->
                response.toNonNullablePagingObject(ShowItem.serializer(), api = api, json = json).episodesOnly()
            }
        }
}
