// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.endpoints.pub

import com.adamratzman.spotify.GenericSpotifyApi
import com.adamratzman.spotify.SpotifyClientApi
import com.adamratzman.spotify.endpoints.fetchCatalogBatch
import com.adamratzman.spotify.http.SpotifyEndpoint
import com.adamratzman.spotify.models.Audiobook
import com.adamratzman.spotify.models.AudiobookList
import com.adamratzman.spotify.models.AudiobookUri
import com.adamratzman.spotify.models.PagingObject
import com.adamratzman.spotify.models.SimpleChapter
import com.adamratzman.spotify.models.serialization.toNonNullablePagingObject
import com.adamratzman.spotify.models.serialization.toObject
import com.adamratzman.spotify.utils.Market
import com.adamratzman.spotify.utils.catch
import com.adamratzman.spotify.utils.encodeUrl
import com.adamratzman.spotify.utils.getSpotifyId

/**
 * Spotify's audiobook catalog. A user's account country takes precedence over the requested [Market].
 *
 * [Spotify API reference](https://developer.spotify.com/personal/documentation/web-api/reference/get-an-audiobook)
 */
public open class AudiobookApi(
    api: GenericSpotifyApi,
) : SpotifyEndpoint(api) {
    /** Get an audiobook by ID or URI, or `null` if it is not found. */
    public suspend fun getAudiobook(
        id: String,
        market: Market,
    ): Audiobook? = getAudiobookForMarket(id, market)

    /**
     * Get up to 50 audiobooks by ID or URI per request, in input order with `null` slots preserved.
     *
     * Batch lookup is available again on the Personal tier since December 2026. On a batch 403 or 404,
     * the SDK fetches audiobooks individually.
     */
    public suspend fun getAudiobooks(
        vararg ids: String,
        market: Market,
    ): List<Audiobook?> = getAudiobooksForMarket(ids, market)

    /** Get a page of chapters in an audiobook. */
    public suspend fun getAudiobookChapters(
        id: String,
        limit: Int? = null,
        offset: Int? = null,
        market: Market,
    ): PagingObject<SimpleChapter> = getAudiobookChaptersForMarket(id, limit, offset, market)

    internal suspend fun getAudiobookForMarket(
        id: String,
        market: Market?,
    ): Audiobook? =
        catch(catchBadRequest = false) {
            get(
                endpointBuilder("/audiobooks/${AudiobookUri(id).id.encodeUrl()}")
                    .with("market", market?.getSpotifyId())
                    .toString(),
            ).toObject(Audiobook.serializer(), api, json)
        }

    internal suspend fun getAudiobooksForMarket(
        ids: Array<out String>,
        market: Market?,
    ): List<Audiobook?> {
        checkBulkRequesting(50, ids.size)
        return bulkStatelessRequest(50, ids.toList()) { chunk ->
            fetchCatalogBatch(chunk, { getAudiobookForMarket(it, market) }) {
                get(
                    endpointBuilder("/audiobooks")
                        .with("ids", chunk.joinToString(",") { AudiobookUri(it).id.encodeUrl() })
                        .with("market", market?.getSpotifyId())
                        .toString(),
                ).toObject(AudiobookList.serializer(), api, json).audiobooks
            }
        }.flatten()
    }

    internal suspend fun getAudiobookChaptersForMarket(
        id: String,
        limit: Int?,
        offset: Int?,
        market: Market?,
    ): PagingObject<SimpleChapter> =
        get(
            endpointBuilder("/audiobooks/${AudiobookUri(id).id.encodeUrl()}/chapters")
                .with("limit", limit)
                .with("offset", offset)
                .with("market", market?.getSpotifyId())
                .toString(),
        ).toNonNullablePagingObject(SimpleChapter.serializer(), api = api, json = json)
}

/** Audiobook catalog lookups that can infer the market from the user's account. */
public class ClientAudiobookApi(
    api: SpotifyClientApi,
) : AudiobookApi(api) {
    public suspend fun getAudiobook(id: String): Audiobook? = getAudiobookForMarket(id, null)

    /** Like [AudiobookApi.getAudiobooks], using the account's market. */
    public suspend fun getAudiobooks(vararg ids: String): List<Audiobook?> = getAudiobooksForMarket(ids, null)

    public suspend fun getAudiobookChapters(
        id: String,
        limit: Int? = null,
        offset: Int? = null,
    ): PagingObject<SimpleChapter> = getAudiobookChaptersForMarket(id, limit, offset, null)
}
