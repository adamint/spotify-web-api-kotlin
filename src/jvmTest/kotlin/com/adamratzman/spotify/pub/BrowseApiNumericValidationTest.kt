// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.pub

import com.adamratzman.spotify.endpoints.pub.TuneableTrackAttribute
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BrowseApiNumericValidationTest {
    @Test
    fun rejectsFractionalBigDecimalValuesForIntegerAttributes() {
        assertFailsWith<IllegalArgumentException> {
            TuneableTrackAttribute.Key.asTrackAttribute(BigDecimal("1.0000000000000000001"))
        }

        assertEquals(1, TuneableTrackAttribute.Key.asTrackAttribute(BigDecimal("1.000")).value)
    }
}
