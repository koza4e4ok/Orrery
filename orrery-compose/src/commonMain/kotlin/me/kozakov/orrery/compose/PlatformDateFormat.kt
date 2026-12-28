package me.kozakov.orrery.compose

import androidx.compose.runtime.Composable
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.YearMonth

/**
 * Locale-sensitive date text, resolved by the platform for the current default
 * locale: java.time on Android and Desktop, NSDateFormatter on iOS and
 * Intl.DateTimeFormat on Web (wasmJs). The only place library code turns
 * dates into localized text.
 */
@Suppress("TooManyFunctions")
internal expect object PlatformDateFormat {
    /** Locale-preferred first day of week (e.g. Sunday in US, Monday in DE). */
    fun firstDayOfWeek(): DayOfWeek

    /** Localized weekday display name: short ("Mon") or narrow ("M"). */
    fun weekdayName(
        dayOfWeek: DayOfWeek,
        narrow: Boolean,
    ): String

    /** Localized full weekday name ("Monday"), for accessibility text. */
    fun weekdayFullName(dayOfWeek: DayOfWeek): String

    /** Localized standalone month name: full ("July") or short ("Jul"). */
    fun monthName(
        month: Month,
        short: Boolean,
    ): String

    /** Localized month + year header, e.g. "July 2026". */
    fun yearMonthTitle(yearMonth: YearMonth): String

    /** Localized date for headlines (Medium) or accessibility descriptions (Long / Full). */
    fun formatDate(
        date: LocalDate,
        style: DateFormattingStyle,
    ): String

    /**
     * Agenda section header: short weekday, abbreviated month and day in the locale's own
     * order (the `EEEMMMd` skeleton), e.g. "Wed, Jul 15" or "ср, 15 лип.".
     */
    fun dayHeader(date: LocalDate): String

    /** Locale-ordered input pattern with a 4-digit year (e.g. "MM/dd/yyyy" or "dd.MM.yyyy"). */
    fun inputDatePattern(): String

    /** Locale-ordered month-and-year input pattern with a 4-digit year (e.g. "MM/yyyy" or "yyyy/MM"). */
    fun inputMonthPattern(): String

    /** Upper-cases [text] with the rules of the current locale. */
    fun uppercase(text: String): String

    /** Whether the current locale shows time of day on a 24-hour clock (e.g. false in en-US, true in de-DE). */
    fun is24HourClock(): Boolean

    /**
     * Localized time of day on a 24-hour ([is24Hour]) or 12-hour clock, with the
     * locale's own day-period text and order: "14:05", "2:05 PM", "下午2:05".
     */
    fun formatTime(
        hour: Int,
        minute: Int,
        is24Hour: Boolean,
    ): String

    /** The current locale's AM/PM labels, their place in a 12-hour time and its hour-minute separator. */
    fun timePeriodFormat(): TimePeriodFormat
}

internal enum class DateFormattingStyle { Medium, Long, Full }

/** Where a 12-hour time puts its day period: before the digits ("下午2:05") or after them ("2:05 PM"). */
internal enum class DayPeriodPosition { Leading, Trailing }

/** How a locale writes a 12-hour time, for input fields that show the digits and AM/PM apart. */
internal data class TimePeriodFormat(
    val amLabel: String,
    val pmLabel: String,
    val position: DayPeriodPosition,
    val separator: String,
)

/** Whether [languageTag] (BCP 47, e.g. "de-DE") shows time of day on a 24-hour clock. */
internal expect fun is24HourClock(languageTag: String): Boolean

/** [PlatformDateFormat.dayHeader] for [languageTag] (BCP 47, e.g. "uk-UA") instead of the current locale. */
internal expect fun dayHeader(
    date: LocalDate,
    languageTag: String,
): String

/** [PlatformDateFormat.formatTime] for [languageTag] (BCP 47, e.g. "zh-CN") instead of the current locale. */
internal expect fun formatTime(
    hour: Int,
    minute: Int,
    is24Hour: Boolean,
    languageTag: String,
): String

/** [PlatformDateFormat.timePeriodFormat] for [languageTag] (BCP 47, e.g. "zh-CN") instead of the current locale. */
internal expect fun timePeriodFormat(languageTag: String): TimePeriodFormat

/**
 * Reads the day-period position and the hour-minute separator from a 12-hour [pattern] such as
 * "h:mm a" or "ah:mm"; a pattern without a day period counts as trailing.
 */
internal fun timePeriodFormatOf(
    pattern: String,
    amLabel: String,
    pmLabel: String,
): TimePeriodFormat {
    val fields = pattern.replace(Regex("'[^']*'")) { " ".repeat(it.value.length) }
    val period = fields.indexOfFirst { it in "abB" }
    val hour = fields.indexOfFirst { it in "hK" }
    val minute = fields.indexOf('m')
    val hourEnd = fields.indexOfLast { it in "hK" } + 1
    val separator =
        if (hour >= 0 && minute > hourEnd) {
            pattern.substring(hourEnd, minute).filter { it != '\'' && it !in BIDI_MARKS }
        } else {
            ""
        }
    return TimePeriodFormat(
        amLabel = amLabel,
        pmLabel = pmLabel,
        position = if (period in 0 until hour) DayPeriodPosition.Leading else DayPeriodPosition.Trailing,
        separator = separator.ifEmpty { ":" },
    )
}

private const val BIDI_MARKS = "\u200E\u200F\u061C"

/**
 * The device's clock setting, used as the default is24Hour: Android's "Use
 * 24-hour format" setting, the current locale's clock elsewhere.
 */
@Composable
internal expect fun systemUses24HourClock(): Boolean

/**
 * Rewrites a time [pattern] to the requested clock, for platforms without a
 * skeleton API: hour fields become "HH" (24-hour) or "h" plus a trailing " a"
 * (12-hour), and day-period fields are dropped on a 24-hour clock. Quoted
 * literals are kept; a pattern already on the requested clock is unchanged.
 */
internal fun timePatternForClock(
    pattern: String,
    is24Hour: Boolean,
): String {
    if (patternUses24HourClock(pattern) == is24Hour) return pattern
    val rewritten =
        pattern
            .split('\'')
            // Even segments are pattern letters, odd ones quoted literals.
            .mapIndexed { index, part -> if (index % 2 == 0) rewriteClockFields(part, is24Hour) else part }
            .joinToString("'")
            .trim()
    return if (is24Hour) rewritten else "$rewritten a"
}

private fun rewriteClockFields(
    fields: String,
    is24Hour: Boolean,
): String =
    if (is24Hour) {
        fields.replace(Regex("[hK]+"), "HH").replace(Regex("[abB]+"), "")
    } else {
        fields.replace(Regex("[Hk]+"), "h")
    }

/** True when a date-format [pattern] uses a 0-23 or 1-24 hour field, ignoring quoted literals. */
internal fun patternUses24HourClock(pattern: String): Boolean {
    val fields = pattern.replace(Regex("'[^']*'"), "")
    return 'H' in fields || 'k' in fields
}

/**
 * [text] with its first character in title case, for month titles of locales that write
 * month names in lower case: "листопад 2026" becomes "Листопад 2026". Only the first
 * character changes, so a year-first title (hu "2026. november") keeps its lower-case
 * month, unlike JVM's `YearMonth.displayName`, which always prints "<Month> <year>".
 */
internal fun capitalizeFirst(text: String): String {
    if (text.isEmpty()) return text
    val first = text[0]
    // Title case where it differs from upper case (Georgian "ნ" stays "ნ", "ǆ" becomes "ǅ"),
    // otherwise the locale's upper case (Turkish "i" becomes "İ"), like JVM's titlecase(locale).
    val head =
        if (first.titlecaseChar() != first.uppercaseChar()) {
            first.titlecase()
        } else {
            PlatformDateFormat.uppercase(first.toString())
        }
    return head + text.substring(1)
}

/** printf-style formatting of a built-in string template ("%s", "%1\$d", ...). */
internal expect fun String.formatTemplate(vararg args: Any): String
