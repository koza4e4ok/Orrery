package me.kozakov.orrery.core

import me.kozakov.orrery.ExperimentalOrreryApi

private const val MONTHS = 12

/** Characters that tie a number to its neighbour, as in a date, a decimal or a grouped number. */
private const val NUMBER_JOINERS = ".:\uFF1A/-,"

/** Signs after an hour, as in 14h05 and 2\u664205\u5206: Latin, Japanese, Chinese (two words) and Korean. */
private const val HOUR_SIGNS = "h\u6642\u65F6\u70B9\u9EDE\uC2DC"

/*
 * Reads the time and AM/PM marker out of pasted text for TimeInputPattern.extractInput (#214).
 * Works on at most MAX_INPUT_SCAN_CHARS characters, without regular expressions.
 */

/** The scanned part of [raw] with ASCII digits and without invisible or control characters. */
internal fun normalizePaste(raw: String): String =
    buildString {
        for (i in 0 until minOf(raw.length, MAX_INPUT_SCAN_CHARS)) {
            val c = raw[i]
            val digit = c.digitToIntOrNull()
            when {
                digit != null -> append('0' + digit)
                c.isWhitespace() -> append(' ')
                c.category != CharCategory.FORMAT && !c.isISOControl() -> append(c)
            }
        }
    }

/** What makes digits a time. */
internal enum class PastedTimeKind { Colon, HourSign, Separator, MarkerOnly }

/** An AM/PM marker at [start] until [end] of the normalized text. */
@OptIn(ExperimentalOrreryApi::class)
internal class DayPeriodMarker(
    val start: Int,
    val end: Int,
    val period: DayPeriod,
)

/** A time at [start]: an hour, up to two minute digits (none for a bare hour) and its own marker. */
internal class PastedTime(
    val kind: PastedTimeKind,
    val start: Int,
    val hour: Int,
    val minute: String,
    val marker: DayPeriodMarker?,
)

/** Finds the time in normalized [text], or null when no digits in it are clearly one. */
internal fun findTime(
    text: String,
    separator: String,
    markers: List<DayPeriodMarker>,
): PastedTime? {
    val times = PastedTimeReader(text, separator, markers).read()
    val separated = withoutDates(times.filter { it.kind == PastedTimeKind.Separator })
    return firstClear(times.filter { it.kind == PastedTimeKind.Colon })
        ?: firstClear(times.filter { it.kind == PastedTimeKind.HourSign })
        ?: times.firstOrNull { it.kind == PastedTimeKind.MarkerOnly || (it in separated && agreesWithMarker(it)) }
        ?: separated.firstOrNull()
}

/** The first time; if any has a marker, the first that does not lack one (not the 2:00 of "2:00 - 3:00 PM"). */
private fun firstClear(times: List<PastedTime>): PastedTime? {
    val marked = times.any { it.marker != null }
    return times.firstOrNull { !marked || it.marker != null || it.hour !in 1..NOON_HOUR }
}

/** Drops impossible times and, when several are left, those that may be a day and month instead. */
private fun withoutDates(times: List<PastedTime>): List<PastedTime> {
    val possible = times.filter { it.hour <= LAST_HOUR && it.minute.toInt() <= LAST_MINUTE }
    if (possible.size < 2) return possible
    // Only a marker behind the digits rules a date out: "am 5.12 um 14.30" is German.
    return possible.filter { it.minute.toInt() !in 1..MONTHS || (it.marker != null && it.marker.start > it.start) }
}

@OptIn(ExperimentalOrreryApi::class)
private fun agreesWithMarker(time: PastedTime): Boolean =
    time.marker != null && resolveHour24(time.hour, time.marker.period) != null

/** Reads every possible time in a normalized text in order, giving each marker to one time only. */
private class PastedTimeReader(
    private val text: String,
    private val separator: String,
    markers: List<DayPeriodMarker>,
) {
    private val runs = digitRuns(text)
    private val unusedMarkers = markers.toMutableList()

    fun read(): List<PastedTime> {
        val times = mutableListOf<PastedTime>()
        var i = 0
        while (i < runs.size) {
            val kind = pairKind(i)
            val last = if (kind == null) i else lastRunOfPair(i, kind)
            val marker = markerNextTo(runs[i].first, runs[last].last + 1)
            val time =
                if (kind == null) {
                    markedNumber(i, marker)
                } else {
                    PastedTime(kind, runs[i].first, digits(i).toInt(), digits(i + 1), marker)
                }
            if (time != null) {
                times += time
                unusedMarkers.remove(marker)
            }
            i = last + 1
        }
        return times
    }

    private fun digits(i: Int): String = text.substring(runs[i])

    /** The text between run [i] and the next one, or null at either end. */
    private fun gapAfter(i: Int): String? =
        if (i in 0 until runs.lastIndex) text.substring(runs[i].last + 1, runs[i + 1].first) else null

    /** How runs [i] and [i] + 1 are written as hour and minute, or null when they are not. */
    private fun pairKind(i: Int): PastedTimeKind? {
        val gap = gapAfter(i) ?: return null
        if (digits(i).length > TIME_FIELD_WIDTH || digits(i + 1).length > TIME_FIELD_WIDTH) return null
        val kind = separatorKind(gap) ?: return null
        val next = gapAfter(i + 1)
        val isPartOfMore =
            // The end of a longer chain such as 2026:12:16.
            gapAfter(i - 1) == gap ||
                // A date such as 16.12.2026, or a number in front of a time: 5 h 14:05.
                (kind != PastedTimeKind.Colon && next != null && (next == gap || isColon(next)))
        return kind.takeUnless { isPartOfMore }
    }

    private fun separatorKind(gap: String): PastedTimeKind? {
        val sign = gap.trim()
        return when {
            isColon(gap) -> PastedTimeKind.Colon
            sign.length == 1 && sign[0].lowercaseChar() in HOUR_SIGNS -> PastedTimeKind.HourSign
            gap == "." -> PastedTimeKind.Separator
            separator.isNotBlank() && (gap == separator || gap == separator.trim()) -> PastedTimeKind.Separator
            else -> null
        }
    }

    private fun isColon(gap: String): Boolean = gap == ":" || gap == "\uFF1A"

    /** The last run of the pair at [i], including seconds and their fraction after a colon time. */
    private fun lastRunOfPair(
        i: Int,
        kind: PastedTimeKind,
    ): Int {
        var last = i + 1
        while (kind == PastedTimeKind.Colon && gapAfter(last)?.let { isColon(it) || it == "." } == true) last++
        return last
    }

    /** Run [i] as an hour (2 PM) or as hour and minute (205 PM), if it stands alone and fits its [marker]. */
    @OptIn(ExperimentalOrreryApi::class)
    private fun markedNumber(
        i: Int,
        marker: DayPeriodMarker?,
    ): PastedTime? {
        val number = digits(i)
        val isJoined = listOfNotNull(gapAfter(i - 1), gapAfter(i)).any { it.length == 1 && it in NUMBER_JOINERS }
        if (isJoined || number.length > 2 * TIME_FIELD_WIDTH) return null
        val minute = if (number.length > TIME_FIELD_WIDTH) number.takeLast(TIME_FIELD_WIDTH) else ""
        if (minute.isNotEmpty() && minute.toInt() > LAST_MINUTE) return null
        val hour = number.dropLast(minute.length).toInt()
        return PastedTime(PastedTimeKind.MarkerOnly, runs[i].first, hour, minute, marker).takeIf(::agreesWithMarker)
    }

    /** The unused marker right before [start], else the one right after [end]. */
    private fun markerNextTo(
        start: Int,
        end: Int,
    ): DayPeriodMarker? =
        unusedMarkers.firstOrNull { it.end <= start && text.substring(it.end, start).all(::isMarkerFiller) }
            ?: unusedMarkers.firstOrNull { it.start >= end && text.substring(end, it.start).all { c -> c in " (" } }
}

internal fun digitRuns(text: String): List<IntRange> {
    val runs = mutableListOf<IntRange>()
    var i = 0
    while (i < text.length) {
        val start = i
        while (i < text.length && text[i] in '0'..'9') i++
        if (i > start) runs += start until i else i++
    }
    return runs
}

/** The AM/PM markers in normalized [text], in order: ASCII `am`/`pm` or a localized label. */
@OptIn(ExperimentalOrreryApi::class)
internal fun findDayPeriods(
    text: String,
    amLabel: String,
    pmLabel: String,
): List<DayPeriodMarker> {
    val am = markerLetters(amLabel)
    val pm = markerLetters(pmLabel)
    // Labels that do not tell the halves apart say nothing.
    val localized =
        listOf(am to DayPeriod.Am, pm to DayPeriod.Pm).takeUnless { am.equals(pm, ignoreCase = true) }.orEmpty()
    val labels = (localized + listOf("am" to DayPeriod.Am, "pm" to DayPeriod.Pm)).filter { it.first.isNotEmpty() }
    return text.indices.mapNotNull { start ->
        labels.firstNotNullOfOrNull { (letters, period) ->
            markerEnd(text, start, letters)?.let { DayPeriodMarker(start, it, period) }
        }
    }
}

/** [label] without the dots and spaces that vary between locale data versions (`a. m.`, `a.m.`). */
private fun markerLetters(label: String): String = normalizePaste(label).filterNot { isMarkerFiller(it) }

private fun isMarkerFiller(c: Char): Boolean = c == '.' || c == ' '

/** The end of a marker of these [letters] at [start], or null when there is none. */
private fun markerEnd(
    text: String,
    start: Int,
    letters: String,
): Int? {
    if (start > 0 && isWordPart(text[start - 1])) return null
    var i = start
    for ((matched, letter) in letters.withIndex()) {
        while (matched > 0 && i < text.length && isMarkerFiller(text[i])) i++
        if (i >= text.length || !text[i].equals(letter, ignoreCase = true)) return null
        i++
    }
    return i.takeIf { it >= text.length || !isWordPart(text[it]) }
}

/**
 * A letter or combining mark of a script that separates words; CJK text runs on, so its neighbours
 * do not count.
 */
private fun isWordPart(c: Char): Boolean = (c.isLetter() || c.category in COMBINING_MARKS) && c !in '\u2E80'..'\uD7FF'

private val COMBINING_MARKS =
    setOf(CharCategory.NON_SPACING_MARK, CharCategory.COMBINING_SPACING_MARK, CharCategory.ENCLOSING_MARK)
