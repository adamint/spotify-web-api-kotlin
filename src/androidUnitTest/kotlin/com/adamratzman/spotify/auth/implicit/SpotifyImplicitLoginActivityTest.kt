/* Spotify Web API, Kotlin Wrapper; MIT License, 2017-2023; Original author: Adam Ratzman */
package com.adamratzman.spotify.auth.implicit

import com.spotify.sdk.android.auth.AuthorizationResponse
import kotlin.test.Test
import kotlin.test.assertTrue

class SpotifyImplicitLoginActivityTest {
    @Test
    fun codeResponseReportsOneUnsupportedFlowFailure() {
        val failures = mutableListOf<String>()

        dispatchImplicitLoginFailure(AuthorizationResponse.Type.CODE, null) { failures += it }

        val failure = failures.single()
        assertTrue(failure.contains("authorization code", ignoreCase = true))
        assertTrue(failure.contains("not supported", ignoreCase = true))
    }

    @Test
    fun unknownResponseReportsOneUnknownFailure() {
        val failures = mutableListOf<String>()

        dispatchImplicitLoginFailure(AuthorizationResponse.Type.UNKNOWN, null) { failures += it }

        assertTrue(failures.single().contains("unknown", ignoreCase = true))
    }
}
