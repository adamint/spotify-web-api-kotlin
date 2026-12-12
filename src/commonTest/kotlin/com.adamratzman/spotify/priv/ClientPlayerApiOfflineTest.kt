/* Spotify Web API, Kotlin Wrapper; MIT License, 2017-2023; Original author: Adam Ratzman */
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.priv

import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import com.adamratzman.spotify.spotifyClientApi
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals

class ClientPlayerApiOfflineTest {
    @Test
    fun setVolumeUsesCurrentRouteAndTransmitsBoundaryValuesUnchanged(): TestResult = runTestOnDefaultDispatcher {
        val requests = mutableListOf<RecordedVolumeRequest>()
        val previousHttpClient = HttpRequest.httpClient
        val mockHttpClient = HttpClient(MockEngine { request ->
            requests += RecordedVolumeRequest(
                method = request.method,
                path = request.url.encodedPath,
                volumePercent = request.url.parameters["volume_percent"],
                deviceId = request.url.parameters["device_id"]
            )
            respond("", HttpStatusCode.NoContent)
        }) {
            expectSuccess = false
        }

        HttpRequest.httpClient = mockHttpClient
        try {
            val api = spotifyClientApi {
                authorization {
                    token = Token.from("test-token", null, listOf(SpotifyScope.UserModifyPlaybackState), 3600)
                }
                options {
                    proxyBaseUrl = "https://api.spotify.com/v1"
                    useCache = false
                    automaticRefresh = false
                }
            }.build()

            api.player.setVolume(37, "device-1")
            api.player.setVolume(0, "device-1")
            api.player.setVolume(100, "device-1")

            assertEquals(
                listOf(
                    RecordedVolumeRequest(HttpMethod.Put, "/v1/me/player/volume", "37", "device-1"),
                    RecordedVolumeRequest(HttpMethod.Put, "/v1/me/player/volume", "0", "device-1"),
                    RecordedVolumeRequest(HttpMethod.Put, "/v1/me/player/volume", "100", "device-1")
                ),
                requests
            )
        } finally {
            HttpRequest.httpClient = previousHttpClient
            mockHttpClient.close()
        }
    }

    private data class RecordedVolumeRequest(
        val method: HttpMethod,
        val path: String,
        val volumePercent: String?,
        val deviceId: String?
    )
}
