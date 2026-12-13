// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.priv

import com.adamratzman.spotify.AbstractTest
import com.adamratzman.spotify.SpotifyClientApi
import com.adamratzman.spotify.endpoints.client.SpotifyPlayablePositions
import com.adamratzman.spotify.models.Playlist
import com.adamratzman.spotify.models.SimplePlaylist
import com.adamratzman.spotify.models.toTrackUri
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.test.TestResult
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ClientPlaylistApiTest : AbstractTest<SpotifyClientApi>() {
    var createdPlaylist: Playlist? = null
    var playlistsBefore: List<SimplePlaylist>? = null

    private suspend fun init() {
        playlistsBefore = api.playlists.getClientPlaylists().getAllItemsNotNull()
        createdPlaylist = api.playlists.createClientPlaylist("this is a test playlist", "description")
    }

    private suspend fun tearDown() {
        if (createdPlaylist != null) {
            coroutineScope {
                api.playlists
                    .getClientPlaylists()
                    .getAllItemsNotNull()
                    .filter { it.name == "this is a test playlist" }
                    .map {
                        async {
                            if (api.following.isFollowingPlaylist(it.id)) {
                                api.playlists.deleteClientPlaylist(it.id)
                            }
                        }
                    }.awaitAll()
            }
        }

        coroutineScope {
            api.playlists
                .getClientPlaylists(limit = 50)
                .getAllItemsNotNull()
                .filter { it.name == "test playlist" }
                .map { playlist -> async { api.playlists.deleteClientPlaylist(playlist.id) } }
                .awaitAll()
        }
    }

    @Test
    fun testGetClientPlaylists(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi<SpotifyClientApi>(::testGetClientPlaylists.name)
            if (!isApiInitialized()) return@runTestOnDefaultDispatcher

            init()

            // Other live runs share this account, so check for this playlist rather than comparing totals.
            val playlistIds =
                api.playlists
                    .getClientPlaylists()
                    .getAllItemsNotNull()
                    .map { it.id }
            assertTrue(createdPlaylist!!.id in playlistIds)
            assertTrue(createdPlaylist!!.id !in playlistsBefore!!.map { it.id })

            tearDown()
        }

    @Test
    fun testAddAndRemoveChunkedTracks(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi<SpotifyClientApi>(::testAddAndRemoveChunkedTracks.name)
            if (!isApiInitialized()) return@runTestOnDefaultDispatcher

            val playlist = api.playlists.createClientPlaylist("Chunked playlist test")
            val tracks = List(100) { "3WDIhWoRWVcaHdRwMEHkkS".toTrackUri() } + "7FjZU7XFs7P9jHI9Z0yRhK".toTrackUri()
            val previousBulkOption = api.spotifyApiOptions.allowBulkRequests
            api.spotifyApiOptions.allowBulkRequests = true

            try {
                api.playlists.addPlayablesToClientPlaylist(playlist.id, playables = tracks.toTypedArray())
                assertEquals(
                    tracks,
                    api.playlists
                        .getPlaylistItems(playlist.id)
                        .getAllItemsNotNull()
                        .map { it.item?.uri },
                )
                api.playlists.removePlayablesFromClientPlaylist(playlist.id, playables = tracks.toTypedArray())
                assertTrue(
                    api.playlists
                        .getPlaylistItems(playlist.id)
                        .items
                        .isEmpty(),
                )
            } finally {
                api.spotifyApiOptions.allowBulkRequests = previousBulkOption
                api.playlists.deleteClientPlaylist(playlist.id)
            }
        }

    @Test
    @Ignore // ignored because Spotify currently broke the ability to change `public` field
    fun testEditPlaylists(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi<SpotifyClientApi>(::testEditPlaylists.name)
            if (!isApiInitialized()) return@runTestOnDefaultDispatcher

            init()

            api.playlists.changeClientPlaylistDetails(
                createdPlaylist!!.id,
                "test playlist",
                public = false,
                collaborative = true,
                description = "description 2",
            )

            api.playlists.addPlayablesToClientPlaylist(
                createdPlaylist!!.id,
                "3WDIhWoRWVcaHdRwMEHkkS".toTrackUri(),
                "7FjZU7XFs7P9jHI9Z0yRhK".toTrackUri(),
            )

            api.playlists.uploadClientPlaylistCover(
                createdPlaylist!!.id,
                imageUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/3/3a/Cat03.jpg/240px-Cat03.jpg",
            )

            var updatedPlaylist = api.playlists.getClientPlaylist(createdPlaylist!!.id)!!
            assertNotNull(updatedPlaylist.toFullPlaylist())

            assertTrue(updatedPlaylist.collaborative)
            assertTrue(updatedPlaylist.public == false)
            assertEquals("test playlist", updatedPlaylist.name)
            // assertEquals("description 2", fullPlaylist.description)  <-- spotify is flaky about actually having description set
            assertTrue(updatedPlaylist.tracks.total == 2 && updatedPlaylist.images?.isNotEmpty() == true)

            api.playlists.reorderClientPlaylistPlayables(updatedPlaylist.id, 1, insertionPoint = 0)

            updatedPlaylist = api.playlists.getClientPlaylist(createdPlaylist!!.id)!!

            assertTrue(
                updatedPlaylist
                    .toFullPlaylist()
                    ?.tracks
                    ?.items
                    ?.get(0)
                    ?.track
                    ?.id == "7FjZU7XFs7P9jHI9Z0yRhK",
            )

            api.playlists.removeAllClientPlaylistPlayables(updatedPlaylist.id)

            updatedPlaylist = api.playlists.getClientPlaylist(createdPlaylist!!.id)!!

            assertTrue(updatedPlaylist.tracks.total == 0)

            tearDown()
        }

    @Suppress("DEPRECATION")
    @Test
    fun testRemovePlaylistPlayables(): TestResult =
        runTestOnDefaultDispatcher {
            buildApi<SpotifyClientApi>(::testRemovePlaylistPlayables.name)
            if (!isApiInitialized()) return@runTestOnDefaultDispatcher

            init()

            val playableUriOne = "3WDIhWoRWVcaHdRwMEHkkS".toTrackUri()
            val playableUriTwo = "7FjZU7XFs7P9jHI9Z0yRhK".toTrackUri()
            api.playlists.addPlayablesToClientPlaylist(
                createdPlaylist!!.id,
                playableUriOne,
                playableUriOne,
                playableUriTwo,
                playableUriTwo,
            )

            assertEquals(
                4,
                api.playlists
                    .getPlaylistItems(createdPlaylist!!.id)
                    .items.size,
            )

            api.playlists.removePlayableFromClientPlaylist(createdPlaylist!!.id, playableUriOne)

            assertEquals(
                listOf(playableUriTwo, playableUriTwo),
                api.playlists
                    .getPlaylistItems(createdPlaylist!!.id)
                    .items
                    .map { it.item?.uri },
            )

            api.playlists.addPlayableToClientPlaylist(createdPlaylist!!.id, playableUriOne)

            api.playlists.removePlayableFromClientPlaylist(
                createdPlaylist!!.id,
                playableUriTwo,
                SpotifyPlayablePositions(1),
            )

            assertEquals(
                listOf(playableUriOne),
                api.playlists
                    .getPlaylistItems(createdPlaylist!!.id)
                    .items
                    .map { it.item?.uri },
            )

            api.playlists.setClientPlaylistPlayables(
                createdPlaylist!!.id,
                playableUriOne,
                playableUriOne,
                playableUriTwo,
                playableUriTwo,
            )

            api.playlists.removePlayablesFromClientPlaylist(createdPlaylist!!.id, playableUriOne, playableUriTwo)

            assertTrue(
                api.playlists
                    .getPlaylistItems(createdPlaylist!!.id)
                    .items
                    .isEmpty(),
            )

            api.playlists.setClientPlaylistPlayables(
                createdPlaylist!!.id,
                playableUriTwo,
                playableUriOne,
                playableUriTwo,
                playableUriTwo,
                playableUriOne,
            )

            api.playlists.removePlayablesFromClientPlaylist(
                createdPlaylist!!.id,
                Pair(playableUriOne, SpotifyPlayablePositions(4)),
                Pair(playableUriTwo, SpotifyPlayablePositions(0)),
            )

            assertTrue(
                api.playlists
                    .getPlaylistItems(createdPlaylist!!.id)
                    .items
                    .isEmpty(),
            )

            tearDown()
        }
}
