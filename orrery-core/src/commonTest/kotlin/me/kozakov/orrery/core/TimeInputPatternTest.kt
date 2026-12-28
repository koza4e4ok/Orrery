package me.kozakov.orrery.core

import kotlinx.datetime.LocalTime
import me.kozakov.orrery.ExperimentalOrreryApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalOrreryApi::class)
class TimeInputPatternTest {
    private val colon = TimeInputPattern.Colon
    private val am = DayPeriod.Am
    private val pm = DayPeriod.Pm

    private fun to12(
        raw: String,
        amLabel: String = "AM",
        pmLabel: String = "PM",
    ) = colon.extractInput(raw, is24Hour = false, amLabel, pmLabel)

    private fun to24(
        raw: String,
        amLabel: String = "AM",
        pmLabel: String = "PM",
    ): String {
        val input = colon.extractInput(raw, is24Hour = true, amLabel, pmLabel)
        assertNull(input.period)
        return input.digits
    }

    @Test
    fun formatsOnBothClocks() {
        assertEquals("14:05", colon.format(LocalTime(14, 5, 59), is24Hour = true))
        assertEquals("02:05", colon.format(LocalTime(14, 5), is24Hour = false))
        assertEquals("00:00", colon.format(LocalTime(0, 0), is24Hour = true))
        assertEquals("12:00", colon.format(LocalTime(0, 0), is24Hour = false))
        assertEquals("12:30", colon.format(LocalTime(12, 30), is24Hour = false))
        assertEquals("14.05", TimeInputPattern.Dot.format(LocalTime(14, 5), is24Hour = true))
    }

    @Test
    fun formatsPartialDigits() {
        assertEquals(listOf("", "1", "14", "14:0", "14:05"), (0..4).map { colon.formatDigits("1405".take(it)) })
        assertEquals("14:05", colon.formatDigits("14:05:30"))
        assertEquals("HH:MM", colon.displayPlaceholder(is24Hour = true))
        assertEquals("hh.mm", TimeInputPattern.Dot.displayPlaceholder(is24Hour = false) { it })
        assertEquals("HH.mm", TimeInputPattern.Dot.displayPlaceholder(is24Hour = true) { it })
    }

    @Test
    fun parseRoundTripsEveryMinute() {
        for (minuteOfDay in 0 until 24 * 60) {
            val time = LocalTime(minuteOfDay / 60, minuteOfDay % 60)
            val period = if (time.hour < 12) am else pm
            assertEquals(time, colon.parse(colon.extractDigits(colon.format(time, true)), is24Hour = true))
            assertEquals(time, colon.parse(colon.extractDigits(colon.format(time, false)), is24Hour = false, period))
        }
    }

    @Test
    fun parseIsStrict() {
        for (bad in listOf("", "140", "14050", "14:05", "2400", "1260", "\u0661\u0664\u0660\u0665", "-105")) {
            assertNull(colon.parse(bad, is24Hour = true), bad)
        }
        assertNull(colon.parse("0030", is24Hour = false, am))
        assertNull(colon.parse("1300", is24Hour = false, pm))
        assertNull(colon.parse("0205", is24Hour = false))
    }

    @Test
    fun separators() {
        assertEquals(colon, TimeInputPattern.of(":"))
        assertEquals(colon.hashCode(), TimeInputPattern.of().hashCode())
        assertNotEquals(colon, TimeInputPattern.Dot)
        assertEquals("TimeInputPattern(separator=.)", TimeInputPattern.Dot.toString())
        // Letters, quotes and pattern letters are literal text.
        for (separator in listOf("", " h ", "'", "''", "H", "m", "\u6642")) {
            val pattern = TimeInputPattern.of(separator)
            assertEquals(separator, pattern.separator)
            assertEquals("14${separator}05", pattern.formatDigits("1405"))
        }
        for (bad in listOf("1", "\u0661", "\u202E", "\n", ":".repeat(61))) {
            assertFailsWith<IllegalArgumentException> { TimeInputPattern.of(bad) }
        }
    }

    @Test
    fun offsetsAreMonotonicAndClamped() {
        for (separator in listOf(":", ".", " h ", "")) {
            val pattern = TimeInputPattern.of(separator)
            for (n in 0..4) {
                val display = pattern.formatDigits("7396".take(n))
                val toDisplay = (0..n).map { pattern.digitToDisplayOffset(n, it) }
                assertEquals(toDisplay.distinct().sorted(), toDisplay)
                assertEquals((0..n).toList(), toDisplay.map { pattern.displayToDigitOffset(n, it) })
                for (offset in 0..display.length) {
                    val digitsBefore = display.take(offset).count { it in '0'..'9' }
                    assertEquals(digitsBefore, pattern.displayToDigitOffset(n, offset))
                }
                assertTrue(pattern.digitToDisplayOffset(n, Int.MAX_VALUE) <= display.length)
                assertEquals(0, pattern.displayToDigitOffset(n, Int.MIN_VALUE))
            }
        }
    }

    @Test
    fun pastesOnTheSameClock() {
        assertEquals("1405", to24("14:05"))
        assertEquals("0205", to24("2:05"))
        assertEquals("1405", to24("14.05"))
        assertEquals("1405", to24("14:05:30"))
        assertEquals("1405", to24("2026-12-16T14:05:30Z"))
        // No marker: the field's current period is kept.
        assertEquals(TimeInput("0205", null), to12("2:05"))
        assertEquals(TimeInput("1230", null), to12("12:30"))
        assertEquals(TimeInput("0205", pm), to12("2:05 PM"))
        assertEquals(TimeInput("1205", am), to12("12:05am"))
        assertEquals(TimeInput("0205", pm), to12("12/16/2026, 2:05 PM"))
    }

    @Test
    fun pastesFromTheOtherClock() {
        assertEquals(TimeInput("0205", pm), to12("14:05"))
        assertEquals(TimeInput("1230", am), to12("00:30"))
        assertEquals(TimeInput("1159", pm), to12("23:59"))
        assertEquals("1405", to24("2:05 PM"))
        assertEquals("0005", to24("12:05 AM"))
        assertEquals("1205", to24("12:05 PM"))
        assertEquals("1405", to24("205 PM"))
        assertEquals("1405", to24("0205PM"))
        // Only the hour is known: the input stays incomplete.
        assertEquals("14", to24("2 PM"))
        assertEquals(TimeInput("02", pm), to12("2 PM"))
        assertEquals(TimeInput("0205", pm), to12("14:05 PM"))
    }

    @Test
    fun localizedMarkers() {
        assertEquals("1405", to24("下午2:05", "上午", "下午"))
        assertEquals("0205", to24("今天上午2:05", "上午", "下午"))
        assertEquals("1405", to24("午後2時05分", "午前", "午後"))
        for (spaced in listOf("2:05 p. m.", "2:05\u00A0p.\u00A0m.", "2:05\u202Fp.\u202Fm.", "2:05 P.M.", "2:05 pm")) {
            assertEquals(TimeInput("0205", pm), to12(spaced, "a.\u00A0m.", "p.\u00A0m."), spaced)
        }
        assertEquals(TimeInput("0205", pm), to12("٢:٠٥ م", "ص", "م"))
        assertEquals(TimeInput("0205", am), to12("\u200F٢:٠٥\u00A0ص\u200F", "ص", "م"))
        assertEquals(TimeInput("0205", pm), to12("２：０５ PM"))
        // ASCII markers work next to localized ones.
        assertEquals("1405", to24("2:05 PM", "上午", "下午"))
        // Blank or identical labels carry no information.
        assertEquals(TimeInput("0205", null), to12("2:05 x", "x", "X"))
        assertEquals(TimeInput("0205", null), to12("2:05", " ", "."))
    }

    @Test
    fun markersInsideWordsDoNotCount() {
        assertEquals(TimeInput("0205", null), to12("Amsterdam 2:05"))
        assertEquals(TimeInput("0205", null), to12("2:05 program"))
        assertEquals(TimeInput("0205", null), to12("2:05 يوم", "ص", "م"))
        // The first marker wins.
        assertEquals(TimeInput("0905", am), to12("9:05 AM - 5:00 PM"))
    }

    @Test
    fun bareDigitsAreTakenLikeTyping() {
        assertEquals(TimeInput("1405", null), to12("1405"))
        assertEquals(TimeInput("14", null), to12("14"))
        assertEquals(TimeInput("205", null), to12("205"))
        assertEquals("2", to24("2"))
        assertEquals("140", to24("14:0"))
    }

    @Test
    fun numbersThatAreNotOneTimeAreNotJoined() {
        // Two hours are not an hour and a minute.
        assertEquals("09", to24("9 AM - 10 AM"))
        assertEquals(TimeInput("09", am), to12("9 AM - 10 AM"))
        assertEquals("14", to24("2 PM - 11 PM"))
        assertEquals(TimeInput("02", pm), to12("2 PM - 11 PM"))
        // The number at the marker is the time, not the date before it.
        for (date in listOf("12/16/2026", "2026-12-16", "16.12.2026", "Dec 16, 2026,", "16.12")) {
            assertEquals("14", to24("$date 2 PM"), date)
            assertEquals(TimeInput("02", pm), to12("$date 2 PM"), date)
            assertEquals("1405", to24("$date 205 PM"), date)
        }
        assertEquals("1405", to24("Oct 5, 14.05"))
        assertEquals(TimeInput("0205", pm), to12("Oct 5, 14.05"))
        assertEquals("", to24("1:234 PM"))
        assertEquals(TimeInput("", pm), to12("1:234 PM"))
        for (raw in listOf("1:234", "14 05", "12/16/2026", "2026-12-16", "9-17", "1,405", "Dec 2026", "2026 am")) {
            assertEquals("", to24(raw), raw)
            assertEquals("", to12(raw).digits, raw)
        }
    }

    @Test
    fun aMarkerBelongsToTheTimeNextToIt() {
        assertEquals(TimeInput("0300", pm), to12("2:00 - 3:00 PM"))
        assertEquals("1500", to24("2:00 - 3:00 PM"))
        assertEquals("2230", to24("9 AM, 10:30 PM"))
        assertEquals("0900", to24("上午9:00 下午5:00", "上午", "下午"))
        assertEquals("1405", to24("2026/12/5 下午2:05", "上午", "下午"))
        assertEquals("1405", to24("2026. 12. 5. 오후 2:05", "오전", "오후"))
        assertEquals("1405", to24("2:05:30.250 PM"))
        assertEquals("1405", to24("2:05 (PM)"))
        // German "am" is not a marker of the time further on.
        assertEquals(TimeInput("0205", pm), to12("am 16.12.2026 um 14:05"))
        // Without markers the first time counts, not a UTC offset.
        assertEquals("0900", to24("9:00-17:00"))
        assertEquals("0205", to24("2026-12-16T02:05+00:00"))
    }

    @Test
    fun hourSigns() {
        for (raw in listOf("14h05", "14 h 05", "14H05", "16.12.2026 14h05", "14時05分", "14点05分", "14시 05분")) {
            assertEquals("1405", to24(raw), raw)
            assertEquals(TimeInput("0205", pm), to12(raw), raw)
        }
        assertEquals("1405", to24("5 h 14:05"))
    }

    @Test
    fun dotDatesAreNotTimes() {
        for (pattern in listOf(TimeInputPattern.Dot, colon)) {
            fun digits(raw: String) = pattern.extractInput(raw, is24Hour = true).digits
            for (raw in listOf("16.12.2026 14.05", "16.12.2026 14:05", "16.12 14:05", "16.12.26, 14.05")) {
                assertEquals("1405", digits(raw), raw)
                assertEquals(TimeInput("0205", pm), pattern.extractInput(raw, is24Hour = false), raw)
            }
            assertEquals("1430", digits("16.12 14.30"))
            assertEquals("1430", digits("am 5.12 um 14.30"))
            assertEquals("0900", digits("9.00-10.30"))
            assertEquals("1405", digits("2.05 PM - 3.05 PM"))
            // Either may be the date.
            for (raw in listOf("16.12 14.05", "16.12.2026", "16.12.26")) assertEquals("", digits(raw), raw)
        }
    }

    @Test
    fun blankSeparatorsDoNotJoinNumbers() {
        for (separator in listOf("", " ", "\u00A0")) {
            val pattern = TimeInputPattern.of(separator)
            for (raw in listOf("2026 12 16 14:05", "12 16 14:05", "14:05")) {
                assertEquals("1405", pattern.extractInput(raw, is24Hour = true).digits, raw)
                assertEquals(TimeInput("0205", pm), pattern.extractInput(raw, is24Hour = false), raw)
            }
            assertEquals("", pattern.extractInput("12 16", is24Hour = true).digits)
        }
        assertEquals("1405", TimeInputPattern.of("-").extractInput("2026-12-16 14-05", is24Hour = true).digits)
    }

    @Test
    fun combiningMarksArePartOfAWord() {
        // "Meeting" with a vowel mark right after the letter that is also the PM label.
        val meeting = "2:05 \u0645\u064F\u0642\u0627\u0628\u0644\u0629"
        assertEquals(TimeInput("0205", null), to12(meeting, "\u0635", "\u0645"))
        assertEquals("0205", to24(meeting, "\u0635", "\u0645"))
        for (mark in listOf('\u0301', '\u0903', '\u20DD')) {
            assertEquals(TimeInput("0205", null), to12("2:05 pm$mark"))
            assertEquals(TimeInput("0205", null), to12("2:05 e$mark" + "pm"))
        }
    }

    @Test
    fun contradictoryAndMalformedPastesAreNotConverted() {
        assertEquals(TimeInput("1405", am), to12("14:05 AM"))
        assertEquals(TimeInput("0030", pm), to12("0:30 PM"))
        assertEquals(TimeInput("2500", null), to12("25:00"))
        assertEquals("2400", to24("24:00"))
        assertEquals(TimeInput("", null), to12(""))
        assertEquals(TimeInput("", pm), to12("PM"))
        assertEquals("", to24("noon"))
    }

    @Test
    fun hostilePastesAreBoundedAndCleaned() {
        val megabyte = 1 shl 20
        assertEquals("1111", to24("1".repeat(megabyte)))
        assertEquals("", to24(" ".repeat(64) + "14:05"))
        assertEquals("1405", to24("14:05" + "x".repeat(megabyte)))
        assertEquals(TimeInput("0205", null), to12("2:05" + " ".repeat(60) + "PM"))
        assertEquals("1111", colon.extractDigits("1".repeat(megabyte)))
        assertEquals("1405", to24("2:05 PM", "a".repeat(megabyte), "p".repeat(megabyte)))
        assertEquals("1405", to24("\u202E1\u200E4\u2066:\u00000\u00075\u2069"))
        assertEquals("", to24("\uD835\uDFCF\uD800²③Ⅻ"))
        val display = colon.formatDigits("\u202E14\u2066:05")
        assertEquals("14:05", display)
    }
}
