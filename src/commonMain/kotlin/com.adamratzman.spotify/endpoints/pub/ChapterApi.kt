// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.endpoints.pub

import com.adamratzman.spotify.GenericSpotifyApi
import com.adamratzman.spotify.SpotifyClientApi
import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.endpoints.fetchCatalogBatch
import com.adamratzman.spotify.http.SpotifyEndpoint
import com.adamratzman.spotify.models.Chapter
import com.adamratzman.spotify.models.ChapterList
import com.adamratzman.spotify.models.ChapterUri
import com.adamratzman.spotify.models.serialization.toObject
import com.adamratzman.spotify.utils.Market
import com.adamratzman.spotify.utils.catch
import com.adamratzman.spotify.utils.encodeUrl
import com.adamratzman.spotify.utils.getSpotifyId

/**
 * Spotify's chapter catalog. A user's account country takes precedence over the requested [Market].
 * Reading resume points requires a user token with [SpotifyScope.UserReadPlaybackPosition].
 *
 * [Spotify API reference](https://developer.spotify.com/personal/documentation/web-api/reference/get-a-chapter)
 */
public open class ChapterApi(
    api: GenericSpotifyApi,
) : SpotifyEndpoint(api) {
    /** Get a chapter by ID or URI, or `null` if it is not found. */
    public suspend fun getChapter(
        id: String,
        market: Market,
    ): Chapter? = getChapterForMarket(id, market)

    /**
     * Get up to 50 chapters by ID or URI per request, in input order with `null` slots preserved.
     *
     * Batch lookup is available again on the Personal tier since December 2026. On a batch 403 or 404,
     * the SDK fetches chapters individually.
     */
    public suspend fun getChapters(
        vararg ids: String,
        market: Market,
    ): List<Chapter?> = getChaptersForMarket(ids, market)

    internal suspend fun getChapterForMarket(
        id: String,
        market: Market?,
    ): Chapter? =
        catch(catchBadRequest = false) {
            get(
                endpointBuilder("/chapters/${ChapterUri(id).id.encodeUrl()}")
                    .with("market", market?.getSpotifyId())
                    .toString(),
            ).toObject(Chapter.serializer(), api, json)
        }

    internal suspend fun getChaptersForMarket(
        ids: Array<out String>,
        market: Market?,
    ): List<Chapter?> {
        checkBulkRequesting(50, ids.size)
        return bulkStatelessRequest(50, ids.toList()) { chunk ->
            fetchCatalogBatch(chunk, { getChapterForMarket(it, market) }) {
                get(
                    endpointBuilder("/chapters")
                        .with("ids", chunk.joinToString(",") { ChapterUri(it).id.encodeUrl() })
                        .with("market", market?.getSpotifyId())
                        .toString(),
                ).toObject(ChapterList.serializer(), api, json).chapters
            }
        }.flatten()
    }
}

/** Chapter catalog lookups that can infer the market from the user's account. */
public class ClientChapterApi(
    api: SpotifyClientApi,
) : ChapterApi(api) {
    public suspend fun getChapter(id: String): Chapter? = getChapterForMarket(id, null)

    /** Like [ChapterApi.getChapters], using the account's market. */
    public suspend fun getChapters(vararg ids: String): List<Chapter?> = getChaptersForMarket(ids, null)
}
