// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.endpoints.pub

import com.adamratzman.spotify.GenericSpotifyApi
import com.adamratzman.spotify.SpotifyClientApi
import com.adamratzman.spotify.SpotifyException.BadRequestException
import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.http.SpotifyEndpoint
import com.adamratzman.spotify.models.Artist
import com.adamratzman.spotify.models.PagingObject
import com.adamratzman.spotify.models.Playlist
import com.adamratzman.spotify.models.SearchFilter
import com.adamratzman.spotify.models.SearchFilterType
import com.adamratzman.spotify.models.SimpleAlbum
import com.adamratzman.spotify.models.SimpleAudiobook
import com.adamratzman.spotify.models.SimpleEpisode
import com.adamratzman.spotify.models.SimplePlaylist
import com.adamratzman.spotify.models.SimpleShow
import com.adamratzman.spotify.models.SimpleTrack
import com.adamratzman.spotify.models.SpotifySearchBestMatch
import com.adamratzman.spotify.models.SpotifySearchResult
import com.adamratzman.spotify.models.Track
import com.adamratzman.spotify.models.serialization.toNonNullablePagingObject
import com.adamratzman.spotify.models.serialization.toNullablePagingObject
import com.adamratzman.spotify.models.serialization.toObject
import com.adamratzman.spotify.utils.Language
import com.adamratzman.spotify.utils.Market
import com.adamratzman.spotify.utils.encodeUrl
import com.adamratzman.spotify.utils.getSpotifyId
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonObject

private const val SEARCH_LANGUAGE_DEPRECATION =
    "Spotify does not document a language parameter for search. Omit language; it is ignored."

/**
 * Get Spotify catalog information about artists, albums, tracks or playlists that match a keyword string.
 * It is possible to have 0 results and no exception thrown with these methods. Check the size of items returned.
 *
 * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/search/search/)**
 */
public open class SearchApi(
    api: GenericSpotifyApi,
) : SpotifyEndpoint(api) {
    /**
     * Describes which object to search for
     *
     * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/search/search/)**
     *
     * @param id The internal id
     */
    public enum class SearchType(
        public val id: String,
    ) {
        Album("album"),
        Track("track"),
        Artist("artist"),
        Playlist("playlist"),
        Show("show"),
        Episode("episode"),
        Audiobook("audiobook"),
    }

    /**
     * Get Spotify Catalog information about artists, albums, tracks and/or playlists that match a keyword string.
     *
     * **Information from Spotify**:
     * Writing a Query - Guidelines
     *
     * Keyword matching:
     *
     * Matching of search keywords is not case-sensitive. Operators, however, should be specified in uppercase. Unless surrounded by double quotation marks, keywords are matched in any order. For example: q=roadhouse&20blues matches both “Blues Roadhouse” and “Roadhouse of the Blues”. q="roadhouse&20blues" matches “My Roadhouse Blues” but not “Roadhouse of the Blues”.
     *
     * Searching for playlists returns results where the query keyword(s) match any part of the playlist’s name or description. Only popular public playlists are returned.
     *
     * Operator: The operator NOT can be used to exclude results.
     *
     * For example: q=roadhouse%20NOT%20blues returns items that match “roadhouse” but excludes those that also contain the keyword “blues”.
     *
     * Similarly, the OR operator can be used to broaden the search: q=roadhouse%20OR%20blues returns all the results that include either of the terms. Only one OR operator can be used in a query.
     *
     * Note: Operators must be specified in uppercase. Otherwise, they are handled as normal keywords to be matched.
     *
     * Wildcards: The asterisk (*) character can, with some limitations, be used as a wildcard (maximum: 2 per query). It matches a variable number of non-white-space characters. It cannot be used:
     - in a quoted phrase
     - in a field filter
     - when there is a dash (“-“) in the query
     - or as the first character of the keyword string Field filters: By default, results are returned when a match is found in any field of the target object type. Searches can be made more specific by specifying an album, artist or track field filter.
     *
     * For example: The query q=album:gold%20artist:abba&type=album returns only albums with the text “gold” in the album name and the text “abba” in the artist name.
     *
     * To limit the results to a particular year, use the field filter year with album, artist, and track searches.
     *
     * For example: q=bob%20year:2014
     *
     * Or with a date range. For example: q=bob%20year:1980-2020 To retrieve only albums released in the last two weeks, use the field filter tag:new in album searches.
     *
     * To retrieve only albums with the lowest 10% popularity, use the field filter tag:hipster in album searches. Note: This field filter only works with album searches.
     *
     * Depending on object types being searched for, other field filters, include genre (applicable to tracks and artists), upc, and isrc. For example: q=lil%20genre:%22southern%20hip%20hop%22&type=artist. Use double quotation marks around the genre keyword string if it contains spaces.
     *
     * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/search/search/)**
     *
     * @param query Search query keywords and optional field filters and operators (filters and operators can be provided in [filters]). You can narrow down your search using field filters. The available filters are album, artist, track, year, upc, tag:hipster, tag:new, isrc, and genre. Each field filter only applies to certain result types.

     The artist filter can be used while searching albums, artists or tracks.
     The album and year filters can be used while searching albums or tracks. You can filter on a single year or a range (e.g. 1955-1960).
     The genre filter can be use while searching tracks and artists.
     The isrc and track filters can be used while searching tracks.
     The upc, tag:new and tag:hipster filters can only be used while searching albums. The tag:new filter will return albums released in the past two weeks and tag:hipster can be used to return only albums with the lowest 10% popularity.

     You can also use the NOT operator to exclude keywords from your search.

     Example value:
     "remaster%20track:Doxy+artist:Miles%20Davis"
     * @param filters Optional list of [SearchFilter] to apply to this search.
     * @param searchTypes A list of item types to search across. Search results include hits from all the specified item types.
     * @param limit Maximum number of results to return. Omit it to use the access-tier default.
     Personal tier default: 5; maximum: 10.
     Business tier default: 20; maximum: 50.
     Minimum: 1
     Note: The limit is applied within each type, not on the total response.
     For example, if the limit value is 3 and the type is artist,album, the response contains 3 artists and 3 albums.
     * @param offset The index of the first result to return.
     Default: 0 (the first result).
     Maximum offset (including limit): 10,00.
     Use with limit to get the next page of search results.
     * @param market If a country code is specified, only artists, albums, and tracks with content that is playable in that market is returned. Note:
     - Playlist results are not affected by the market parameter.
     - If market is set to from_token, and a valid access token is specified in the request header, only content playable in the country associated with the user account, is returned.
     - Users can view the country that is associated with their account in the account settings. A user must grant access to the [SpotifyScope.UserReadPrivate] scope prior to when the access token is issued.
     **Note**: episodes will not be returned if this is NOT specified
     * @param includeExternal If true, the response will include any relevant audio content that is hosted externally. By default external content is filtered out from responses.
     * @param bestMatch Request at most one best match across all requested types, alongside the regular per-type
     * results. Read it from [SpotifySearchResult.bestMatch]; each item includes its Spotify content type.
     *
     * @throws IllegalArgumentException if no search types are provided, the offset is outside `0..1000`,
     * the limit is out of range,
     * or episode search uses an app token without a [market].
     */
    @Suppress("DEPRECATION")
    public suspend fun search(
        query: String,
        vararg searchTypes: SearchType,
        filters: List<SearchFilter> = listOf(),
        limit: Int? = null,
        offset: Int? = null,
        market: Market? = null,
        includeExternal: Boolean? = null,
        bestMatch: Boolean = false,
    ): SpotifySearchResult =
        search(
            query,
            *searchTypes,
            filters = filters,
            limit = limit,
            offset = offset,
            market = market,
            includeExternal = includeExternal,
            language = null,
            bestMatch = bestMatch,
        )

    @Deprecated(SEARCH_LANGUAGE_DEPRECATION)
    public suspend fun search(
        query: String,
        vararg searchTypes: SearchType,
        filters: List<SearchFilter> = listOf(),
        limit: Int? = null,
        offset: Int? = null,
        market: Market? = null,
        includeExternal: Boolean? = null,
        language: Language? = null,
        bestMatch: Boolean = false,
    ): SpotifySearchResult {
        require(searchTypes.isNotEmpty()) { "At least one search type must be provided" }
        val jsonString =
            get(
                build(
                    query,
                    market,
                    limit,
                    offset,
                    filters,
                    *searchTypes,
                    includeExternal = includeExternal,
                    language = language,
                    bestMatch = bestMatch,
                ),
            )
        val map = json.decodeFromString(MapSerializer(String.serializer(), JsonObject.serializer()), jsonString)

        return SpotifySearchResult(
            map["albums"]?.toString()?.toNonNullablePagingObject(SimpleAlbum.serializer(), api = api, json = json),
            map["artists"]?.toString()?.toNonNullablePagingObject(Artist.serializer(), api = api, json = json),
            map["playlists"]
                ?.toString()
                ?.toNonNullablePagingObject(SimplePlaylist.serializer(), api = api, json = json),
            map["tracks"]?.toString()?.toNonNullablePagingObject(Track.serializer(), api = api, json = json),
            map["episodes"]
                ?.toString()
                ?.toNullablePagingObject(SimpleEpisode.serializer(), api = api, json = json),
            map["shows"]?.toString()?.toNullablePagingObject(SimpleShow.serializer(), api = api, json = json),
            map["best_match"]?.toString()?.toObject(SpotifySearchBestMatch.serializer(), api, json),
            map["audiobooks"]?.toString()?.toNonNullablePagingObject(SimpleAudiobook.serializer(), api = api, json = json),
        )
    }

    /**
     * Get Spotify Catalog information about playlists that match the keyword string. See [SearchApi.search] for more information
     *
     * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/search/search/)**
     *
     * @param query Search query keywords *without filters*.
     * @param filters Optional list of [SearchFilter] to apply to this search.
     * @param market Provide this parameter if you want to apply [Track Relinking](https://github.com/adamint/spotify-web-api-kotlin#track-relinking)
     * @param limit Results per type. Personal tier: default 5, max 10. Business tier: default 20, max 50. Minimum: 1.
     * @param offset The index of the first item to return. Default: 0. Use with limit to get the next set of items
     *
     * @see [SearchApi.search]
     *
     * @return [PagingObject] of full [Playlist] objects ordered by likelihood of correct match
     * @throws BadRequestException if filters are illegal or query is malformed
     */
    @Suppress("DEPRECATION")
    public suspend fun searchPlaylist(
        query: String,
        filters: List<SearchFilter> = listOf(),
        limit: Int? = null,
        offset: Int? = null,
        market: Market? = null,
    ): PagingObject<SimplePlaylist> = searchPlaylist(query, filters, limit, offset, market, language = null)

    @Deprecated(SEARCH_LANGUAGE_DEPRECATION)
    public suspend fun searchPlaylist(
        query: String,
        filters: List<SearchFilter> = listOf(),
        limit: Int? = null,
        offset: Int? = null,
        market: Market? = null,
        language: Language? = null,
    ): PagingObject<SimplePlaylist> =
        get(build(query, market, limit, offset, filters, SearchType.Playlist, language = language))
            .toNonNullablePagingObject(SimplePlaylist.serializer(), "playlists", api, json)

    /**
     * Get Spotify Catalog information about artists that match the keyword string. See [SearchApi.search] for more information
     *
     * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/search/search/)**
     *
     * @param query Search query keywords *without filters*.
     * @param filters Optional list of [SearchFilter] to apply to this search.
     * @param market Provide this parameter if you want to apply [Track Relinking](https://github.com/adamint/spotify-web-api-kotlin#track-relinking)
     * @param limit Results per type. Personal tier: default 5, max 10. Business tier: default 20, max 50. Minimum: 1.
     * @param offset The index of the first item to return. Default: 0. Use with limit to get the next set of items
     *
     * @see [SearchApi.search]
     *
     * @return [PagingObject] of full [Artist] objects ordered by likelihood of correct match
     *
     * @throws BadRequestException if filters are illegal or query is malformed
     */
    @Suppress("DEPRECATION")
    public suspend fun searchArtist(
        query: String,
        filters: List<SearchFilter> = listOf(),
        limit: Int? = null,
        offset: Int? = null,
        market: Market? = null,
    ): PagingObject<Artist> = searchArtist(query, filters, limit, offset, market, language = null)

    @Deprecated(SEARCH_LANGUAGE_DEPRECATION)
    public suspend fun searchArtist(
        query: String,
        filters: List<SearchFilter> = listOf(),
        limit: Int? = null,
        offset: Int? = null,
        market: Market? = null,
        language: Language? = null,
    ): PagingObject<Artist> =
        get(build(query, market, limit, offset, filters, SearchType.Artist, language = language))
            .toNonNullablePagingObject(Artist.serializer(), "artists", api, json)

    /**
     * Get Spotify Catalog information about albums that match the keyword string. See [SearchApi.search] for more information
     *
     * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/search/search/)**
     *
     * @param query Search query keywords *without filters*.
     * @param filters Optional list of [SearchFilter] to apply to this search.
     * @param market Provide this parameter if you want to apply [Track Relinking](https://github.com/adamint/spotify-web-api-kotlin#track-relinking)
     * @param limit Results per type. Personal tier: default 5, max 10. Business tier: default 20, max 50. Minimum: 1.
     * @param offset The index of the first item to return. Default: 0. Use with limit to get the next set of items
     *
     * @see [SearchApi.search]
     *
     * @return [PagingObject] of non-full [SimpleAlbum] objects ordered by likelihood of correct match
     *
     * @throws BadRequestException if filters are illegal or query is malformed
     */
    @Suppress("DEPRECATION")
    public suspend fun searchAlbum(
        query: String,
        filters: List<SearchFilter> = listOf(),
        limit: Int? = null,
        offset: Int? = null,
        market: Market? = null,
    ): PagingObject<SimpleAlbum> = searchAlbum(query, filters, limit, offset, market, language = null)

    @Deprecated(SEARCH_LANGUAGE_DEPRECATION)
    public suspend fun searchAlbum(
        query: String,
        filters: List<SearchFilter> = listOf(),
        limit: Int? = null,
        offset: Int? = null,
        market: Market? = null,
        language: Language? = null,
    ): PagingObject<SimpleAlbum> =
        get(build(query, market, limit, offset, filters, SearchType.Album, language = language))
            .toNonNullablePagingObject(SimpleAlbum.serializer(), "albums", api, json)

    /**
     * Get Spotify Catalog information about tracks that match the keyword string. See [SearchApi.search] for more information
     *
     * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/search/search/)**
     *
     * @param query Search query keywords *without filters*.
     * @param filters Optional list of [SearchFilter] to apply to this search.
     * @param market Provide this parameter if you want to apply [Track Relinking](https://github.com/adamint/spotify-web-api-kotlin#track-relinking)
     * @param limit Results per type. Personal tier: default 5, max 10. Business tier: default 20, max 50. Minimum: 1.
     * @param offset The index of the first item to return. Default: 0. Use with limit to get the next set of items
     *
     * @see [SearchApi.search]
     *
     * @return [PagingObject] of non-full [SimpleTrack] objects ordered by likelihood of correct match
     *
     * @throws BadRequestException if filters are illegal or query is malformed
     */
    @Suppress("DEPRECATION")
    public suspend fun searchTrack(
        query: String,
        filters: List<SearchFilter> = listOf(),
        limit: Int? = null,
        offset: Int? = null,
        market: Market? = null,
    ): PagingObject<Track> = searchTrack(query, filters, limit, offset, market, language = null)

    @Deprecated(SEARCH_LANGUAGE_DEPRECATION)
    public suspend fun searchTrack(
        query: String,
        filters: List<SearchFilter> = listOf(),
        limit: Int? = null,
        offset: Int? = null,
        market: Market? = null,
        language: Language? = null,
    ): PagingObject<Track> =
        get(build(query, market, limit, offset, filters, SearchType.Track, language = language))
            .toNonNullablePagingObject(Track.serializer(), "tracks", api, json)

    /**
     * Get Spotify Catalog information about shows that match the keyword string. See [SearchApi.search] for more information
     *
     * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/search/search/)**
     *
     * @param query Search query keywords *without filters*.
     * @param filters Optional list of [SearchFilter] to apply to this search.
     * @param market Provide this parameter if you want to apply [Track Relinking](https://github.com/adamint/spotify-web-api-kotlin#track-relinking)
     * @param limit Results per type. Personal tier: default 5, max 10. Business tier: default 20, max 50. Minimum: 1.
     * @param offset The index of the first item to return. Default: 0. Use with limit to get the next set of items
     *
     * @see [SearchApi.search]
     *
     * @return [PagingObject] of non-full [SimpleShow] objects ordered by likelihood of correct match
     *
     * @throws BadRequestException if filters are illegal or query is malformed
     */
    @Suppress("DEPRECATION")
    public suspend fun searchShow(
        query: String,
        filters: List<SearchFilter> = listOf(),
        limit: Int? = null,
        offset: Int? = null,
        market: Market? = null,
    ): PagingObject<SimpleShow> = searchShow(query, filters, limit, offset, market, language = null)

    @Deprecated(SEARCH_LANGUAGE_DEPRECATION)
    public suspend fun searchShow(
        query: String,
        filters: List<SearchFilter> = listOf(),
        limit: Int? = null,
        offset: Int? = null,
        market: Market? = null,
        language: Language? = null,
    ): PagingObject<SimpleShow> =
        get(build(query, market, limit, offset, filters, SearchType.Show, language = language))
            .toNonNullablePagingObject(SimpleShow.serializer(), "shows", api, json)

    /**
     * Get Spotify Catalog information about episodes that match the keyword string. See [SearchApi.search] for more information
     *
     * With a user token, omit the market to use the user's account country.
     *
     * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/search/search/)**
     *
     * @param query Search query keywords *without filters*.
     * @param filters Optional list of [SearchFilter] to apply to this search.
     * @param market Provide this parameter if you want to apply [Track Relinking](https://github.com/adamint/spotify-web-api-kotlin#track-relinking)
     * @param limit Results per type. Personal tier: default 5, max 10. Business tier: default 20, max 50. Minimum: 1.
     * @param offset The index of the first item to return. Default: 0. Use with limit to get the next set of items
     *
     * @see [SearchApi.search]
     *
     * @return [PagingObject] of non-full [SimpleEpisode] objects ordered by likelihood of correct match
     *
     * @throws BadRequestException if filters are illegal or query is malformed
     */
    public suspend fun searchEpisode(
        query: String,
        filters: List<SearchFilter> = listOf(),
        limit: Int? = null,
        offset: Int? = null,
        market: Market? = null,
    ): PagingObject<SimpleEpisode> =
        get(build(query, market, limit, offset, filters, SearchType.Episode))
            .toNonNullablePagingObject(SimpleEpisode.serializer(), "episodes", api, json)

    @Deprecated(SEARCH_LANGUAGE_DEPRECATION)
    @Suppress("UNUSED_PARAMETER")
    public suspend fun searchEpisode(
        query: String,
        filters: List<SearchFilter> = listOf(),
        limit: Int? = null,
        offset: Int? = null,
        market: Market?,
        language: Language? = null,
    ): PagingObject<SimpleEpisode> = searchEpisode(query, filters, limit, offset, market)

    /**
     * Search the audiobook catalog. See [search] for query syntax and access-tier limits.
     *
     * @param limit Results per type. Personal tier: default 5, max 10. Business tier: default 20, max 50. Minimum: 1.
     *
     * [Spotify API reference](https://developer.spotify.com/personal/documentation/web-api/reference/search)
     */
    @Suppress("DEPRECATION")
    public suspend fun searchAudiobook(
        query: String,
        filters: List<SearchFilter> = listOf(),
        limit: Int? = null,
        offset: Int? = null,
        market: Market? = null,
    ): PagingObject<SimpleAudiobook> = searchAudiobook(query, filters, limit, offset, market, language = null)

    @Deprecated(SEARCH_LANGUAGE_DEPRECATION)
    public suspend fun searchAudiobook(
        query: String,
        filters: List<SearchFilter> = listOf(),
        limit: Int? = null,
        offset: Int? = null,
        market: Market? = null,
        language: Language? = null,
    ): PagingObject<SimpleAudiobook> =
        get(build(query, market, limit, offset, filters, SearchType.Audiobook, language = language))
            .toNonNullablePagingObject(SimpleAudiobook.serializer(), "audiobooks", api, json)

    /**
     * Get Spotify Catalog information about any searchable type that match the keyword string. See [SearchApi.search] for more information
     *
     * **[Api Reference](https://developer.spotify.com/documentation/web-api/reference/search/search/)**
     *
     * @param query Search query keywords *without filters*.
     * @param filters Optional list of [SearchFilter] to apply to this search.
     * @param market Provide this parameter if you want to apply [Track Relinking](https://github.com/adamint/spotify-web-api-kotlin#track-relinking)
     * @param limit Results per type. Personal tier: default 5, max 10. Business tier: default 20, max 50. Minimum: 1.
     * @param offset The index of the first item to return. Default: 0. Use with limit to get the next set of items
     *
     * @see [SearchApi.search]
     *
     * @throws BadRequestException if filters are illegal or query is malformed
     */
    public suspend fun searchAllTypes(
        query: String,
        filters: List<SearchFilter> = listOf(),
        limit: Int? = null,
        offset: Int? = null,
        market: Market? = null,
        bestMatch: Boolean = false,
    ): SpotifySearchResult =
        search(
            query,
            *SearchType.entries.toTypedArray(),
            filters = filters,
            limit = limit,
            offset = offset,
            market = market,
            bestMatch = bestMatch,
        )

    @Deprecated(SEARCH_LANGUAGE_DEPRECATION)
    @Suppress("UNUSED_PARAMETER")
    public suspend fun searchAllTypes(
        query: String,
        filters: List<SearchFilter> = listOf(),
        limit: Int? = null,
        offset: Int? = null,
        market: Market?,
        language: Language? = null,
        bestMatch: Boolean = false,
    ): SpotifySearchResult = searchAllTypes(query, filters, limit, offset, market, bestMatch)

    @Suppress("UNUSED_PARAMETER")
    protected fun build(
        query: String,
        market: Market?,
        limit: Int?,
        offset: Int?,
        filters: List<SearchFilter> = listOf(),
        vararg types: SearchType,
        includeExternal: Boolean? = null,
        language: Language? = null,
        bestMatch: Boolean = false,
    ): String {
        require(limit == null || limit in 1..50) { "Limit must be between 1 and 50. Provided $limit" }
        require(offset == null || offset in 0..1000) { "Search offset must be between 0 and 1000." }
        require(SearchType.Episode !in types || market != null || api is SpotifyClientApi) {
            "Market must be provided when searching for episodes without a user token."
        }

        val filterString =
            filters.joinToString(" ") { filter ->
                when (filter.filterType) {
                    SearchFilterType.New, SearchFilterType.Hipster -> filter.filterType.id
                    else -> "${filter.filterType.id}:${filter.filterValue}"
                }
            }
        val queryString = if (filterString.isEmpty()) query else "$query $filterString"

        return endpointBuilder("/search")
            .with("q", queryString.encodeUrl())
            .with("type", types.joinToString(",") { it.id })
            .with("market", market?.getSpotifyId())
            .with("limit", limit)
            .with("offset", offset)
            .with("include_external", if (includeExternal == true) "audio" else null)
            .with("best_match", if (bestMatch) true else null)
            .toString()
    }
}
