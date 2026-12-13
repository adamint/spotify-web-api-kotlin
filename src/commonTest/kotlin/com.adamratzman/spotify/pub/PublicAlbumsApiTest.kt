// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.pub

import com.adamratzman.spotify.AbstractTest
import com.adamratzman.spotify.GenericSpotifyApi
import com.adamratzman.spotify.SpotifyException
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import com.adamratzman.spotify.utils.Market
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PublicAlbumsApiTest : AbstractTest<GenericSpotifyApi>() {
    @Test
    fun testGetAlbums(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi(::testGetAlbums.name)

            assertNull(api.albums.getAlbum("asdf", Market.FR))
            assertNull(api.albums.getAlbum("asdf"))
            assertNotNull(api.albums.getAlbum("1f1C1CjidKcWQyiIYcMvP2"))
            assertNotNull(api.albums.getAlbum("1f1C1CjidKcWQyiIYcMvP2", Market.US))

            assertFailsWith<SpotifyException.BadRequestException> { api.albums.getAlbums(market = Market.US) }
            assertFailsWith<SpotifyException.BadRequestException> { api.albums.getAlbums() }
            val albumIds = listOf("1f1C1CjidKcWQyiIYcMvP2", "29ct57rVIi3MIFyKJYUWrZ")
            for (market in listOf(Market.US, null)) {
                assertEquals(
                    400,
                    assertFailsWith<SpotifyException.BadRequestException> {
                        api.albums.getAlbums(albumIds.first(), "abc", market = market)
                    }.statusCode,
                )
                assertEquals(albumIds, api.albums.getAlbums(*albumIds.toTypedArray(), market = market).map { it?.id })
            }
        }

    @Test
    fun testGetAlbumsTracks(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi(::testGetAlbumsTracks.name)

            assertFailsWith<SpotifyException.BadRequestException> { api.albums.getAlbumTracks("no") }

            assertTrue(
                api.albums
                    .getAlbumTracks("29ct57rVIi3MIFyKJYUWrZ", 4, 3, Market.US)
                    .items
                    .isNotEmpty(),
            )
            assertTrue(
                api.albums
                    .getAlbumTracks("29ct57rVIi3MIFyKJYUWrZ", 4, 3)
                    .items
                    .isNotEmpty(),
            )
            assertFalse(
                api.albums
                    .getAlbumTracks("29ct57rVIi3MIFyKJYUWrZ", 4, 3, Market.US)
                    .items[0]
                    .isRelinked(),
            )
        }

    @Test
    fun testConvertSimpleAlbumToAlbum(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi(::testConvertSimpleAlbumToAlbum.name)

            val simpleAlbum = api.tracks.getTrack("53BHUFdQphHiZUUG3nx9zn")!!.album
            assertEquals(simpleAlbum.id, simpleAlbum.toFullAlbum()?.id)
        }
}
