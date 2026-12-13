// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.pub

import com.adamratzman.spotify.models.Album
import com.adamratzman.spotify.models.Artist
import com.adamratzman.spotify.models.Audiobook
import com.adamratzman.spotify.models.Chapter
import com.adamratzman.spotify.models.PagingObject
import com.adamratzman.spotify.models.Playlist
import com.adamratzman.spotify.models.PlaylistTrack
import com.adamratzman.spotify.models.Show
import com.adamratzman.spotify.models.SimpleAlbum
import com.adamratzman.spotify.models.SimpleAudiobook
import com.adamratzman.spotify.models.SimpleChapter
import com.adamratzman.spotify.models.SimplePlaylist
import com.adamratzman.spotify.models.SimpleShow
import com.adamratzman.spotify.models.SimpleTrack
import com.adamratzman.spotify.models.SpotifyPublicUser
import com.adamratzman.spotify.models.SpotifyUserInformation
import com.adamratzman.spotify.models.Track
import com.adamratzman.spotify.models.serialization.nonstrictJson
import kotlinx.serialization.decodeFromString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CatalogModelsApiOfflineTest {
    @Test
    fun albumsDeserializeWithoutRemovedFields() {
        assertTrue(nonstrictJson.decodeFromString<Album>(album).availableMarkets.isEmpty())
        val simple = nonstrictJson.decodeFromString<SimpleAlbum>(album)
        assertTrue(simple.availableMarkets.isEmpty())
        assertNull(simple.albumGroup)
    }

    @Test
    fun artistDeserializesWithoutFollowersOrPopularity() {
        val artist =
            nonstrictJson.decodeFromString<Artist>(
                """{${core("artist")},"genres":[]}""",
            )
        assertEquals("id", artist.id)
    }

    @Test
    fun audiobooksDeserializeWithoutMarketsOrPublisher() {
        val simple = nonstrictJson.decodeFromString<SimpleAudiobook>(audiobook(count = "2"))
        val full = nonstrictJson.decodeFromString<Audiobook>(audiobook(count = "2", extra = ""","chapters":$page"""))
        assertTrue(simple.availableMarkets.isEmpty())
        assertTrue(full.availableMarkets.isEmpty())
        assertNull(simple.publisher)
        assertNull(full.publisher)
    }

    @Test
    fun audiobookSearchAcceptsShowUriAndUnknownChapterCount() {
        val books =
            nonstrictJson.decodeFromString<PagingObject<SimpleAudiobook>>(
                """{"href":"test","limit":1,"offset":0,"items":[${audiobook("show", "null")}]}""",
            )
        val book = books.items.single()
        assertEquals("spotify:audiobook:id", book.uri.uri)
        assertNull(book.totalChapters)
    }

    @Test
    fun fullAudiobookAcceptsShowUriAndUnknownChapterCount() {
        val book =
            nonstrictJson.decodeFromString<Audiobook>(
                audiobook("show", "null", ""","chapters":$page"""),
            )
        assertEquals("spotify:audiobook:id", book.uri.uri)
        assertNull(book.totalChapters)
    }

    @Test
    fun chaptersDeserializeWithoutMarkets() {
        val fields = """${core("chapter", "episode")},"chapter_number":1,"duration_ms":5,"explicit":false,
            "images":[],"is_playable":true,"languages":[]"""
        assertTrue(nonstrictJson.decodeFromString<SimpleChapter>("""{$fields}""").availableMarkets.isEmpty())
        val full = nonstrictJson.decodeFromString<Chapter>("""{$fields,"audiobook":${audiobook(count = "2")}}""")
        assertTrue(full.availableMarkets.isEmpty())
    }

    @Test
    fun showsDeserializeWithoutMarketsOrPublisher() {
        val fields = """${core("show")},"copyrights":[],"explicit":false,"images":[],"languages":[],"media_type":"audio""""
        val simple = nonstrictJson.decodeFromString<SimpleShow>("""{$fields}""")
        val full = nonstrictJson.decodeFromString<Show>("""{$fields,"episodes":$page}""")
        assertTrue(simple.availableMarkets.isEmpty())
        assertTrue(full.availableMarkets.isEmpty())
        assertNull(simple.publisher)
        assertNull(full.publisher)
    }

    @Test
    fun tracksDeserializeWithoutMarketsLinkedFromOrPopularity() {
        val simple = nonstrictJson.decodeFromString<SimpleTrack>("""{$trackFields}""")
        val full = nonstrictJson.decodeFromString<Track>(track)
        assertTrue(simple.availableMarkets.isEmpty())
        assertTrue(full.availableMarkets.isEmpty())
        assertNull(simple.linkedTrack)
        assertNull(full.linkedTrack)
    }

    @Test
    fun usersDeserializeWithoutRemovedFields() {
        val payload = """{${core("user")}}"""
        assertEquals("id", nonstrictJson.decodeFromString<SpotifyPublicUser>(payload).id)
        val profile = nonstrictJson.decodeFromString<SpotifyUserInformation>(payload)
        assertEquals("id", profile.id)
        assertNull(profile.country)
        assertNull(profile.email)
        assertNull(profile.explicitContentSettings)
        assertNull(profile.product)
    }

    @Test
    fun playlistsDeserializeBothItemFieldNames() {
        for ((collectionKey, itemKey) in listOf("items" to "item", "tracks" to "track")) {
            val fields = """${core("playlist")},"collaborative":false,"snapshot_id":"test","owner":{${core("user")}}"""
            val simple =
                nonstrictJson.decodeFromString<SimplePlaylist>(
                    """{$fields,"$collectionKey":{"href":"test","total":1}}""",
                )
            assertEquals(1, simple.items.total)
            val full =
                nonstrictJson.decodeFromString<Playlist>(
                    """{$fields,"followers":{"total":0},"$collectionKey":{
                    "href":"test","limit":1,"offset":0,"items":[{"$itemKey":$track}]
                }}""",
                )
            assertEquals(
                "id",
                assertIs<Track>(
                    full.items
                        ?.items
                        ?.single()
                        ?.item,
                ).id,
            )
        }
    }

    @Test
    fun playlistPreservesThePositionOfAnUnavailablePlayable() {
        val page =
            nonstrictJson.decodeFromString<PagingObject<PlaylistTrack>>(
                """{"href":"test","limit":2,"offset":0,"items":[
                {"item":{"id":null,"uri":null,"duration_ms":null}},{"item":$track}
            ]}""",
            )
        assertEquals(2, page.items.size)
        assertNull(page.items[0].item)
        assertEquals("id", page.items[1].item?.id)
    }

    private fun core(
        type: String,
        scheme: String = type,
    ): String = """"external_urls":{},"href":"test","id":"id","name":"Test","type":"$type","uri":"spotify:$scheme:id""""

    private fun audiobook(
        scheme: String = "audiobook",
        count: String,
        extra: String = "",
    ): String =
        """{${core("audiobook", scheme)},"authors":[],"copyrights":[],"explicit":false,"images":[],
            "languages":[],"media_type":"audio","narrators":[],"total_chapters":$count$extra}"""

    private val page = """{"href":"test","items":[],"limit":1,"offset":0}"""
    private val album = """{${core("album")},"album_type":"album","artists":[],"copyrights":[],"genres":[],
        "release_date":"2026","release_date_precision":"year","tracks":$page,"total_tracks":0}"""
    private val trackFields = """${core("track")},"artists":[],"disc_number":1,"duration_ms":5,"explicit":false,"track_number":1"""
    private val track = """{$trackFields,"album":$album}"""
}
