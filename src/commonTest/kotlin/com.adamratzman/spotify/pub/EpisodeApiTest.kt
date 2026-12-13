// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.pub

import com.adamratzman.spotify.AbstractTest
import com.adamratzman.spotify.GenericSpotifyApi
import com.adamratzman.spotify.models.SimpleEpisode
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import com.adamratzman.spotify.utils.Market
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EpisodeApiTest : AbstractTest<GenericSpotifyApi>() {
    private val market = Market.US

    @Test
    fun testGetEpisode(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi(::testGetEpisode.name)

            assertNull(api.episodes.getEpisode("nonexistant episode", market = market))
            val showId = "6z4NLXyHPga1UmSJsPK7G1"
            val episodeId =
                api.shows
                    .getShowItems(showId, market = market)
                    .items
                    .filterIsInstance<SimpleEpisode>()
                    .first()
                    .id
            val episode = assertNotNull(api.episodes.getEpisode(episodeId, market = market))
            assertEquals(episodeId, episode.id)
            assertEquals(showId, episode.show.id)
        }

    // @Test
    // todo re-enable. Flaky test disabled due to infrequent spotify 500s
    fun testGetEpisodes(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi(::testGetEpisodes.name)

            assertEquals(listOf(null, null), api.episodes.getEpisodes("hi", "dad", market = market))

            val firstResultNotNullSecondNull = api.episodes.getEpisodes("1cfOhXP4GQCd5ZFHoSF8gg", "j", market = market).map { it?.name }
            assertTrue(firstResultNotNullSecondNull[0] != null)
            assertTrue(firstResultNotNullSecondNull[1] == null)

            assertEquals(
                listOf("The Great Inflation (Classic)"),
                api.episodes.getEpisodes("3lMZTE81Pbrp0U12WZe27l", market = market).map { it?.name },
            )
        }
}
