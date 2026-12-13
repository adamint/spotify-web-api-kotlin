// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.priv

import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.endpoints.client.ClientPlayerApi.PlayerRepeatState
import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import com.adamratzman.spotify.spotifyClientApi
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class ClientPlayerApiOfflineTest {
    @Test
    fun playbackOptionsAreSentAndReflectedInCurrentContext(): TestResult =
        runTestOnDefaultDispatcher {
            var repeat = "context"
            var volume = 80
            var shuffle = false
            val writes = mutableListOf<String>()
            val previousHttpClient = HttpRequest.httpClient
            val mockHttpClient =
                HttpClient(
                    MockEngine { request ->
                        val query = request.url.parameters
                        when (request.method to request.url.encodedPath) {
                            HttpMethod.Put to "/v1/me/player/repeat" -> repeat = query["state"]!!

                            HttpMethod.Put to "/v1/me/player/volume" -> volume = query["volume_percent"]!!.toInt()

                            HttpMethod.Put to "/v1/me/player/shuffle" -> shuffle = query["state"]!!.toBooleanStrict()

                            HttpMethod.Get to "/v1/me/player" -> return@MockEngine respond(
                                """
                                {"timestamp":1,"is_playing":true,"shuffle_state":$shuffle,"repeat_state":"$repeat",
                                 "device":{"id":"device-1","is_active":true,"is_private_session":false,"is_restricted":false,
                                           "name":"Test speaker","type":"Speaker","volume_percent":$volume}}
                                """.trimIndent(),
                                HttpStatusCode.OK,
                                headersOf(HttpHeaders.ContentType, "application/json"),
                            )

                            else -> return@MockEngine respond("", HttpStatusCode.NotFound)
                        }
                        writes += "${request.url.encodedPath.substringAfterLast('/')} ${query.entries().sortedBy { it.key }}"
                        respond("", HttpStatusCode.NoContent)
                    },
                ) {
                    expectSuccess = false
                }

            HttpRequest.httpClient = mockHttpClient
            try {
                val api =
                    spotifyClientApi {
                        authorization {
                            token =
                                Token.from(
                                    "test-token",
                                    null,
                                    listOf(SpotifyScope.UserModifyPlaybackState, SpotifyScope.UserReadPlaybackState),
                                    3600,
                                )
                        }
                        options {
                            proxyBaseUrl = "https://api.spotify.com/v1"
                            useCache = false
                            automaticRefresh = false
                        }
                    }.build()

                api.player.setRepeatMode(PlayerRepeatState.Off, "device-1")
                api.player.setVolume(50, "device-1")
                api.player.toggleShuffle(shuffle = true)

                val context = assertNotNull(api.player.getCurrentContext())
                assertEquals(PlayerRepeatState.Off, context.repeatState)
                assertEquals(50, context.device.volumePercent)
                assertEquals(true, context.shuffleState)

                api.player.setRepeatMode(PlayerRepeatState.Track)
                api.player.toggleShuffle(shuffle = false, deviceId = "device-1")
                val updated = assertNotNull(api.player.getCurrentContext())
                assertEquals(PlayerRepeatState.Track, updated.repeatState)
                assertEquals(false, updated.shuffleState)

                assertEquals(
                    listOf(
                        "repeat [device_id=[device-1], state=[off]]",
                        "volume [device_id=[device-1], volume_percent=[50]]",
                        "shuffle [state=[true]]",
                        "repeat [state=[track]]",
                        "shuffle [device_id=[device-1], state=[false]]",
                    ),
                    writes,
                )
            } finally {
                HttpRequest.httpClient = previousHttpClient
                mockHttpClient.close()
            }
        }

    @Test
    fun setVolumeUsesCurrentRouteAndTransmitsBoundaryValuesUnchanged(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<RecordedVolumeRequest>()
            val previousHttpClient = HttpRequest.httpClient
            val mockHttpClient =
                HttpClient(
                    MockEngine { request ->
                        requests +=
                            RecordedVolumeRequest(
                                method = request.method,
                                path = request.url.encodedPath,
                                volumePercent = request.url.parameters["volume_percent"],
                                deviceId = request.url.parameters["device_id"],
                            )
                        respond("", HttpStatusCode.NoContent)
                    },
                ) {
                    expectSuccess = false
                }

            HttpRequest.httpClient = mockHttpClient
            try {
                val api =
                    spotifyClientApi {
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
                        RecordedVolumeRequest(HttpMethod.Put, "/v1/me/player/volume", "100", "device-1"),
                    ),
                    requests,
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
        val deviceId: String?,
    )
}
