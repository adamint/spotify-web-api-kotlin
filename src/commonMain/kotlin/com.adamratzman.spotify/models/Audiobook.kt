// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.models

import com.adamratzman.spotify.utils.Market
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** An author or narrator credited on an audiobook. */
@Serializable
public data class AudiobookContributor(
    val name: String,
)

/** Audiobook metadata returned by search, the user's library, and chapter details. */
@Serializable
public data class SimpleAudiobook(
    val authors: List<AudiobookContributor>,
    @SerialName("available_markets") private val availableMarketsString: List<String> = emptyList(),
    val copyrights: List<SpotifyCopyright>,
    val description: String? = null,
    @SerialName("html_description") val htmlDescription: String? = null,
    val edition: String? = null,
    val explicit: Boolean,
    @SerialName("external_urls") override val externalUrlsString: Map<String, String>,
    override val href: String,
    override val id: String,
    val images: List<SpotifyImage>,
    val languages: List<String>,
    @SerialName("media_type") val mediaType: String,
    val name: String,
    val narrators: List<AudiobookContributor>,
    val publisher: String? = null,
    @SerialName("total_chapters") val totalChapters: Int? = null,
    val type: String,
    override val uri: AudiobookUri,
) : CoreObject() {
    /** Empty when Spotify omits the field, for example when filtering by market. */
    val availableMarkets: List<Market> get() = availableMarketsString.map { Market.valueOf(it) }

    override fun getMembersThatNeedApiInstantiation(): List<NeedsApi?> = listOf(this)
}

/** An audiobook with an offset-based page of its chapters. */
@Serializable
public data class Audiobook(
    val authors: List<AudiobookContributor>,
    @SerialName("available_markets") private val availableMarketsString: List<String> = emptyList(),
    val copyrights: List<SpotifyCopyright>,
    val description: String? = null,
    @SerialName("html_description") val htmlDescription: String? = null,
    val edition: String? = null,
    val explicit: Boolean,
    @SerialName("external_urls") override val externalUrlsString: Map<String, String>,
    override val href: String,
    override val id: String,
    val images: List<SpotifyImage>,
    val languages: List<String>,
    @SerialName("media_type") val mediaType: String,
    val name: String,
    val narrators: List<AudiobookContributor>,
    val publisher: String? = null,
    @SerialName("total_chapters") val totalChapters: Int? = null,
    val type: String,
    override val uri: AudiobookUri,
    val chapters: PagingObject<SimpleChapter>,
) : CoreObject() {
    /** Empty when Spotify omits the field, for example when filtering by market. */
    val availableMarkets: List<Market> get() = availableMarketsString.map { Market.valueOf(it) }

    override fun getMembersThatNeedApiInstantiation(): List<NeedsApi?> = listOf(this)
}

@Serializable
internal data class AudiobookList(
    val audiobooks: List<Audiobook?>,
) : NeedsApi() {
    override fun getMembersThatNeedApiInstantiation(): List<NeedsApi?> = audiobooks
}
