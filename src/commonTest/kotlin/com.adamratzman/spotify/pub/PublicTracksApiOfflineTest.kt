// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.adamratzman.spotify.pub

import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.runTestOnDefaultDispatcher
import com.adamratzman.spotify.spotifyClientApi
import com.adamratzman.spotify.utils.Market
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class PublicTracksApiOfflineTest {
    @Test
    fun getTrackAndGetTracksUseTrackEndpointsAndPreserveOrderingAndNullSlots(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<RequestedEndpoint>()
            val previousHttpClient = HttpRequest.httpClient
            val mockHttpClient =
                HttpClient(
                    MockEngine { request ->
                        requests +=
                            RequestedEndpoint(
                                path = request.url.encodedPath,
                                ids = request.url.parameters["ids"],
                                market = request.url.parameters["market"],
                            )
                        when (request.url.encodedPath) {
                            "/v1/tracks/track-1" -> {
                                respond(trackResponse("track-1", "Single track", "artist-1"), HttpStatusCode.OK)
                            }

                            "/v1/tracks" -> {
                                respond(
                                    """
                                    {
                                        "tracks": [
                                            ${trackResponse("track-1", "Single track", "artist-1")},
                                            null,
                                            ${trackResponse("track-2", "Second track", "artist-2")}
                                        ]
                                    }
                                    """.trimIndent(),
                                    HttpStatusCode.OK,
                                )
                            }

                            else -> {
                                error("Unexpected tracks endpoint: ${request.url.encodedPath}")
                            }
                        }
                    },
                ) {
                    expectSuccess = false
                }

            HttpRequest.httpClient = mockHttpClient
            try {
                val api =
                    spotifyClientApi {
                        authorization {
                            token = Token("test-token", "Bearer", 3600)
                        }
                        options {
                            proxyBaseUrl = "https://api.spotify.com/v1"
                            useCache = false
                            automaticRefresh = false
                        }
                    }.build()

                val singleTrack = api.tracks.getTrack("spotify:track:track-1", market = Market.US)
                val tracks =
                    api.tracks.getTracks(
                        "spotify:track:track-1",
                        "missing-track",
                        "track-2",
                        market = Market.US,
                    )

                assertEquals("track-1", singleTrack?.id)
                assertEquals("Single track", singleTrack?.name)
                assertContentEquals(listOf("track-1", null, "track-2"), tracks.map { it?.id })
                assertContentEquals(listOf("Single track", null, "Second track"), tracks.map { it?.name })
                assertEquals(
                    listOf(
                        RequestedEndpoint("/v1/tracks/track-1", null, "US"),
                        RequestedEndpoint("/v1/tracks", "track-1,missing-track,track-2", "US"),
                    ),
                    requests,
                )
            } finally {
                HttpRequest.httpClient = previousHttpClient
                mockHttpClient.close()
            }
        }

    @Test
    fun getAudioFeaturesUsesSingleAndBulkEndpointsAndParsesResponses(): TestResult =
        runTestOnDefaultDispatcher {
            val requests = mutableListOf<RequestedEndpoint>()
            val previousHttpClient = HttpRequest.httpClient
            val mockHttpClient =
                HttpClient(
                    MockEngine { request ->
                        requests +=
                            RequestedEndpoint(
                                path = request.url.encodedPath,
                                ids = request.url.parameters["ids"],
                            )
                        when (request.url.encodedPath) {
                            "/v1/audio-features/6AH3IbS61PiabZYKVBqKAk" -> {
                                respond(audioFeaturesResponse("6AH3IbS61PiabZYKVBqKAk", 0.12, 0.68), HttpStatusCode.OK)
                            }

                            "/v1/audio-features" -> {
                                respond(
                                    """
                                    {
                                        "audio_features": [
                                            ${audioFeaturesResponse("6AH3IbS61PiabZYKVBqKAk", 0.12, 0.68)},
                                            null,
                                            ${audioFeaturesResponse("0o4jSZBxOQUiDKzMJSqR4x", 0.23, 0.79)}
                                        ]
                                    }
                                    """.trimIndent(),
                                    HttpStatusCode.OK,
                                )
                            }

                            else -> {
                                error("Unexpected audio-features endpoint: ${request.url.encodedPath}")
                            }
                        }
                    },
                ) {
                    expectSuccess = false
                }

            HttpRequest.httpClient = mockHttpClient
            try {
                val api =
                    spotifyClientApi {
                        authorization {
                            token = Token("test-token", "Bearer", 3600)
                        }
                        options {
                            proxyBaseUrl = "https://api.spotify.com/v1"
                            useCache = false
                            automaticRefresh = false
                        }
                    }.build()

                val single = api.tracks.getAudioFeatures("6AH3IbS61PiabZYKVBqKAk")
                val multiple =
                    api.tracks.getAudioFeatures(
                        "6AH3IbS61PiabZYKVBqKAk",
                        "hkiuhi",
                        "0o4jSZBxOQUiDKzMJSqR4x",
                    )

                assertEquals("6AH3IbS61PiabZYKVBqKAk", single.id)
                assertEquals(0.12f, single.acousticness)
                assertEquals(0.68f, single.danceability)
                assertEquals(listOf("6AH3IbS61PiabZYKVBqKAk", null, "0o4jSZBxOQUiDKzMJSqR4x"), multiple.map { it?.id })
                assertEquals(0.23f, multiple[2]?.acousticness)
                assertEquals(0.79f, multiple[2]?.danceability)
                assertEquals(
                    listOf(
                        RequestedEndpoint("/v1/audio-features/6AH3IbS61PiabZYKVBqKAk", null),
                        RequestedEndpoint("/v1/audio-features", "6AH3IbS61PiabZYKVBqKAk,hkiuhi,0o4jSZBxOQUiDKzMJSqR4x"),
                    ),
                    requests,
                )
            } finally {
                HttpRequest.httpClient = previousHttpClient
                mockHttpClient.close()
            }
        }

    @Test
    fun getAudioAnalysisUsesTrackEndpointAndParsesResponse(): TestResult =
        runTestOnDefaultDispatcher {
            val requestPaths = mutableListOf<String>()
            val previousHttpClient = HttpRequest.httpClient
            val mockHttpClient =
                HttpClient(
                    MockEngine { request ->
                        val path = request.url.encodedPath
                        requestPaths += path
                        check(path == "/v1/audio-analysis/0o4jSZBxOQUiDKzMJSqR4x") {
                            "Unexpected track audio-analysis endpoint: $path"
                        }
                        respond(audioAnalysisResponse, HttpStatusCode.OK)
                    },
                ) {
                    expectSuccess = false
                }

            HttpRequest.httpClient = mockHttpClient
            try {
                val api =
                    spotifyClientApi {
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

    private fun audioFeaturesResponse(
        id: String,
        acousticness: Double,
        danceability: Double,
    ): String =
        """
        {
            "acousticness": $acousticness,
            "analysis_url": "https://api.spotify.com/v1/audio-analysis/$id",
            "danceability": $danceability,
            "duration_ms": 180000,
            "energy": 0.75,
            "id": "$id",
            "instrumentalness": 0.01,
            "key": 5,
            "liveness": 0.2,
            "loudness": -6.5,
            "mode": 1,
            "speechiness": 0.03,
            "tempo": 120.5,
            "time_signature": 4,
            "track_href": "https://api.spotify.com/v1/tracks/$id",
            "type": "audio_features",
            "uri": "spotify:track:$id",
            "valence": 0.67
        }
        """.trimIndent()

    private fun trackResponse(
        id: String,
        name: String,
        artistId: String,
    ): String =
        """
        {
            "external_urls": {},
            "href": "https://api.spotify.com/v1/tracks/$id",
            "id": "$id",
            "uri": "spotify:track:$id",
            "album": {
                "album_type": "album",
                "external_urls": {},
                "href": "https://api.spotify.com/v1/albums/album-$artistId",
                "id": "album-$artistId",
                "uri": "spotify:album:album-$artistId",
                "artists": [
                    {
                        "external_urls": {},
                        "href": "https://api.spotify.com/v1/artists/$artistId",
                        "id": "$artistId",
                        "uri": "spotify:artist:$artistId",
                        "name": "Artist $artistId",
                        "type": "artist"
                    }
                ],
                "images": [],
                "name": "Album $artistId",
                "type": "album"
            },
            "artists": [
                {
                    "external_urls": {},
                    "href": "https://api.spotify.com/v1/artists/$artistId",
                    "id": "$artistId",
                    "uri": "spotify:artist:$artistId",
                    "name": "Artist $artistId",
                    "type": "artist"
                }
            ],
            "disc_number": 1,
            "duration_ms": 180000,
            "explicit": false,
            "name": "$name",
            "track_number": 1,
            "type": "track"
        }
        """.trimIndent()

    private data class RequestedEndpoint(
        val path: String,
        val ids: String?,
        val market: String? = null,
    )
}
