// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2023; Original author: Adam Ratzman
package com.adamratzman.spotify.auth.pkce

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PkceAuthUtilsTest {
    private val redirect = "my-app-login://callback"

    @Test
    fun recognizesTheRegisteredUriWithOrWithoutASlash() {
        assertTrue("$redirect/?code=sample".matchesSpotifyPkceCallback(redirect))
        assertTrue("$redirect?code=sample".matchesSpotifyPkceCallback(redirect))
        assertTrue("$redirect/?error=access_denied".matchesSpotifyPkceCallback(redirect))
        assertTrue("$redirect?error=access_denied".matchesSpotifyPkceCallback(redirect))
    }

    @Test
    fun recognizesResponsesAfterOtherQueryParameters() {
        assertTrue("$redirect?state=sample&code=sample".matchesSpotifyPkceCallback(redirect))
        assertTrue("$redirect/?state=sample&error=access_denied".matchesSpotifyPkceCallback(redirect))
        assertFalse("$redirect?state=sample#fragment&code=sample".matchesSpotifyPkceCallback(redirect))
    }

    @Test
    fun rejectsOtherHostsPathsAndResponseTypes() {
        assertFalse("my-app-login://callback-other?code=sample".matchesSpotifyPkceCallback(redirect))
        assertFalse("$redirect/other?code=sample".matchesSpotifyPkceCallback(redirect))
        assertFalse("$redirect?state=sample".matchesSpotifyPkceCallback(redirect))
        assertFalse(null.matchesSpotifyPkceCallback(redirect))
    }
}
