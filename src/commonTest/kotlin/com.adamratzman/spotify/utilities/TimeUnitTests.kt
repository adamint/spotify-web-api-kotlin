/* Spotify Web API, Kotlin Wrapper; MIT License, 2017-2022; Original author: Adam Ratzman */
package com.adamratzman.spotify.utilities

import com.adamratzman.spotify.utils.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TimeUnitTests {
    @Test
    fun testToMillisRejectsOverflow() {
        listOf(
            TimeUnit.Seconds to 1_000L,
            TimeUnit.Minutes to 60_000L
        ).forEach { (unit, multiplier) ->
            val largestValidDuration = Long.MAX_VALUE / multiplier
            val smallestValidDuration = Long.MIN_VALUE / multiplier

            assertEquals(
                largestValidDuration * multiplier,
                unit.toMillis(largestValidDuration)
            )
            assertEquals(
                smallestValidDuration * multiplier,
                unit.toMillis(smallestValidDuration)
            )
            assertFailsWith<ArithmeticException> {
                unit.toMillis(largestValidDuration + 1)
            }
            assertFailsWith<ArithmeticException> {
                unit.toMillis(smallestValidDuration - 1)
            }
        }

        assertEquals(Long.MAX_VALUE, TimeUnit.Milliseconds.toMillis(Long.MAX_VALUE))
        assertEquals(Long.MIN_VALUE, TimeUnit.Milliseconds.toMillis(Long.MIN_VALUE))
    }
}
