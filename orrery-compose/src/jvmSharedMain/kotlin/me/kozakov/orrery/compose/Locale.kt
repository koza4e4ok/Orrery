package me.kozakov.orrery.compose

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.YearMonth
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.todayIn
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.time.Clock

/** Locale-preferred first day of week (e.g. Sunday for en-US, Monday for de-DE). */
public fun firstDayOfWeekFromLocale(locale: Locale = Locale.getDefault()): DayOfWeek =
    DayOfWeek.entries[WeekFields.of(locale).firstDayOfWeek.value - 1]

/** Localized weekday name, short ("Mon") or narrow ("M"). */
public fun DayOfWeek.displayName(
    narrow: Boolean = false,
    locale: Locale = Locale.getDefault(),
): String =
    java.time.DayOfWeek.of(isoDayNumber).getDisplayName(
        if (narrow) TextStyle.NARROW_STANDALONE else TextStyle.SHORT_STANDALONE,
        locale,
    )

/**
 * Localized month + year title, e.g. "July 2026". The month name starts with a capital
 * letter, by [locale]'s case rules, also where it is written in lower case in running
 * text: "Листопад 2026" in Ukrainian.
 */
public fun YearMonth.displayName(locale: Locale = Locale.getDefault()): String {
    val month = firstDay.toJavaLocalDate().month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
    return "${month.replaceFirstChar { it.titlecase(locale) }} $year"
}

/** Localized standalone month name, e.g. "July" or "Jul". */
public fun Month.displayName(
    short: Boolean = false,
    locale: Locale = Locale.getDefault(),
): String =
    java.time.Month.of(number).getDisplayName(
        if (short) TextStyle.SHORT_STANDALONE else TextStyle.FULL_STANDALONE,
        locale,
    )

// Declared here (not in commonMain), like currentYearMonth, so both stay in
// LocaleKt for existing JVM callers.

/** Today in the system time zone. */
public actual fun currentDate(): LocalDate = Clock.System.todayIn(TimeZoneContext.System.currentTimeZone())

/** The month containing [currentDate]. */
public actual fun currentYearMonth(): YearMonth = currentDate().let { YearMonth(it.year, it.month) }
