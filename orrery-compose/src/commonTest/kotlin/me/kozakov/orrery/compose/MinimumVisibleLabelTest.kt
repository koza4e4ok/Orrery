package me.kozakov.orrery.compose

import kotlin.test.Test
import kotlin.test.assertEquals

class MinimumVisibleLabelTest {
    @Test
    fun longLabelsKeepThreeLettersAndAnEllipsis() {
        assertEquals("Pay\u2026", minimumVisibleLabel("Pay day"))
        assertEquals("Chr\u2026", minimumVisibleLabel("Christmas Day (substitute)"))
        assertEquals("Ден\u2026", minimumVisibleLabel("День захисників"))
    }

    @Test
    fun wideCharactersTakeTwoColumns() {
        assertEquals("秋分\u2026", minimumVisibleLabel("秋分の日"))
        assertEquals("한글\u2026", minimumVisibleLabel("한글날"))
    }

    @Test
    fun shortLabelsAreKeptWhole() {
        assertEquals("初五", minimumVisibleLabel("初五"))
        assertEquals("Eid", minimumVisibleLabel("Eid"))
        assertEquals("", minimumVisibleLabel(""))
    }

    @Test
    fun surrogatePairsTakeTwoColumnsAndAreNeverSplit() {
        // U+1F389 (party popper) is one character in two UTF-16 units.
        assertEquals("\uD83C\uDF89a\u2026", minimumVisibleLabel("\uD83C\uDF89abcd"))
        assertEquals("\uD83C\uDF89\uD83C\uDF89\u2026", minimumVisibleLabel("\uD83C\uDF89\uD83C\uDF89\uD83C\uDF89"))
        assertEquals("\uD83C\uDF89a", minimumVisibleLabel("\uD83C\uDF89a"))
    }
}
