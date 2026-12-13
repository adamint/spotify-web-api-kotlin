// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.pub

import com.adamratzman.spotify.AbstractTest
import com.adamratzman.spotify.GenericSpotifyApi
import com.adamratzman.spotify.SpotifyException
import com.adamratzman.spotify.endpoints.pub.ArtistApi
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import com.adamratzman.spotify.utils.Market
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PublicArtistsApiTest : AbstractTest<GenericSpotifyApi>() {
    @Test
    fun testGetArtists(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi(::testGetArtists.name)

            assertNull(api.artists.getArtist("adkjlasdf"))
            assertNotNull(api.artists.getArtist("66CXWjxzNUsdJxJ2JdwvnR"))
            assertFailsWith<SpotifyException.BadRequestException> { api.artists.getArtists() }
            assertEquals(
                listOf(true, true),
                api.artists
                    .getArtists("66CXWjxzNUsdJxJ2JdwvnR", "7wjeXCtRND2ZdKfMJFu6JC")
                    .map { it != null },
            )

            try {
                assertEquals(
                    listOf(false, true),
                    api.artists
                        .getArtists("dskjafjkajksdf", "0szWPxzzE8DVEfXFRCLBUb")
                        .map { it != null },
                )
            } catch (ignored: Exception) {
                // can throw BadRequestException on client api
            }
        }

    @Test
    fun testGetArtistAlbums(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi(::testGetArtistAlbums.name)

            assertFailsWith<SpotifyException.BadRequestException> { api.artists.getArtistAlbums("asfasdf") }
            val artistId = "7wjeXCtRND2ZdKfMJFu6JC"
            val albums =
                api.artists.getArtistAlbums(
                    artistId,
                    10,
                    market = Market.FR,
                    include = arrayOf(ArtistApi.AlbumInclusionStrategy.Album),
                )
            assertTrue(albums.items.isNotEmpty())
            assertTrue(albums.items.any { album -> album.artists.any { it.id == artistId } })
        }

    @Test
    fun testGetRelatedArtists(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi(::testGetRelatedArtists.name)

            assertFailsWith<SpotifyException.BadRequestException> { api.artists.getRelatedArtists("") }
            assertFailsWith<SpotifyException.BadRequestException> { api.artists.getRelatedArtists("no") }
            assertTrue(api.artists.getRelatedArtists("0X2BH1fck6amBIoJhDVmmJ").isNotEmpty())
        }

    @Test
    fun testGetArtistTopTracksByMarket(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi(::testGetArtistTopTracksByMarket.name)

            assertFailsWith<SpotifyException.BadRequestException> { api.artists.getArtistTopTracks("no") }
            assertTrue(api.artists.getArtistTopTracks("4ZGK4hkNX6pilPpyy4YJJW").isNotEmpty())
            assertTrue(api.artists.getArtistTopTracks("4ZGK4hkNX6pilPpyy4YJJW", Market.FR).isNotEmpty())
        }
}
