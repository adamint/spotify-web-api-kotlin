// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.priv

import com.adamratzman.spotify.AbstractTest
import com.adamratzman.spotify.SpotifyClientApi
import com.adamratzman.spotify.SpotifyException.BadRequestException
import com.adamratzman.spotify.models.SimpleEpisode
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ClientEpisodeApiTest : AbstractTest<SpotifyClientApi>() {
    private val showId = "6z4NLXyHPga1UmSJsPK7G1"

    @Test
    fun testGetEpisode(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi<SpotifyClientApi>(::testGetEpisode.name)
            if (!isApiInitialized()) return@runTestOnDefaultDispatcher

            assertNull(api.episodes.getEpisode("nonexistant episode"))
            val id = availableEpisodeIds().first()
            val episode = assertNotNull(api.episodes.getEpisode(id))
            assertEquals(id, episode.id)
            assertEquals(showId, episode.show.id)
        }

    @Test
    fun testGetEpisodes(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi<SpotifyClientApi>(::testGetEpisodes.name)
            if (!isApiInitialized()) return@runTestOnDefaultDispatcher

            val ids = availableEpisodeIds().take(2)
            assertEquals(2, ids.size)
            assertEquals(
                400,
                assertFailsWith<BadRequestException> {
                    api.episodes.getEpisodes(ids.first(), "j")
                }.statusCode,
            )

            assertEquals(ids, api.episodes.getEpisodes(*ids.toTypedArray()).map { it?.id })
        }

    private suspend fun availableEpisodeIds(): List<String> =
        api.shows
            .getShowItems(showId)
            .items
            .filterIsInstance<SimpleEpisode>()
            .map { it.id }
}
