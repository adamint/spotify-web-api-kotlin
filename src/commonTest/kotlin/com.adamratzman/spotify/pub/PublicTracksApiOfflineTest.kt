/* Spotify Web API, Kotlin Wrapper; MIT License, 2017-2023; Original author: Adam Ratzman */
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.pub

import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import com.adamratzman.spotify.spotifyClientApi
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals

class PublicTracksApiOfflineTest {
    @Test
    fun getAudioAnalysisUsesTrackEndpointAndParsesResponse(): TestResult = runTestOnDefaultDispatcher {
        val requestPaths = mutableListOf<String>()
        val previousHttpClient = HttpRequest.httpClient
        val mockHttpClient = HttpClient(MockEngine { request ->
            val path = request.url.encodedPath
            requestPaths += path
            check(path == "/v1/audio-analysis/0o4jSZBxOQUiDKzMJSqR4x") {
                "Unexpected track audio-analysis endpoint: $path"
            }
            respond(audioAnalysisResponse, HttpStatusCode.OK)
        }) {
            expectSuccess = false
        }

        HttpRequest.httpClient = mockHttpClient
        try {
            val api = spotifyClientApi {
                authorization {
                    token = Token("test-token", "Bearer", 3600)
                }
                options {
                    proxyBaseUrl = "https://api.spotify.com/v1"
                    useCache = false
                    automaticRefresh = false
                }
            }.build()

            val analysis = api.tracks.getAudioAnalysis("0o4jSZBxOQUiDKzMJSqR4x")

            assertEquals(180.5f, analysis.track.duration)
            assertEquals(120.25f, analysis.track.tempo)
            assertEquals("OK", analysis.meta.detailedStatus)
            assertEquals(0.9f, analysis.bars.single().confidence)
            assertEquals(listOf("/v1/audio-analysis/0o4jSZBxOQUiDKzMJSqR4x"), requestPaths)
        } finally {
            HttpRequest.httpClient = previousHttpClient
            mockHttpClient.close()
        }
    }

    private val audioAnalysisResponse =
        """
            {
                "bars": [{"start": 0.0, "duration": 2.0, "confidence": 0.9}],
                "beats": [],
                "meta": {
                    "analyzer_version": "1.0",
                    "platform": "test",
                    "detailed_status": "OK",
                    "timestamp": 1,
                    "analysis_time": 0.5,
                    "input_process": "test"
                },
                "sections": [],
                "segments": [],
                "tatums": [],
                "track": {
                    "num_samples": 1000,
                    "duration": 180.5,
                    "analysis_sample_rate": 44100.0,
                    "analysis_channels": 2,
                    "end_of_fade_in": 0.0,
                    "start_of_fade_out": 179.0,
                    "loudness": -5.0,
                    "tempo": 120.25,
                    "tempo_confidence": 0.8,
                    "time_signature": 4,
                    "time_signature_confidence": 0.9,
                    "key": 0,
                    "key_confidence": 0.7,
                    "mode_confidence": 0.8,
                    "codestring": "",
                    "code_version": 1.0,
                    "echoprintstring": "",
                    "echoprint_version": 1.0,
                    "synchstring": "",
                    "synch_version": 1.0,
                    "rhythmstring": "",
                    "rhythm_version": 1.0
                }
            }
        """.trimIndent()
}
