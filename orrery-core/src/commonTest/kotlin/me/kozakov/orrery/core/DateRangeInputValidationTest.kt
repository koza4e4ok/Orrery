package me.kozakov.orrery.core

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import me.kozakov.orrery.ExperimentalOrreryApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotEquals

@OptIn(ExperimentalOrreryApi::class)
class DateRangeInputValidationTest {
    private val eu = DateInputPattern.European
    private val min = LocalDate(2026, 1, 1)
    private val max = LocalDate(2026, 12, 31)
    private val sundays = DisabledDates { daysOfWeek(DayOfWeek.SUNDAY) }

    private fun december(day: Int) = LocalDate(2026, 12, day)

    private fun check(
        start: String,
        end: String,
        disabled: DisabledDates = DisabledDates.None,
        disallowInside: Boolean = false,
        minDays: Int = 1,
        maxDays: Int? = null,
    ) = validateDateRangeInput(start, end, eu, min, max, disabled, disallowInside, minDays, maxDays)

    @Test
    fun emptyAndPartialEnds() {
        val valid = DateInputValidation.Valid(december(16))
        val empty = DateInputValidation.Empty
        val incomplete = DateInputValidation.Incomplete(3, 8)
        assertEquals(DateRangeInputValidation.Empty, check("", ""))
        assertEquals(DateRangeInputValidation.Partial(valid, empty), check("16122026", ""))
        assertEquals(DateRangeInputValidation.Partial(empty, valid), check("", "16122026"))
        assertEquals(DateRangeInputValidation.Partial(incomplete, empty), check("161", ""))
        assertEquals(DateRangeInputValidation.Partial(valid, incomplete), check("16122026", "181"))
    }

    @Test
    fun wrongEndWinsOverUnfinishedEnd() {
        val invalid = DateInputValidation.InvalidDate
        val outOfRange = DateInputValidation.OutOfRange(LocalDate(2027, 1, 1), min, max)
        val sunday = DateInputValidation.Disabled(december(20))
        val valid = DateInputValidation.Valid(december(16))
        assertEquals(
            DateRangeInputValidation.InvalidEndpoint(invalid, DateInputValidation.Empty),
            check("31022026", ""),
        )
        assertEquals(
            DateRangeInputValidation.InvalidEndpoint(DateInputValidation.Incomplete(1, 8), outOfRange),
            check("1", "01012027"),
        )
        assertEquals(DateRangeInputValidation.InvalidEndpoint(valid, sunday), check("16122026", "20122026", sundays))
        // The start is after the end as well, but a wrong end is reported first.
        assertEquals(DateRangeInputValidation.InvalidEndpoint(outOfRange, valid), check("01012027", "16122026"))
    }

    @Test
    fun endBeforeStartWinsOverLengthAndDisabledDays() {
        assertEquals(
            DateRangeInputValidation.EndBeforeStart(december(22), december(18)),
            check("22122026", "18122026", sundays, disallowInside = true, minDays = 3, maxDays = 4),
        )
    }

    @Test
    fun lengthCountsBothEnds() {
        val d16 = december(16)
        assertEquals(DateRangeInputValidation.Valid(d16, d16), check("16122026", "16122026", maxDays = 1))
        assertEquals(
            DateRangeInputValidation.RangeTooShort(d16, d16, 1, 2),
            check("16122026", "16122026", minDays = 2),
        )
        assertEquals(DateRangeInputValidation.Valid(d16, december(17)), check("16122026", "17122026", minDays = 2))
        assertEquals(
            DateRangeInputValidation.RangeTooLong(d16, december(17), 2, 1),
            check("16122026", "17122026", maxDays = 1),
        )
        // Exactly three days allowed.
        assertIs<DateRangeInputValidation.RangeTooShort>(check("16122026", "17122026", minDays = 3, maxDays = 3))
        assertIs<DateRangeInputValidation.Valid>(check("16122026", "18122026", minDays = 3, maxDays = 3))
        assertIs<DateRangeInputValidation.RangeTooLong>(check("16122026", "19122026", minDays = 3, maxDays = 3))
        // The bounds are inclusive.
        assertEquals(DateRangeInputValidation.Valid(min, max), check("01012026", "31122026", maxDays = 365))
    }

    @Test
    fun disabledDaysInsideCountOnlyWhenDisallowed() {
        val start = december(18)
        val end = december(28)
        assertEquals(DateRangeInputValidation.Valid(start, end), check("18122026", "28122026", sundays))
        // The first of two Sundays.
        assertEquals(
            DateRangeInputValidation.ContainsDisabled(start, end, december(20)),
            check("18122026", "28122026", sundays, disallowInside = true),
        )
        // The days next to the ends are inside, too.
        assertIs<DateRangeInputValidation.ContainsDisabled>(
            check("19122026", "21122026", sundays, disallowInside = true),
        )
        assertIs<DateRangeInputValidation.Valid>(check("18122026", "19122026", sundays, disallowInside = true))
        assertIs<DateRangeInputValidation.Valid>(
            check("18122026", "28122026", DisabledDates.None, disallowInside = true),
        )
    }

    @Test
    fun insideIsScannedLastAndOnce() {
        val seen = mutableListOf<LocalDate>()
        val recorder =
            DisabledDates {
                predicate {
                    seen += it
                    false
                }
            }

        fun seenFor(
            start: String,
            end: String,
            minDays: Int = 1,
            maxDays: Int? = null,
        ): List<LocalDate> {
            seen.clear()
            check(start, end, recorder, disallowInside = true, minDays = minDays, maxDays = maxDays)
            return seen.toList()
        }

        assertEquals(listOf(16, 18, 17).map(::december), seenFor("16122026", "18122026"))
        assertEquals(listOf(16, 16).map(::december), seenFor("16122026", "16122026"))
        assertEquals(2, seenFor("18122026", "01122026").size)
        assertEquals(2, seenFor("16122026", "18122026", minDays = 4).size)
        assertEquals(2, seenFor("01012026", "31122026", maxDays = 364).size)
    }

    @Test
    fun widestRangeCountsWithoutOverflow() {
        val result = validateDateRangeInput("01010001", "31129999", eu, maxRangeDays = 7)
        assertEquals(3_652_059, assertIs<DateRangeInputValidation.RangeTooLong>(result).actualDays)
        assertIs<DateRangeInputValidation.Valid>(
            validateDateRangeInput("31129999", "31129999", eu, disabledDates = sundays, disallowDisabledInRange = true),
        )
    }

    @Test
    fun foreignBuffersAreInvalidEnds() {
        for (bad in listOf(
            "1".repeat(1 shl 20),
            "16.12.2026",
            "\u0661\u0666",
            "\u0000",
            "\u202E16122026",
            "-1612202",
        )) {
            assertEquals(
                DateRangeInputValidation.InvalidEndpoint(DateInputValidation.InvalidDate, DateInputValidation.Empty),
                check(bad, ""),
            )
        }
    }

    @Test
    fun contradictoryLimitsAreRejected() {
        assertFailsWith<IllegalArgumentException> { check("", "", minDays = 0) }
        assertFailsWith<IllegalArgumentException> { check("", "", minDays = 3, maxDays = 2) }
    }

    @Test
    fun resultsAreValues() {
        val a = december(1)
        val b = december(2)
        val results =
            listOf(
                DateRangeInputValidation.Empty,
                DateRangeInputValidation.Partial(DateInputValidation.Empty, DateInputValidation.Valid(a)),
                DateRangeInputValidation.InvalidEndpoint(DateInputValidation.Empty, DateInputValidation.InvalidDate),
                DateRangeInputValidation.EndBeforeStart(b, a),
                DateRangeInputValidation.RangeTooShort(a, b, 2, 3),
                DateRangeInputValidation.RangeTooLong(a, b, 2, 1),
                DateRangeInputValidation.ContainsDisabled(a, b, a),
                DateRangeInputValidation.Valid(a, b),
            )
        assertEquals(results.size, results.toSet().size)
        assertEquals(DateRangeInputValidation.Valid(a, b).hashCode(), DateRangeInputValidation.Valid(a, b).hashCode())
        assertNotEquals(DateRangeInputValidation.Valid(a, b), DateRangeInputValidation.Valid(a, a))
        assertEquals("Valid(start=2026-12-01, end=2026-12-02)", results.last().toString())
        assertEquals(a..b, DateRangeInputValidation.Valid(a, b).range)
    }
}
