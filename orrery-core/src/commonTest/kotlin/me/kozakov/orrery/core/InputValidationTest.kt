package me.kozakov.orrery.core

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@OptIn(ExperimentalOrreryApi::class)
class InputValidationTest {
    private val eu = DateInputPattern.European
    private val min = LocalDate(2026, 1, 1)
    private val max = LocalDate(2026, 12, 31)

    @Test
    fun dateValidationOrder() {
        val sundays = DisabledDates { daysOfWeek(DayOfWeek.SUNDAY) }

        fun check(digits: String) = validateDateInput(digits, eu, min, max, sundays)

        assertEquals(DateInputValidation.Empty, check(""))
        assertEquals(DateInputValidation.Incomplete(3, 8), check("161"))
        assertEquals(DateInputValidation.InvalidDate, check("31022026"))
        assertEquals(DateInputValidation.OutOfRange(LocalDate(2025, 12, 31), min, max), check("31122025"))
        assertEquals(DateInputValidation.OutOfRange(LocalDate(2027, 1, 1), min, max), check("01012027"))
        // 2026-12-20 is a Sunday.
        assertEquals(DateInputValidation.Disabled(LocalDate(2026, 12, 20)), check("20122026"))
        assertEquals(DateInputValidation.Valid(LocalDate(2026, 12, 16)), check("16122026"))
        // Bounds are inclusive.
        assertEquals(DateInputValidation.Valid(min), check("01012026"))
        assertEquals(DateInputValidation.Valid(max), check("31122026"))
    }

    @Test
    fun dateValidationRejectsForeignBuffers() {
        assertEquals(DateInputValidation.InvalidDate, validateDateInput("16.12.2026", eu))
        assertEquals(DateInputValidation.InvalidDate, validateDateInput("161220261", eu))
        assertEquals(DateInputValidation.InvalidDate, validateDateInput("16a", eu))
        assertEquals(DateInputValidation.InvalidDate, validateDateInput("１６", eu))
        assertEquals(DateInputValidation.Valid(LocalDate(2026, 12, 16)), validateDateInput("16122026", eu))
    }

    @Test
    fun disabledDatePredicatesRunOnlyForCompleteInRangeDates() {
        var calls = 0
        val disabled =
            DisabledDates {
                predicate {
                    calls++
                    false
                }
            }
        for (digits in listOf("", "1", "1612202", "31022026", "01012099", "16.12.2026")) {
            validateDateInput(digits, eu, min, max, disabled)
        }
        assertEquals(0, calls)
        assertEquals(
            DateInputValidation.Valid(LocalDate(2026, 12, 16)),
            validateDateInput("16122026", eu, min, max, disabled),
        )
        assertEquals(1, calls)
    }

    @Test
    fun monthValidationOrder() {
        val pattern = MonthInputPattern.MmYy
        val minMonth = YearMonth(2026, 1)
        val maxMonth = YearMonth(2030, 12)

        fun check(digits: String) = validateMonthInput(digits, pattern, minMonth, maxMonth)

        assertEquals(MonthInputValidation.Empty, check(""))
        assertEquals(MonthInputValidation.Incomplete(2, 4), check("12"))
        assertEquals(MonthInputValidation.InvalidMonth, check("1326"))
        assertEquals(MonthInputValidation.InvalidMonth, check("12/26"))
        assertEquals(MonthInputValidation.OutOfRange(YearMonth(2025, 12), minMonth, maxMonth), check("1225"))
        assertEquals(MonthInputValidation.OutOfRange(YearMonth(2031, 1), minMonth, maxMonth), check("0131"))
        assertEquals(MonthInputValidation.Valid(YearMonth(2026, 12)), check("1226"))
        assertEquals(MonthInputValidation.Valid(YearMonth(2099, 1)), validateMonthInput("0199", pattern))
    }

    @Test
    fun resultEqualityAndToString() {
        val date = LocalDate(2026, 12, 16)
        assertEquals(DateInputValidation.Valid(date).hashCode(), DateInputValidation.Valid(date).hashCode())
        assertNotEquals<DateInputValidation>(DateInputValidation.Valid(date), DateInputValidation.Disabled(date))
        assertNotEquals(DateInputValidation.OutOfRange(date, null, max), DateInputValidation.OutOfRange(date, min, max))
        assertNotEquals(DateInputValidation.Incomplete(3, 8), DateInputValidation.Incomplete(4, 8))
        assertEquals("Valid(date=2026-12-16)", DateInputValidation.Valid(date).toString())
        assertEquals(
            "OutOfRange(date=2026-12-16, minDate=null, maxDate=2026-12-31)",
            DateInputValidation.OutOfRange(date, null, max).toString(),
        )
        assertEquals("Incomplete(digitsEntered=3, expectedDigits=8)", DateInputValidation.Incomplete(3, 8).toString())
        assertEquals("Disabled(date=2026-12-16)", DateInputValidation.Disabled(date).toString())
        val month = YearMonth(2026, 12)
        assertEquals(MonthInputValidation.Valid(month), MonthInputValidation.Valid(month))
        assertEquals("Valid(month=2026-12)", MonthInputValidation.Valid(month).toString())
        assertEquals(
            "OutOfRange(month=2026-12, minMonth=null, maxMonth=null)",
            MonthInputValidation.OutOfRange(month, null, null).toString(),
        )
        assertEquals(MonthInputValidation.Incomplete(1, 6).hashCode(), MonthInputValidation.Incomplete(1, 6).hashCode())
    }
}
