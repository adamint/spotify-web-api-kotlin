// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.auth.pkce

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.adamratzman.spotify.SpotifyClientApi
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.spotifyClientApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PkceExchangeViewModelTest {
    private val store = ViewModelStore()

    @BeforeTest
    fun setMainDispatcher() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterTest
    fun clearStore() {
        store.clear()
        Dispatchers.resetMain()
    }

    @Test
    fun aRecreatedActivityTakesTheOriginalResultOnce() =
        runTest {
            val response = CompletableDeferred<SpotifyClientApi>()
            var requests = 0
            val original = exchangeModel()
            original.start {
                requests++
                response.await()
            }
            runCurrent()
            assertNull(original.takeResult())

            val recreated = exchangeModel()
            recreated.start { error("Do not exchange the same code again") }
            assertSame(original, recreated)
            val api =
                spotifyClientApi {
                    authorization { token = Token("offline-token", "Bearer", 3600) }
                }.build()
            response.complete(api)
            runCurrent()

            assertEquals(1, requests)
            assertSame(api, recreated.takeResult()?.getOrThrow())
            assertNull(original.takeResult())
        }

    @Test
    fun dismissingTheActivityCancelsTheExchangeWithoutAResult() =
        runTest {
            val model = exchangeModel()
            var cancelled = false
            model.start {
                try {
                    awaitCancellation()
                } finally {
                    cancelled = true
                }
            }
            runCurrent()
            store.clear()
            runCurrent()

            assertTrue(cancelled)
            assertNull(model.takeResult())
        }

    private fun exchangeModel(): PkceExchangeViewModel =
        ViewModelProvider(store, ViewModelProvider.NewInstanceFactory())[PkceExchangeViewModel::class.java]
}
