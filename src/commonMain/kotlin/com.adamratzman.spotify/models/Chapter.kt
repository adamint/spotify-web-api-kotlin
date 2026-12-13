// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.models

import com.adamratzman.spotify.utils.Market
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * An audiobook chapter in a chapter or show-items page. Spotify supplies [resumePoint] only for a user
 * token with the `user-read-playback-position` scope. The show-items endpoint may omit [chapterNumber].
 */
@Serializable
public data class SimpleChapter(
    @SerialName("available_markets") private val availableMarketsString: List<String> = emptyList(),
    @SerialName("chapter_number") val chapterNumber: Int? = null,
    val description: String? = null,
    @SerialName("html_description") val htmlDescription: String? = null,
    @SerialName("duration_ms") val durationMs: Int,
    val explicit: Boolean,
    @SerialName("external_urls") override val externalUrlsString: Map<String, String>,
    override val href: String,
    override val id: String,
    val images: List<SpotifyImage>,
    @SerialName("is_externally_hosted") val isExternallyHosted: Boolean? = null,
    @SerialName("is_playable") val isPlayable: Boolean,
    val languages: List<String>,
    val name: String,
    @SerialName("release_date") private val releaseDateString: String? = null,
    @SerialName("release_date_precision") val releaseDatePrecisionString: String? = null,
    @SerialName("resume_point") val resumePoint: ResumePoint? = null,
    val restrictions: Restrictions? = null,
    override val type: String,
    override val uri: ChapterUri,
) : CoreObject(),
    ShowItem {
    /** Empty when Spotify omits the field, for example when filtering by market. */
    val availableMarkets: List<Market> get() = availableMarketsString.map { Market.valueOf(it) }
    val releaseDate: ReleaseDate? get() = releaseDateString?.let(::getReleaseDate)

    override fun getMembersThatNeedApiInstantiation(): List<NeedsApi?> = listOf(this)
}

/** Full chapter metadata, including a simplified copy of its parent [audiobook]. */
@Serializable
public data class Chapter(
    @SerialName("available_markets") private val availableMarketsString: List<String> = emptyList(),
    @SerialName("chapter_number") val chapterNumber: Int,
    val description: String? = null,
    @SerialName("html_description") val htmlDescription: String? = null,
    @SerialName("duration_ms") val durationMs: Int,
    val explicit: Boolean,
    @SerialName("external_urls") override val externalUrlsString: Map<String, String>,
    override val href: String,
    override val id: String,
    val images: List<SpotifyImage>,
    @SerialName("is_playable") val isPlayable: Boolean,
    val languages: List<String>,
    val name: String,
    @SerialName("release_date") private val releaseDateString: String? = null,
    @SerialName("release_date_precision") val releaseDatePrecisionString: String? = null,
    @SerialName("resume_point") val resumePoint: ResumePoint? = null,
    val restrictions: Restrictions? = null,
    val type: String,
    override val uri: ChapterUri,
    val audiobook: SimpleAudiobook,
) : CoreObject() {
    /** Empty when Spotify omits the field, for example when filtering by market. */
    val availableMarkets: List<Market> get() = availableMarketsString.map { Market.valueOf(it) }
    val releaseDate: ReleaseDate? get() = releaseDateString?.let(::getReleaseDate)

    override fun getMembersThatNeedApiInstantiation(): List<NeedsApi?> = listOf(audiobook, this)
}

@Serializable
internal data class ChapterList(
    val chapters: List<Chapter?>,
) : NeedsApi() {
    override fun getMembersThatNeedApiInstantiation(): List<NeedsApi?> =
        chapters.filterNotNull().flatMap(Chapter::getMembersThatNeedApiInstantiation)
}
