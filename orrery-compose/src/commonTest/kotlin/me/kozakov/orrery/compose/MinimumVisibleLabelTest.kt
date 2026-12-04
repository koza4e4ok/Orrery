package me.kozakov.orrery.compose

import kotlin.test.Test
import kotlin.test.assertEquals

class MinimumVisibleLabelTest {
    @Test
    fun longLabelsKeepThreeCharactersAndAnEllipsis() {
        assertEquals("Pay\u2026", minimumVisibleLabel("Pay day"))
        assertEquals("Chr\u2026", minimumVisibleLabel("Christmas Day (substitute)"))
    }

    @Test
    fun shortLabelsAreKeptWhole() {
        assertEquals("初五", minimumVisibleLabel("初五"))
        assertEquals("Eid", minimumVisibleLabel("Eid"))
        assertEquals("", minimumVisibleLabel(""))
    }

    @Test
    fun surrogatePairsCountAsOneCharacter() {
        // U+1F389 (party popper) is one character in two UTF-16 units.
        assertEquals("\uD83C\uDF89ab\u2026", minimumVisibleLabel("\uD83C\uDF89abcd"))
        assertEquals("\uD83C\uDF89ab", minimumVisibleLabel("\uD83C\uDF89ab"))
    }
}
