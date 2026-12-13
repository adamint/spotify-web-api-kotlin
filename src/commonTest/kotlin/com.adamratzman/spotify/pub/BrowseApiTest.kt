// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.pub

import com.adamratzman.spotify.AbstractTest
import com.adamratzman.spotify.GenericSpotifyApi
import com.adamratzman.spotify.SpotifyException
import com.adamratzman.spotify.assumeLiveTest
import com.adamratzman.spotify.endpoints.pub.TuneableTrackAttribute
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import com.adamratzman.spotify.utils.Locale
import com.adamratzman.spotify.utils.Market
import com.adamratzman.spotify.utils.getCurrentTimeMs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

class BrowseApiTest : AbstractTest<GenericSpotifyApi>() {
    @Test
    fun testGenreSeeds(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi(::testGenreSeeds.name)
            val seeds =
                browseIfAvailable("Genre seeds") { api.browse.getAvailableGenreSeeds() }
                    ?: return@runTestOnDefaultDispatcher
            assertTrue(seeds.isNotEmpty())
        }

    @Test
    fun testGetCategoryList(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi(::testGetCategoryList.name)

            assertNotSame(
                api.browse.getCategoryList(locale = Locale.AR_AE).items[0],
                api.browse.getCategoryList().items[0],
            )
            assertTrue(
                api.browse
                    .getCategoryList(4, 3, market = Market.CA)
                    .items
                    .isNotEmpty(),
            )
            assertTrue(
                api.browse
                    .getCategoryList(4, 3, locale = Locale.FR_FR, market = Market.CA)
                    .items
                    .isNotEmpty(),
            )
        }

    @Test
    fun testGetCategory(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi(::testGetCategory.name)

            val firstCategoryId =
                api.browse
                    .getCategoryList(limit = 1, market = Market.FR)
                    .first()!!
                    .id
            assertNotNull(api.browse.getCategory(firstCategoryId))
            assertNotNull(api.browse.getCategory(firstCategoryId, Market.FR))
            assertNotNull(api.browse.getCategory(firstCategoryId, Market.FR, locale = Locale.EN_US))
            assertNotNull(api.browse.getCategory(firstCategoryId, Market.FR, locale = Locale.SR_ME))
            assertFailsWith<SpotifyException.BadRequestException> { api.browse.getCategory("no u", Market.US) }
        }

    @Test
    fun testGetPlaylistsByCategory(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi(::testGetPlaylistsByCategory.name)

            assertFailsWith<SpotifyException.BadRequestException> {
                api.browse.getPlaylistsForCategory(
                    "no u",
                    limit = 4,
                )
            }
            assertTrue(
                api.browse
                    .getPlaylistsForCategory(
                        api.browse
                            .getCategoryList(limit = 1)
                            .first()!!
                            .id,
                        10,
                        0,
                        Market.FR,
                    ).items
                    .isNotEmpty(),
            )
        }

    @Test
    fun testGetFeaturedPlaylists(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi(::testGetFeaturedPlaylists.name)

            assertTrue(
                api.browse
                    .getFeaturedPlaylists(
                        5,
                        4,
                        market = Market.US,
                        timestamp = getCurrentTimeMs() - 10000000,
                    ).playlists.total > 0,
            )
            assertTrue(
                api.browse
                    .getFeaturedPlaylists(offset = 32)
                    .playlists.total > 0,
            )
        }

    @Test
    fun testGetNewReleases(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi(::testGetNewReleases.name)

            assertTrue(
                api.browse
                    .getNewReleases(market = Market.CA)
                    .items
                    .isNotEmpty(),
            )
            assertTrue(
                api.browse
                    .getNewReleases(limit = 1, offset = 3)
                    .items
                    .isNotEmpty(),
            )
            assertTrue(
                api.browse
                    .getNewReleases(limit = 6, offset = 44, market = Market.US)
                    .items
                    .isNotEmpty(),
            )
        }

    @Test
    fun testGetRecommendations(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi(::testGetRecommendations.name)

            browseIfAvailable("Recommendations") {
                api.browse.getTrackRecommendations(seedArtists = listOf("1kNQXvepPjaPgUfeDAF2h6"))
            } ?: return@runTestOnDefaultDispatcher

            assertFailsWith<SpotifyException.BadRequestException> { api.browse.getTrackRecommendations() }

            assertFailsWith<SpotifyException.BadRequestException> {
                api.browse.getTrackRecommendations(seedArtists = listOf("abc"))
            }
            assertFailsWith<SpotifyException.BadRequestException> {
                api.browse.getTrackRecommendations(seedTracks = listOf("abc"))
            }
            api.browse.getTrackRecommendations(seedTracks = listOf("3Uyt0WO3wOopnUBCe9BaXl")).tracks
            api.browse
                .getTrackRecommendations(
                    seedTracks =
                        listOf(
                            "6d9iYQG2JvTTEgcndW81lt",
                            "3Uyt0WO3wOopnUBCe9BaXl",
                        ),
                ).tracks

            api.browse.getTrackRecommendations(seedGenres = listOf("abc"))
            api.browse.getTrackRecommendations(seedGenres = listOf("pop"))

            api.browse.getTrackRecommendations(
                seedGenres =
                    listOf(
                        "pop",
                        "latinx",
                    ),
            )

            api.browse.getTrackRecommendations(
                seedArtists = listOf("2C2sVVXanbOpymYBMpsi89"),
                seedTracks = listOf("6d9iYQG2JvTTEgcndW81lt", "3Uyt0WO3wOopnUBCe9BaXl"),
                seedGenres = listOf("pop"),
            )

            assertFailsWith<IllegalArgumentException> {
                api.browse.getTrackRecommendations(
                    targetAttributes =
                        listOf(
                            TuneableTrackAttribute.Acousticness.asTrackAttribute(
                                3f,
                            ),
                        ),
                )
            }
            assertTrue(
                api.browse
                    .getTrackRecommendations(
                        targetAttributes =
                            listOf(
                                TuneableTrackAttribute.Acousticness.asTrackAttribute(1f),
                            ),
                        seedGenres = listOf("pop"),
                    ).tracks
                    .isNotEmpty(),
            )

            assertFailsWith<IllegalArgumentException> {
                api.browse.getTrackRecommendations(
                    minAttributes =
                        listOf(
                            TuneableTrackAttribute.Acousticness.asTrackAttribute(
                                3f,
                            ),
                        ),
                )
            }
            assertTrue(
                api.browse
                    .getTrackRecommendations(
                        minAttributes =
                            listOf(
                                TuneableTrackAttribute.Acousticness.asTrackAttribute(0.5f),
                            ),
                        seedGenres = listOf("pop"),
                    ).tracks
                    .isNotEmpty(),
            )

            assertFailsWith<SpotifyException.BadRequestException> {
                api.browse.getTrackRecommendations(
                    maxAttributes =
                        listOf(
                            TuneableTrackAttribute.Speechiness.asTrackAttribute(
                                0.9f,
                            ),
                        ),
                )
            }
            assertTrue(
                api.browse
                    .getTrackRecommendations(
                        maxAttributes =
                            listOf(
                                TuneableTrackAttribute.Acousticness.asTrackAttribute(0.9f),
                                TuneableTrackAttribute.Danceability.asTrackAttribute(0.9f),
                            ),
                        seedGenres = listOf("pop"),
                    ).tracks
                    .isNotEmpty(),
            )

            assertTrue(
                TuneableTrackAttribute
                    .values()
                    .first()
                    .asTrackAttribute(0f)
                    .value == 0f,
            )
        }

    private suspend fun <T : Any> browseIfAvailable(
        endpoint: String,
        request: suspend () -> T,
    ): T? =
        try {
            request()
        } catch (e: SpotifyException.BadRequestException) {
            if (e.statusCode != 403 && e.statusCode != 404) throw e
            assumeLiveTest(false, "$endpoint are unavailable for this Spotify app (HTTP ${e.statusCode})")
            null
        }

    @Test
    fun testTuneableTrackAttributeRejectsNonFiniteValues() {
        assertFailsWith<IllegalArgumentException> {
            TuneableTrackAttribute.Acousticness.asTrackAttribute(Float.NaN)
        }
        assertFailsWith<IllegalArgumentException> {
            TuneableTrackAttribute.Acousticness.asTrackAttribute(Float.POSITIVE_INFINITY)
        }
        assertFailsWith<IllegalArgumentException> {
            TuneableTrackAttribute.Tempo.asTrackAttribute(Float.POSITIVE_INFINITY)
        }
        assertFailsWith<IllegalArgumentException> {
            TuneableTrackAttribute.Tempo.asTrackAttribute(Float.NEGATIVE_INFINITY)
        }
        assertFailsWith<IllegalArgumentException> {
            TuneableTrackAttribute.Tempo.asTrackAttribute(Double.MAX_VALUE)
        }

        assertEquals(0f, TuneableTrackAttribute.Acousticness.asTrackAttribute(0f).value)
        assertEquals(1f, TuneableTrackAttribute.Acousticness.asTrackAttribute(1f).value)
    }

    @Test
    fun testTuneableTrackAttributeTypes() {
        val float1: TuneableTrackAttribute<*> = TuneableTrackAttribute.Speechiness
        val float2: TuneableTrackAttribute<*> = TuneableTrackAttribute.Acousticness
        val int1: TuneableTrackAttribute<*> = TuneableTrackAttribute.Key
        val int2: TuneableTrackAttribute<*> = TuneableTrackAttribute.Popularity

        assertEquals(float1.typeClass, float2.typeClass)
        assertEquals(int1.typeClass, int2.typeClass)
        assertNotEquals(float1.typeClass, int1.typeClass)
    }

    @Test
    fun testIntegerTrackAttributeRejectsFractionalValues() {
        assertFailsWith<IllegalArgumentException> {
            TuneableTrackAttribute.Key.asTrackAttribute(1.5)
        }

        assertEquals(1, TuneableTrackAttribute.Key.asTrackAttribute(1).value)
        assertEquals(2, TuneableTrackAttribute.Key.asTrackAttribute(2.0).value)
    }
}
