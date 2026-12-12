/* Spotify Web API, Kotlin Wrapper; MIT License, 2017-2022; Original author: Adam Ratzman */
package com.adamratzman.spotify.models

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Available filters that Spotify allows in search, in addition to filtering by object type.
 */
public enum class SearchFilterType(public val id: String) {
    Album("album"),
    Artist("artist"),
    Track("track"),
    Year("year"),
    Upc("upc"),
    Hipster("tag:hipster"),
    New("tag:new"),
    Isrc("isrc"),
    Genre("genre")
}

/**
 * A filter of type [SearchFilterType]. Should be unique by type.
 *
 * @param filterValue A string to match, or in the case of [SearchFilterType.Year] can be a range of years in the form
 * A-B. Example: 2000-2010
 */
public data class SearchFilter(val filterType: SearchFilterType, val filterValue: String)

@Serializable
public data class SpotifySearchResult(
    val albums: PagingObject<SimpleAlbum>? = null,
    val artists: PagingObject<Artist>? = null,
    val playlists: PagingObject<SimplePlaylist>? = null,
    val tracks: PagingObject<Track>? = null,
    val episodes: NullablePagingObject<SimpleEpisode>? = null,
    val shows: NullablePagingObject<SimpleShow>? = null,
    @SerialName("best_match") val bestMatch: SpotifySearchBestMatch? = null,
    val audiobooks: PagingObject<SimpleAudiobook>? = null
) {
    public constructor(
        albums: PagingObject<SimpleAlbum>?,
        artists: PagingObject<Artist>?,
        playlists: PagingObject<SimplePlaylist>?,
        tracks: PagingObject<Track>?,
        episodes: NullablePagingObject<SimpleEpisode>?,
        shows: NullablePagingObject<SimpleShow>?,
        bestMatch: SpotifySearchBestMatch?
    ) : this(albums, artists, playlists, tracks, episodes, shows, bestMatch, null)

    public fun copy(
        albums: PagingObject<SimpleAlbum>?,
        artists: PagingObject<Artist>?,
        playlists: PagingObject<SimplePlaylist>?,
        tracks: PagingObject<Track>?,
        episodes: NullablePagingObject<SimpleEpisode>?,
        shows: NullablePagingObject<SimpleShow>?,
        bestMatch: SpotifySearchBestMatch?
    ): SpotifySearchResult = copy(albums, artists, playlists, tracks, episodes, shows, bestMatch, audiobooks)
}

@Serializable
public data class SpotifySearchBestMatch(
    val items: List<SpotifySearchBestMatchItem> = emptyList()
)

@Serializable(with = SpotifySearchBestMatchItemSerializer::class)
public data class SpotifySearchBestMatchItem(
    val type: String,
    val id: String? = null,
    val uri: String? = null,
    val raw: JsonObject
)

public object SpotifySearchBestMatchItemSerializer : KSerializer<SpotifySearchBestMatchItem> {
    override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

    override fun deserialize(decoder: Decoder): SpotifySearchBestMatchItem {
        val raw = (decoder as JsonDecoder).decodeJsonElement().jsonObject
        return SpotifySearchBestMatchItem(
            type = raw["type"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            id = raw["id"]?.jsonPrimitive?.contentOrNull,
            uri = raw["uri"]?.jsonPrimitive?.contentOrNull,
            raw = raw
        )
    }

    override fun serialize(encoder: Encoder, value: SpotifySearchBestMatchItem) {
        (encoder as JsonEncoder).encodeJsonElement(value.raw)
    }
}
