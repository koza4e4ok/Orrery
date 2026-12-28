package me.kozakov.orrery.compose

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProgressFractionTest {
    @Test
    fun missingValuesAreNull() {
        assertNull(progressFraction(null))
        assertNull(progressFraction(Float.NaN))
    }

    @Test
    fun valuesAreClamped() {
        assertEquals(0f, progressFraction(-0.5f))
        assertEquals(0.4f, progressFraction(0.4f))
        assertEquals(1f, progressFraction(1.7f))
        assertEquals(1f, progressFraction(Float.POSITIVE_INFINITY))
    }
}
