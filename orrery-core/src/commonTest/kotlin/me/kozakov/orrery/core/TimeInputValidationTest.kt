package me.kozakov.orrery.core

import kotlinx.datetime.LocalTime
import me.kozakov.orrery.ExperimentalOrreryApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

@OptIn(ExperimentalOrreryApi::class)
class TimeInputValidationTest {
    private val min = LocalTime(9, 0)
    private val max = LocalTime(17, 30)

    private fun valid(
        hour: Int,
        minute: Int,
    ) = TimeInputValidation.Valid(LocalTime(hour, minute))

    @Test
    fun emptyAndIncomplete() {
        for (is24Hour in listOf(true, false)) {
            assertEquals(TimeInputValidation.Empty, validateTimeInput("", is24Hour, DayPeriod.Pm))
            assertEquals(TimeInputValidation.Incomplete(1, 4), validateTimeInput("9", is24Hour))
            assertEquals(TimeInputValidation.Incomplete(3, 4), validateTimeInput("093", is24Hour))
        }
    }

    @Test
    fun twentyFourHourClock() {
        assertEquals(valid(0, 0), validateTimeInput("0000", is24Hour = true))
        assertEquals(valid(23, 59), validateTimeInput("2359", is24Hour = true))
        assertEquals(TimeInputValidation.InvalidTime, validateTimeInput("2400", is24Hour = true))
        assertEquals(TimeInputValidation.InvalidTime, validateTimeInput("1260", is24Hour = true))
        // The period is ignored.
        assertEquals(valid(2, 5), validateTimeInput("0205", is24Hour = true, period = DayPeriod.Pm))
    }

    @Test
    fun twelveHourClock() {
        fun check(
            digits: String,
            period: DayPeriod?,
        ) = validateTimeInput(digits, is24Hour = false, period = period)

        assertEquals(valid(0, 0), check("1200", DayPeriod.Am))
        assertEquals(valid(12, 0), check("1200", DayPeriod.Pm))
        assertEquals(valid(1, 5), check("0105", DayPeriod.Am))
        assertEquals(valid(13, 5), check("0105", DayPeriod.Pm))
        assertEquals(valid(11, 59), check("1159", DayPeriod.Am))
        assertEquals(valid(23, 59), check("1159", DayPeriod.Pm))
        for (period in listOf(null, DayPeriod.Am, DayPeriod.Pm)) {
            for (digits in listOf("0030", "1300", "0160", "9999")) {
                assertEquals(TimeInputValidation.InvalidTime, check(digits, period), "$digits $period")
            }
        }
    }

    @Test
    fun missingPeriodIsNeverAssumed() {
        for (digits in listOf("0205", "1200", "1159")) {
            assertEquals(TimeInputValidation.MissingPeriod, validateTimeInput(digits, is24Hour = false))
        }
        // Reported before the bounds, which depend on the period.
        assertEquals(
            TimeInputValidation.MissingPeriod,
            validateTimeInput("0800", is24Hour = false, minTime = min, maxTime = max),
        )
    }

    @Test
    fun boundsAreInclusive() {
        fun check(digits: String) = validateTimeInput(digits, is24Hour = true, minTime = min, maxTime = max)

        assertEquals(TimeInputValidation.OutOfRange(LocalTime(8, 59), min, max), check("0859"))
        assertEquals(valid(9, 0), check("0900"))
        assertEquals(valid(17, 30), check("1730"))
        assertEquals(TimeInputValidation.OutOfRange(LocalTime(17, 31), min, max), check("1731"))
        assertEquals(TimeInputValidation.InvalidTime, check("2400"))
        assertEquals(valid(9, 0), validateTimeInput("0900", is24Hour = true, minTime = min, maxTime = min))
        assertEquals(
            TimeInputValidation.OutOfRange(LocalTime(20, 0), null, max),
            validateTimeInput("0800", is24Hour = false, period = DayPeriod.Pm, maxTime = max),
        )
        assertFailsWith<IllegalArgumentException> {
            validateTimeInput("", is24Hour = true, minTime = max, maxTime = min)
        }
    }

    @Test
    fun foreignBuffersAreInvalid() {
        for (bad in listOf(
            "14:05",
            "14055",
            "1a",
            "\u0661\u0664",
            "\uFF11",
            "\u0000",
            "\u202E1405",
            "1".repeat(1 shl 20),
        )) {
            assertEquals(TimeInputValidation.InvalidTime, validateTimeInput(bad, is24Hour = true))
            assertEquals(TimeInputValidation.InvalidTime, validateTimeInput(bad, is24Hour = false))
        }
    }

    @Test
    fun resultsAreValues() {
        val results =
            listOf(
                TimeInputValidation.Empty,
                TimeInputValidation.Incomplete(1, 4),
                TimeInputValidation.InvalidTime,
                TimeInputValidation.MissingPeriod,
                TimeInputValidation.OutOfRange(min, null, null),
                TimeInputValidation.Valid(min),
            )
        assertEquals(results.size, results.toSet().size)
        assertEquals(TimeInputValidation.Valid(min).hashCode(), TimeInputValidation.Valid(min).hashCode())
        assertNotEquals(TimeInputValidation.OutOfRange(min, min, null), TimeInputValidation.OutOfRange(min, null, min))
        assertEquals("Incomplete(digitsEntered=1, expectedDigits=4)", TimeInputValidation.Incomplete(1, 4).toString())
    }
}
