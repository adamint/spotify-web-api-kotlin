// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.pub

import com.adamratzman.spotify.models.Album
import com.adamratzman.spotify.models.Artist
import com.adamratzman.spotify.models.CurrentlyPlayingContext
import com.adamratzman.spotify.models.Device
import com.adamratzman.spotify.models.DisallowablePlaybackAction
import com.adamratzman.spotify.models.Episode
import com.adamratzman.spotify.models.LocalTrack
import com.adamratzman.spotify.models.PlaybackAction
import com.adamratzman.spotify.models.PlaybackActions
import com.adamratzman.spotify.models.Show
import com.adamratzman.spotify.models.SimpleEpisode
import com.adamratzman.spotify.models.SimpleShow
import com.adamratzman.spotify.models.SpotifyUserInformation
import com.adamratzman.spotify.models.serialization.nonstrictJson
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PersonalModelsApiOfflineTest {
    @Test
    fun artistWithoutGenresDefaultsToEmpty() {
        assertTrue(nonstrictJson.decodeFromString<Artist>("""{${core("artist")}}""").genres.isEmpty())
    }

    @Test
    fun albumWithoutGenresDefaultsToEmptyAndCanOmitLabel() {
        val fields = """${core("album")},"album_type":"album","artists":[],"copyrights":[],
            "release_date":"2026","release_date_precision":"year","tracks":$page,"total_tracks":0"""
        val album = nonstrictJson.decodeFromString<Album>("""{$fields}""")
        assertTrue(album.genres.isEmpty())
        assertNull(album.label)
        val restored =
            nonstrictJson.decodeFromString<Album>(
                """{$fields,"label":"Test label","available_markets":["US"]}""",
            )
        assertEquals("Test label", restored.label)
        assertEquals(listOf("US"), restored.availableMarkets.map { it.name })
    }

    @Test
    fun privateUserKeepsTheAccountLinkingIdentifier() {
        val user = roundTrip<SpotifyUserInformation>("""{${core("user")},"account_id":"account"}""")
        assertEquals(JsonPrimitive("account"), user["account_id"])
        assertEquals(JsonPrimitive("id"), user["id"])
    }

    @Test
    fun deviceMayNotHaveAnAdjustableVolume() {
        val device = """{"is_active":true,"is_private_session":false,"is_restricted":false,
            "name":"Speaker","type":"speaker","volume_percent":null,"supports_volume":false}"""
        assertNull(nonstrictJson.decodeFromString<Device>(device).volumePercent)
        assertEquals(JsonPrimitive(false), roundTrip<Device>(device)["supports_volume"])
        assertNull(nonstrictJson.decodeFromString<Device>(device.replace(""","volume_percent":null""", "")).volumePercent)
    }

    @Test
    fun playbackStateKeepsSmartShufflePlayingTypeAndActions() {
        val state =
            roundTrip<CurrentlyPlayingContext>(
                """{"timestamp":1,"is_playing":true,"shuffle_state":true,"repeat_state":"off",
            "smart_shuffle":true,"currently_playing_type":"episode","actions":{"disallows":{"pausing":true}},
            "device":{"is_active":true,"is_private_session":false,"is_restricted":false,
            "name":"Speaker","type":"speaker","volume_percent":30}}""",
            )
        assertEquals(JsonPrimitive(true), state["smart_shuffle"])
        assertEquals(JsonPrimitive("episode"), state["currently_playing_type"])
        assertEquals(
            JsonPrimitive(true),
            state["actions"]
                ?.jsonObject
                ?.get("disallows")
                ?.jsonObject
                ?.get("pausing"),
        )
    }

    @Test
    fun playbackActionsKeepUnknownKeysWithoutBreakingTheTypedActions() {
        val actions =
            nonstrictJson.decodeFromString<PlaybackActions>(
                """{"disallows":{"pausing":true,"future_action":false}}""",
            )
        assertEquals(false, actions.disallowsString["future_action"])
        assertEquals(listOf(DisallowablePlaybackAction(PlaybackAction.Pausing, true)), actions.disallows)
        assertTrue(nonstrictJson.decodeFromString<PlaybackActions>("{}").disallows.isEmpty())
    }

    @Test
    fun episodeModelsKeepHtmlDescriptionAndRestrictions() {
        val fields = """${core("episode")},"duration_ms":1,"explicit":false,"is_externally_hosted":false,
            "is_playable":true,"languages":[],"html_description":"<p>Episode</p>","restrictions":{"reason":"market"}"""
        val simple = roundTrip<SimpleEpisode>("""{$fields}""")
        val episode = roundTrip<Episode>("""{$fields,"show":{$show}}""")
        for (value in listOf(simple, episode)) {
            assertEquals(JsonPrimitive("<p>Episode</p>"), value["html_description"])
            assertEquals(JsonPrimitive("market"), value["restrictions"]?.jsonObject?.get("reason"))
        }
    }

    @Test
    fun showModelsKeepHtmlDescriptionAndTotalEpisodes() {
        val fields = """$show,"html_description":"<p>Show</p>","total_episodes":17"""
        val simple = roundTrip<SimpleShow>("""{$fields}""")
        val full = roundTrip<Show>("""{$fields,"episodes":$page}""")
        for (value in listOf(simple, full)) {
            assertEquals(JsonPrimitive("<p>Show</p>"), value["html_description"])
            assertEquals(JsonPrimitive(17), value["total_episodes"])
        }
    }

    @Test
    fun localTrackAndItsAlbumAndArtistCanOmitTheirNames() {
        val local =
            nonstrictJson.decodeFromString<LocalTrack>(
                """{"album":{"type":"album","name":null},"artists":[{"type":"artist"}],
            "name":null,"type":"track","uri":"spotify:local:Artist:Album:Title:123"}""",
            )
        assertNull(local.name)
        assertNull(local.album.name)
        assertNull(local.artists.single().name)
    }

    @Test
    fun localTrackDiscNumberIsAnInteger() {
        val payload = """{"album":{"type":"album","name":"Album"},"artists":[],"name":"Title",
            "disc_number":2,"type":"track","uri":"spotify:local:Artist:Album:Title:123"}"""
        assertEquals(JsonPrimitive(2), roundTrip<LocalTrack>(payload)["disc_number"])
        assertEquals(JsonPrimitive(2), roundTrip<LocalTrack>(payload.replace(":2", """:"2""""))["disc_number"])
    }

    private inline fun <reified T> roundTrip(body: String) =
        nonstrictJson.encodeToJsonElement(nonstrictJson.decodeFromString<T>(body)).jsonObject

    private fun core(type: String) = """"external_urls":{},"href":"test","id":"id","name":"Name","type":"$type","uri":"spotify:$type:id""""

    private val page = """{"href":"test","items":[],"limit":1,"offset":0}"""
    private val show = """${core("show")},"copyrights":[],"explicit":false,"images":[],"languages":[],"media_type":"audio""""
}
