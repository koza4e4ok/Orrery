// The js() bodies read their parameters by name, which detekt cannot see.
@file:Suppress("UnusedParameter", "TooManyFunctions")

package me.kozakov.orrery.compose

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.YearMonth
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number

/** Intl.DateTimeFormat in the browser's default locale; dates are formatted as UTC calendar days. */
internal actual object PlatformDateFormat {
    actual fun firstDayOfWeek(): DayOfWeek {
        val firstDay = jsFirstDayOfWeek()
        return when {
            firstDay in 1..7 -> DayOfWeek(firstDay)
            // Intl.Locale week info is missing in older engines.
            jsDefaultLocale().endsWith("-US") -> DayOfWeek.SUNDAY
            else -> DayOfWeek.MONDAY
        }
    }

    actual fun weekdayName(
        dayOfWeek: DayOfWeek,
        narrow: Boolean,
    ): String {
        // 2024-01-01 is a Monday, so January 1-7 run Monday to Sunday.
        val options = if (narrow) """{"weekday":"narrow"}""" else """{"weekday":"short"}"""
        return intlFormat(2024, 1, dayOfWeek.isoDayNumber, options)
    }

    actual fun weekdayFullName(dayOfWeek: DayOfWeek): String =
        intlFormat(2024, 1, dayOfWeek.isoDayNumber, """{"weekday":"long"}""")

    actual fun monthName(
        month: Month,
        short: Boolean,
    ): String = intlFormat(2024, month.number, 1, if (short) """{"month":"short"}""" else """{"month":"long"}""")

    actual fun yearMonthTitle(yearMonth: YearMonth): String =
        capitalizeFirst(intlFormat(yearMonth.year, yearMonth.month.number, 1, """{"year":"numeric","month":"long"}"""))

    actual fun formatDate(
        date: LocalDate,
        style: DateFormattingStyle,
    ): String {
        val dateStyle =
            when (style) {
                DateFormattingStyle.Medium -> "medium"
                DateFormattingStyle.Long -> "long"
                DateFormattingStyle.Full -> "full"
            }
        return intlFormat(date.year, date.month.number, date.day, """{"dateStyle":"$dateStyle"}""")
    }

    actual fun dayHeader(date: LocalDate): String =
        intlFormatIn(date.year, date.month.number, date.day, DAY_HEADER_OPTIONS, tag = "")

    actual fun inputDatePattern(): String = normalizeInputPattern(jsInputDatePattern())

    actual fun inputMonthPattern(): String = normalizeMonthInputPattern(jsInputMonthPattern())

    actual fun uppercase(text: String): String = jsUppercase(text)

    actual fun is24HourClock(): Boolean = jsIs24HourClock("")

    actual fun formatTime(
        hour: Int,
        minute: Int,
        is24Hour: Boolean,
    ): String = jsFormatTime(hour, minute, is24Hour, "")

    actual fun timePeriodFormat(): TimePeriodFormat = localizedTimePeriodFormat("")
}

internal actual fun is24HourClock(languageTag: String): Boolean = jsIs24HourClock(languageTag)

/** Intl orders the weekday, month and day for the locale, as the `EEEMMMd` skeleton does elsewhere. */
internal actual fun dayHeader(
    date: LocalDate,
    languageTag: String,
): String = intlFormatIn(date.year, date.month.number, date.day, DAY_HEADER_OPTIONS, languageTag)

private const val DAY_HEADER_OPTIONS = """{"weekday":"short","month":"short","day":"numeric"}"""

internal actual fun formatTime(
    hour: Int,
    minute: Int,
    is24Hour: Boolean,
    languageTag: String,
): String = jsFormatTime(hour, minute, is24Hour, languageTag)

internal actual fun timePeriodFormat(languageTag: String): TimePeriodFormat = localizedTimePeriodFormat(languageTag)

private fun localizedTimePeriodFormat(tag: String): TimePeriodFormat =
    timePeriodFormatOf(jsTimePeriodPattern(tag), jsDayPeriod(9, tag), jsDayPeriod(15, tag))

/** The AM/PM text of [hour] for [tag] (empty = default locale). */
private fun jsDayPeriod(
    hour: Int,
    tag: String,
): String =
    js(
        """{
    const options = { hour: 'numeric', minute: '2-digit', hourCycle: 'h12', timeZone: 'UTC' };
    const parts = new Intl.DateTimeFormat(tag ? tag : undefined, options)
        .formatToParts(new Date(Date.UTC(2000, 0, 1, hour, 0)));
    const period = parts.find(function (part) { return part.type === 'dayPeriod'; });
    return period ? period.value : (hour < 12 ? 'AM' : 'PM');
}""",
    )

/** The 12-hour time of [tag] (empty = default locale) as an h/m/a pattern with quoted literals, e.g. h':'mm' 'a. */
private fun jsTimePeriodPattern(tag: String): String =
    js(
        """{
    const options = { hour: 'numeric', minute: '2-digit', hourCycle: 'h12', timeZone: 'UTC' };
    const parts = new Intl.DateTimeFormat(tag ? tag : undefined, options)
        .formatToParts(new Date(Date.UTC(2000, 0, 1, 9, 0)));
    return parts.map(function (part) {
        switch (part.type) {
            case 'hour': return 'h';
            case 'minute': return 'mm';
            case 'dayPeriod': return 'a';
            default: return "'" + part.value.replace(/'/g, '') + "'";
        }
    }).join('');
}""",
    )

/** Hour and minute on hourCycle h23 or h12 for [tag] (empty = default locale), as a UTC wall time. */
private fun jsFormatTime(
    hour: Int,
    minute: Int,
    is24Hour: Boolean,
    tag: String,
): String =
    js(
        """{
    const options = {
        hour: is24Hour ? '2-digit' : 'numeric',
        minute: '2-digit',
        hourCycle: is24Hour ? 'h23' : 'h12',
        timeZone: 'UTC',
    };
    const time = new Date(Date.UTC(2000, 0, 1, hour, minute));
    return new Intl.DateTimeFormat(tag ? tag : undefined, options).format(time);
}""",
    )

/** hourCycle h23/h24 of Intl.DateTimeFormat for [tag] (empty = default locale); hour12 in older engines. */
private fun jsIs24HourClock(tag: String): Boolean =
    js(
        """{
    const options = new Intl.DateTimeFormat(tag ? tag : undefined, { hour: 'numeric' }).resolvedOptions();
    if (options.hourCycle) {
        return options.hourCycle === 'h23' || options.hourCycle === 'h24';
    }
    return options.hour12 === false;
}""",
    )

private fun intlFormat(
    year: Int,
    month: Int,
    day: Int,
    options: String,
): String = intlFormatIn(year, month, day, options, tag = "")

/** Intl.DateTimeFormat of a UTC calendar day for [tag] (empty = default locale). */
private fun intlFormatIn(
    year: Int,
    month: Int,
    day: Int,
    options: String,
    tag: String,
): String =
    js(
        """{
    const date = new Date(0);
    date.setUTCFullYear(year, month - 1, day);
    const opts = JSON.parse(options);
    opts.timeZone = 'UTC';
    return new Intl.DateTimeFormat(tag ? tag : undefined, opts).format(date);
}""",
    )

/** ISO first day of week (1 = Monday ... 7 = Sunday) from Intl.Locale week info, or 0 if unsupported. */
private fun jsFirstDayOfWeek(): Int =
    js(
        """{
    try {
        const locale = new Intl.Locale(new Intl.DateTimeFormat().resolvedOptions().locale);
        const info = typeof locale.getWeekInfo === 'function' ? locale.getWeekInfo() : locale.weekInfo;
        return info && info.firstDay ? info.firstDay : 0;
    } catch (e) {
        return 0;
    }
}""",
    )

private fun jsDefaultLocale(): String = js("new Intl.DateTimeFormat().resolvedOptions().locale")

/** The locale's numeric date order as a y/M/d pattern with quoted literals, e.g. MM'/'dd'/'yyyy. */
private fun jsInputDatePattern(): String =
    js(
        """{
    const options = { year: 'numeric', month: '2-digit', day: '2-digit', timeZone: 'UTC' };
    const parts = new Intl.DateTimeFormat(undefined, options).formatToParts(new Date(Date.UTC(2026, 10, 22)));
    return parts.map(function (part) {
        switch (part.type) {
            case 'year': return 'yyyy';
            case 'month': return 'MM';
            case 'day': return 'dd';
            default: {
                const text = part.value.replace(/[\u200e\u200f]/g, '');
                return text ? "'" + text.replace(/'/g, "''") + "'" : '';
            }
        }
    }).join('');
}""",
    )

/** The locale's numeric month-and-year order as a y/M pattern with quoted literals, e.g. MM'/'yyyy. */
private fun jsInputMonthPattern(): String =
    js(
        """{
    const options = { year: 'numeric', month: '2-digit', timeZone: 'UTC' };
    const parts = new Intl.DateTimeFormat(undefined, options).formatToParts(new Date(Date.UTC(2026, 10, 22)));
    return parts.map(function (part) {
        switch (part.type) {
            case 'year': return 'yyyy';
            case 'month': return 'MM';
            default: {
                const text = part.value.replace(/[\u200e\u200f]/g, '');
                return text ? "'" + text.replace(/'/g, "''") + "'" : '';
            }
        }
    }).join('');
}""",
    )

private fun jsUppercase(text: String): String = js("text.toLocaleUpperCase()")
