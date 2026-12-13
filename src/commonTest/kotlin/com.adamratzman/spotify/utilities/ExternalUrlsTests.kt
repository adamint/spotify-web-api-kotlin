// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.utilities

import com.adamratzman.spotify.utils.getExternalUrls
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExternalUrlsTests {
    @Test
    fun mapsSpotifyAndOtherUrlsSeparatelyWhileRetainingFullList() {
        val spotifyUrl = "https://open.spotify.com/track/example"
        val otherUrl = "https://example.com/item"
        val externalUrls = linkedMapOf("spotify" to spotifyUrl, "example" to otherUrl)

        val result = getExternalUrls(externalUrls)

        assertEquals(spotifyUrl, result.spotify)
        assertEquals(listOf("example" to otherUrl), result.otherExternalUrls.map { it.name to it.url })
        assertEquals(externalUrls.toList(), result.map { it.name to it.url })
    }

    @Test
    fun mapsUrlsWithoutSpotifyToOtherUrlsAndFullList() {
        val externalUrls =
            linkedMapOf(
                "example" to "https://example.com/item",
                "another" to "https://another.example/item",
            )

        val result = getExternalUrls(externalUrls)

        assertNull(result.spotify)
        assertEquals(externalUrls.toList(), result.otherExternalUrls.map { it.name to it.url })
        assertEquals(externalUrls.toList(), result.map { it.name to it.url })
    }

    @Test
    fun mapsEmptyUrlsToEmptyLists() {
        val result = getExternalUrls(emptyMap())

        assertNull(result.spotify)
        assertTrue(result.otherExternalUrls.isEmpty())
        assertTrue(result.isEmpty())
    }
}
