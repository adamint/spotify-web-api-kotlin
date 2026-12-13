// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify

import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.models.serialization.nonstrictJson
import kotlinx.serialization.decodeFromString
import kotlin.test.Test
import kotlin.test.assertEquals

class OfflineSmokeTest {
    @Test
    fun tokenResponseDeserializesOnEachTarget() {
        val token =
            nonstrictJson.decodeFromString<Token>(
                """{"access_token":"test","token_type":"Bearer","expires_in":3600,"scope":"user-library-read"}""",
            )
        assertEquals("test", token.accessToken)
        assertEquals(listOf(SpotifyScope.UserLibraryRead), token.scopes)
    }
}
