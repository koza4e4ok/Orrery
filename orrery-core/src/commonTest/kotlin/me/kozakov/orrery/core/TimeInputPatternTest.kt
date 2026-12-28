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
        for (raw in listOf("14:05", "14.05", "14\uFF1A05", "14:05:30", "  14:05\n", "\u00A014:05\u202F")) {
            assertEquals("1405", to24(raw), raw)
        }
        assertEquals("0205", to24("2:05"))
        assertEquals("0205", to24("2.05"))
        // No marker: the field's current period is kept.
        assertEquals(TimeInput("0205", null), to12("2:05"))
        assertEquals(TimeInput("0205", null), to12("2.05"))
        assertEquals(TimeInput("1230", null), to12("12:30"))
        for (raw in listOf("2:05 PM", "2.05 pm", "2:05:30 PM", "PM 2:05", " 2:05PM\t")) {
            assertEquals(TimeInput("0205", pm), to12(raw), raw)
        }
        assertEquals(TimeInput("1205", am), to12("12:05am"))
    }

    @Test
    fun pastesFromTheOtherClock() {
        assertEquals(TimeInput("0205", pm), to12("14:05"))
        assertEquals(TimeInput("1230", am), to12("00:30"))
        assertEquals(TimeInput("1159", pm), to12("23:59"))
        assertEquals("1405", to24("2:05 PM"))
        assertEquals("0005", to24("12:05 AM"))
        assertEquals("1205", to24("12:05 PM"))
        // Only the hour is known: the input stays incomplete.
        assertEquals("14", to24("2 PM"))
        assertEquals(TimeInput("02", pm), to12("2 PM"))
        assertEquals(TimeInput("0205", pm), to12("14:05 PM"))
    }

    @Test
    fun localizedMarkers() {
        for (raw in listOf("下午2:05", "下午 2:05", "下午2点05分", "下午2點05分", "2:05 PM")) {
            assertEquals("1405", to24(raw, "上午", "下午"), raw)
            assertEquals(TimeInput("0205", pm), to12(raw, "上午", "下午"), raw)
        }
        for (raw in listOf("午後2:05", "午後2時05分", "午後2時05分30秒", "2時05分 PM")) {
            assertEquals("1405", to24(raw, "午前", "午後"), raw)
            assertEquals(TimeInput("0205", pm), to12(raw, "午前", "午後"), raw)
        }
        assertEquals("1405", to24("오후 2시 05분", "오전", "오후"))
        assertEquals("14", to24("午後2時", "午前", "午後"))
        for (spaced in listOf("2:05 p. m.", "2:05\u00A0p.\u00A0m.", "2:05\u202Fp.\u202Fm.", "2:05 P.M.", "2:05 pm")) {
            assertEquals(TimeInput("0205", pm), to12(spaced, "a.\u00A0m.", "p.\u00A0m."), spaced)
            assertEquals("1405", to24(spaced), spaced)
        }
        assertEquals("1405", to24("2:05 nachm.", "vorm.", "nachm."))
        assertEquals(TimeInput("0205", am), to12("2:05 vorm.", "vorm.", "nachm."))
        assertEquals(TimeInput("0205", pm), to12("٢:٠٥ م", "ص", "م"))
        assertEquals("1405", to24("٢:٠٥ م", "ص", "م"))
        assertEquals(TimeInput("0205", am), to12("\u200F٢:٠٥\u00A0ص\u200F", "ص", "م"))
        assertEquals(TimeInput("0205", pm), to12("２：０５ PM"))
        assertEquals("1405", to24("１４：０５"))
        // Blank or identical labels carry no information.
        assertNotATime("2:05 x", "x", "X")
        assertEquals(TimeInput("0205", null), to12("2:05", " ", "."))
    }

    @Test
    fun bareDigitsAreTakenLikeTyping() {
        for (raw in listOf("1405", "14", "205", "2", "１４０５", "١٤٠٥", " 1405\n")) {
            val digits = colon.extractDigits(raw)
            assertEquals(TimeInput(digits, null), to12(raw), raw)
            assertEquals(digits, to24(raw), raw)
        }
        // Not a complete time, and more digits than a time has: a compact date.
        for (raw in listOf("14:0", "14050", "20261216")) assertNotATime(raw)
    }

    @Test
    fun hourSigns() {
        for (raw in listOf("14h05", "14 h 05", "14H05", "14時05分", "14时05分", "14点05分", "14시 05분", "14時05分30秒")) {
            assertEquals("1405", to24(raw), raw)
            assertEquals(TimeInput("0205", pm), to12(raw), raw)
        }
        for (raw in listOf("14h", "14時", "14:05分", "14h05h", "14h05:30", "14時05:30", "14時05 30")) assertNotATime(raw)
    }

    @Test
    fun datesAreNotTimes() {
        val dates =
            listOf(
                "12/16/2026",
                "2026-12-16",
                "16.12.2026",
                "14.05.2026",
                "16.12.26",
                "16.12. 2026",
                "16. 12",
                "16.12.",
                "2026. 12. 5.",
                "2026:12:16",
                "2026 12 16",
                "12 16",
                "14 05",
                "Dec 5",
                "Dec 2026",
                "Dec 2026 PM",
                "2026 am",
                "2026 PM",
                "16.12. PM",
                "am 16.12.2026",
                // Seconds after a dot or a year without its century.
                "14.05.30",
                "14:05.30",
                "14.05:30",
            )
        for (raw in dates) assertNotATime(raw)
    }

    @Test
    fun aTimeNextToADateIsNotSearchedFor() {
        for (date in listOf(
            "12/16/2026",
            "2026-12-16",
            "16.12.2026",
            "16.12.26,",
            "16.12",
            "Dec 5,",
            "Dec 16, 2026,",
            "5 h",
        )) {
            for (time in listOf("14:05", "14.05", "14h05", "2 PM", "205 PM", "2:05 PM")) {
                assertNotATime("$date $time")
                assertNotATime("$time $date")
            }
        }
        for (raw in listOf(
            "2026-12-16T14:05",
            "2026-12-16T14:05:30Z",
            "2026-12-16T02:05+00:00",
            "14:05Z",
        )) {
            assertNotATime(raw)
        }
        for (raw in listOf(
            "am 16.12.2026 um 14:05",
            "am 5.12 um 14.30",
            "2026 12 16 14:05",
            "12 16 14:05",
        )) {
            assertNotATime(raw)
        }
        for (raw in listOf("16.12 下午2:05", "Dec 5, 2026 下午2:05", "16.12 下午2.05", "2026/12/5 下午2:05")) {
            assertNotATime(raw, "上午", "下午")
        }
        for (raw in listOf("16.12 午後2:05", "16.12 午後2時05分")) assertNotATime(raw, "午前", "午後")
        assertNotATime("2026. 12. 5. 오후 2:05", "오전", "오후")
    }

    @Test
    fun severalTimesAreNotOneTime() {
        val several =
            listOf(
                "9 AM - 10 AM",
                "2 PM - 11 PM",
                "9:05 AM - 5:00 PM",
                "2:00 - 3:00 PM",
                "9 AM, 10:30 PM",
                "9:00-17:00",
                "9.00-10.30",
                "2.05 PM - 3.05 PM",
                "9-17",
                "9h 10h",
                "9時 10時",
                "9点 10点",
                "9시 10시",
                "2h 14h05",
                "2時 14時05分",
                "2点 14点05分",
                "5 h 14.05",
                "5 h 14:05",
                "2h 14.05 PM",
                "9:00 10:00",
            )
        for (raw in several) assertNotATime(raw)
        for (raw in listOf("上午9:00 下午5:00", "9:00 下午2:05", "9:00 下午5:00")) assertNotATime(raw, "上午", "下午")
        assertNotATime("9:00 午後5:00", "午前", "午後")
    }

    @Test
    fun wordsAroundATimeAreNotSkipped() {
        val words =
            listOf(
                "Amsterdam 2:05",
                "2:05 program",
                "at 2:05 PM",
                "2:05 PM sharp",
                "Room 5",
                "noon",
                "PM",
                "a.m.",
                "2:05 (PM)",
                "(2:05)",
                "2:05.",
                "-2:05",
                "AM 2:05 PM",
                "2:05 PM PM",
                "a 2:05 m",
                "2:05 .PM",
            )
        for (raw in words) assertNotATime(raw)
        assertNotATime("今天上午2:05", "上午", "下午")
        assertNotATime("2:05 يوم", "ص", "م")
        // "Meeting" with a vowel mark right after the letter that is also the PM label.
        assertNotATime("2:05 \u0645\u064F\u0642\u0627\u0628\u0644\u0629", "\u0635", "\u0645")
        for (mark in listOf('\u0301', '\u0903', '\u20DD')) {
            assertNotATime("2:05 pm$mark")
            assertNotATime("2:05 e$mark" + "pm")
        }
    }

    @Test
    fun otherSeparators() {
        assertEquals("1405", TimeInputPattern.Dot.extractInput("14:05", is24Hour = true).digits)
        assertEquals("1405", TimeInputPattern.Dot.extractInput("14.05", is24Hour = true).digits)
        val dash = TimeInputPattern.of(" - ")
        for (raw in listOf(
            "14-05",
            "14 - 05",
            "2-05 PM",
        )) {
            assertEquals("1405", dash.extractInput(raw, is24Hour = true).digits, raw)
        }
        assertNotATime("14-05")
        for (raw in listOf("14-05-30", "2026-12-16 14-05")) assertNotATime(raw, pattern = dash)
        // A blank separator does not join numbers.
        for (separator in listOf("", " ", "\u00A0")) {
            val pattern = TimeInputPattern.of(separator)
            assertEquals("1405", pattern.extractInput("14:05", is24Hour = true).digits)
            for (raw in listOf("14 05", "12 16 14:05")) assertNotATime(raw, pattern = pattern)
        }
    }

    @Test
    fun contradictoryAndMalformedPastesAreNotConverted() {
        assertEquals(TimeInput("1405", am), to12("14:05 AM"))
        assertEquals("1405", to24("14:05 AM"))
        assertEquals(TimeInput("0030", pm), to12("0:30 PM"))
        assertEquals(TimeInput("2500", null), to12("25:00"))
        assertEquals("2400", to24("24:00"))
        for (raw in listOf(
            "",
            " ",
            ":",
            "14:",
            ":05",
            "1:234",
            "1:234 PM",
            "1,405",
            "14:05:99",
            "14:05:3",
            "14:05:30.250",
        )) {
            assertNotATime(raw)
        }
        for (raw in listOf("205 PM", "0205PM", "14::05", "14:05:30:15")) assertNotATime(raw)
    }

    @Test
    fun hostilePastesAreBoundedAndCleaned() {
        val megabyte = 1 shl 20
        // The longest text that is read; one more character and nothing is, even where the start is a time.
        assertEquals("1405", to24("14:05" + " ".repeat(59)))
        for (tail in listOf(" ".repeat(60), " ".repeat(60) + "PM", " ".repeat(59) + "- 15:00", "x".repeat(megabyte))) {
            assertNotATime("14:05$tail")
        }
        assertNotATime("1405" + " ".repeat(60) + "2026")
        assertNotATime("1".repeat(megabyte))
        assertNotATime(" ".repeat(64) + "14:05")
        assertEquals("1111", colon.extractDigits("1".repeat(megabyte)))
        assertEquals("1405", to24("2:05 PM", "a".repeat(megabyte), "p".repeat(megabyte)))
        assertEquals("1405", to24("\u202E1\u200E4\u2066:\u00000\u00075\u2069"))
        assertNotATime("\uD835\uDFCF\uD800²③Ⅻ")
        val display = colon.formatDigits("\u202E14\u2066:05")
        assertEquals("14:05", display)
    }

    /** [raw] gives neither digits nor a period on either clock. */
    private fun assertNotATime(
        raw: String,
        amLabel: String = "AM",
        pmLabel: String = "PM",
        pattern: TimeInputPattern? = null,
    ) {
        for (tested in pattern?.let(::listOf) ?: listOf(colon, TimeInputPattern.Dot)) {
            for (is24Hour in listOf(true, false)) {
                assertEquals(TimeInput("", null), tested.extractInput(raw, is24Hour, amLabel, pmLabel), raw.take(80))
            }
        }
    }
}
