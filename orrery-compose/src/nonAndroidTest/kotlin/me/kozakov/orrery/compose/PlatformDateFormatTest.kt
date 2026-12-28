package me.kozakov.orrery.compose

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.core.DateInputPattern
import me.kozakov.orrery.core.MonthInputPattern
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Platform formatter contract on Desktop, iOS and Web, independent of the host locale. */
@OptIn(ExperimentalOrreryApi::class)
class PlatformDateFormatTest {
    @Test
    fun monthNamesAreDistinctAndNonBlank() {
        val full = Month.entries.map { PlatformDateFormat.monthName(it, short = false) }
        val short = Month.entries.map { PlatformDateFormat.monthName(it, short = true) }
        assertTrue(full.none { it.isBlank() } && short.none { it.isBlank() }, "$full / $short")
        assertEquals(12, full.toSet().size, full.toString())
        assertEquals(12, short.toSet().size, short.toString())
    }

    @Test
    fun weekdayNamesAreDistinctAndNonBlank() {
        val short = DayOfWeek.entries.map { PlatformDateFormat.weekdayName(it, narrow = false) }
        val narrow = DayOfWeek.entries.map { PlatformDateFormat.weekdayName(it, narrow = true) }
        assertTrue(short.none { it.isBlank() } && narrow.none { it.isBlank() }, "$short / $narrow")
        assertEquals(7, short.toSet().size, short.toString())
        val full = DayOfWeek.entries.map { PlatformDateFormat.weekdayFullName(it) }
        assertTrue(full.none { it.isBlank() }, full.toString())
        assertEquals(7, full.toSet().size, full.toString())
        assertTrue(full.zip(short).all { (f, s) -> f.length >= s.length }, "$full / $short")
    }

    @Test
    fun firstDayOfWeekIsSundayMondayOrSaturday() {
        val first = PlatformDateFormat.firstDayOfWeek()
        assertTrue(first in setOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.SATURDAY), first.toString())
    }

    @Test
    fun datesIncludeTheYear() {
        val date = LocalDate(2026, 7, 15)
        for (style in DateFormattingStyle.entries) {
            val text = PlatformDateFormat.formatDate(date, style)
            assertTrue("2026" in text, "$style: $text")
        }
        val title = PlatformDateFormat.yearMonthTitle(YearMonth(2026, Month.JULY))
        assertTrue("2026" in title, title)
        val header = PlatformDateFormat.dayHeader(date)
        assertTrue(header.isNotBlank() && "2026" !in header, header)
    }

    @Test
    fun fullDatesAddTheWeekdayToLongDates() {
        // Day cells announce the Full style (#89 task 13): it must carry more than the Long date.
        val date = LocalDate(2026, 7, 15)
        val long = PlatformDateFormat.formatDate(date, DateFormattingStyle.Long)
        val full = PlatformDateFormat.formatDate(date, DateFormattingStyle.Full)
        assertNotEquals(long, full)
        assertTrue(full.length > long.length, "$long / $full")
    }

    @Test
    fun earlyYearsAreNotShiftedIntoTheTwentiethCentury() {
        val text = PlatformDateFormat.formatDate(LocalDate(42, 3, 1), DateFormattingStyle.Long)
        assertTrue("42" in text && "1942" !in text, text)
    }

    @Test
    fun inputPatternRoundTrips() {
        val pattern = PlatformDateFormat.inputDatePattern()
        for (field in listOf("yyyy", "MM", "dd")) {
            assertTrue(field in pattern, "$field in $pattern")
        }
        val input = DateInputPattern.parse(pattern)
        for (date in listOf(LocalDate(2026, 11, 22), LocalDate(1999, 1, 5))) {
            assertEquals(date, input.parse(input.extractDigits(input.format(date))), pattern)
        }
    }

    @Test
    fun monthInputPatternRoundTrips() {
        val pattern = PlatformDateFormat.inputMonthPattern()
        for (field in listOf("yyyy", "MM")) {
            assertTrue(field in pattern, "$field in $pattern")
        }
        assertTrue("d" !in pattern.filter { it.isLetter() && it.code < 128 }, pattern)
        val input = MonthInputPattern.parse(pattern)
        for (month in listOf(YearMonth(2026, 11), YearMonth(1999, 1))) {
            assertEquals(month, input.parse(input.extractDigits(input.format(month))), pattern)
        }
    }

    @Test
    fun hourClockFollowsTheLocale() {
        assertEquals(false, is24HourClock("en-US"))
        assertEquals(true, is24HourClock("de-DE"))
        // The current locale resolves without throwing; its value depends on the host.
        PlatformDateFormat.is24HourClock()
    }

    @Test
    fun formatsTimeOfDayForTheLocale() {
        // Newer CLDR data puts a narrow no-break space before AM/PM.
        fun time(
            hour: Int,
            minute: Int,
            is24Hour: Boolean,
            tag: String,
        ) = formatTime(hour, minute, is24Hour, tag).replace('\u202F', ' ').replace('\u00A0', ' ')
        assertEquals("2:05 PM", time(14, 5, is24Hour = false, tag = "en-US"))
        assertEquals("12:00 AM", time(0, 0, is24Hour = false, tag = "en-US"))
        assertEquals("14:05", time(14, 5, is24Hour = true, tag = "en-US"))
        assertEquals("00:00", time(0, 0, is24Hour = true, tag = "de-DE"))
        val zh = time(14, 5, is24Hour = false, tag = "zh-CN")
        assertTrue("下午" in zh && "2:05" in zh && "PM" !in zh, zh)
        // The current locale resolves without throwing; its value depends on the host.
        PlatformDateFormat.formatTime(9, 30, is24Hour = false)
    }

    @Test
    fun timePeriodFormatFollowsTheLocale() {
        // Newer CLDR data uses no-break spaces inside the labels.
        fun format(tag: String) =
            timePeriodFormat(tag).let {
                it.copy(
                    amLabel = it.amLabel.replace('\u202F', ' ').replace('\u00A0', ' '),
                    pmLabel = it.pmLabel.replace('\u202F', ' ').replace('\u00A0', ' '),
                )
            }
        assertEquals(TimePeriodFormat("AM", "PM", DayPeriodPosition.Trailing, ":"), format("en-US"))
        assertEquals(TimePeriodFormat("上午", "下午", DayPeriodPosition.Leading, ":"), format("zh-CN"))
        assertEquals(TimePeriodFormat("午前", "午後", DayPeriodPosition.Leading, ":"), format("ja-JP"))
        assertEquals(TimePeriodFormat("a. m.", "p. m.", DayPeriodPosition.Trailing, ":"), format("es-ES"))
        assertEquals("ص" to "م", format("ar-EG").let { it.amLabel to it.pmLabel })
        // The current locale resolves without throwing; its value depends on the host.
        PlatformDateFormat.timePeriodFormat()
    }

    @Test
    fun dayHeadersUseTheLocaleOrder() {
        val date = LocalDate(2026, 11, 14)
        assertEquals("Sat, Nov 14", dayHeader(date, "en-US").replace('\u00A0', ' '))
        assertEquals("сб, 14 лист.", dayHeader(date, "uk-UA").replace('\u00A0', ' '))
        // The current locale's text depends on the host, but it shows the day and no year.
        val header = PlatformDateFormat.dayHeader(date)
        assertTrue(header.isNotBlank() && "2026" !in header, header)
        assertNotEquals(header, PlatformDateFormat.dayHeader(LocalDate(2026, 11, 15)), "weekday or day ignored")
        assertNotEquals(header, PlatformDateFormat.dayHeader(LocalDate(2026, 11, 21)), "day of month ignored")
        assertNotEquals(header, PlatformDateFormat.dayHeader(LocalDate(2026, 12, 14)), "month ignored")
    }

    @Test
    fun capitalizesTheFirstCharacterInTitleCase() {
        assertEquals("Листопад 2026", capitalizeFirst("листопад 2026"))
        assertEquals("November 2026", capitalizeFirst("November 2026"))
        assertEquals("", capitalizeFirst(""))
        // Only the first character: a year-first title keeps its month as it is.
        assertEquals("2026. november", capitalizeFirst("2026. november"))
        // Title case, not upper case: Georgian stays Mkhedruli (upper case would be Mtavruli "Ნ").
        assertEquals("ნოემბერი 2026", capitalizeFirst("ნოემბერი 2026"))
        assertEquals("ǅ", capitalizeFirst("ǆ"))
    }

    @Test
    fun uppercasesLatinText() {
        assertEquals("TODAY", PlatformDateFormat.uppercase("today"))
    }

    @Test
    fun formatsBuiltInTemplates() {
        assertEquals("Date must match MM/dd/yyyy", "Date must match %s".formatTemplate("MM/dd/yyyy"))
        assertEquals("1990s", "%ds".formatTemplate(1990))
        assertEquals("Jul 1, level 2 of 4", "%1\$s, level %2\$d of %3\$d".formatTemplate("Jul 1", 2, 4))
        assertEquals("4 of 2", "%2\$d of %1\$d".formatTemplate(2, 4))
    }

    @Test
    fun currentYearMonthMatchesCurrentDate() {
        val today = currentDate()
        assertTrue(today.year >= 2026, today.toString())
        assertEquals(YearMonth(today.year, today.month), currentYearMonth())
    }
}
