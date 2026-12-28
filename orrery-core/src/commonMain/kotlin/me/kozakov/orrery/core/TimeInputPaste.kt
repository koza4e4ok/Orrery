package me.kozakov.orrery.core

import me.kozakov.orrery.ExperimentalOrreryApi

private const val MAX_TIME_NUMBERS = 3

/** Signs after the hour, as in 14h05 and 2\u664205\u5206: Latin, Japanese, Chinese (two words) and Korean. */
private const val HOUR_SIGNS = "h\u6642\u65F6\u70B9\u9EDE\uC2DC"

/** Signs after the minute: Japanese and Chinese, then Korean. */
private const val MINUTE_SIGNS = "\u5206\uBD84"

/** Signs after the second: Japanese and Chinese, then Korean. */
private const val SECOND_SIGNS = "\u79D2\uCD08"

/*
 * Reads a pasted text that is one time as a whole, for TimeInputPattern.extractInput (#214).
 * Works on at most MAX_INPUT_SCAN_CHARS characters, without regular expressions.
 */

/**
 * [raw] with ASCII digits and plain spaces and without invisible or control characters. Empty when
 * [raw] is over the scan limit: its start alone could look like a time that the whole is not.
 */
internal fun normalizePaste(raw: String): String =
    buildString {
        if (raw.length > MAX_INPUT_SCAN_CHARS) return@buildString
        for (c in raw) {
            val digit = c.digitToIntOrNull()
            when {
                digit != null -> append('0' + digit)
                c.isWhitespace() -> append(' ')
                c.category != CharCategory.FORMAT && !c.isISOControl() -> append(c)
            }
        }
    }

/** An hour, two minute digits (none for a bare hour) and the AM/PM marker, if any. */
@OptIn(ExperimentalOrreryApi::class)
internal class PastedTime(
    val hour: Int,
    val minute: String,
    val period: DayPeriod?,
)

/** The time that all of the normalized [text] is, or null when it is anything else. */
@OptIn(ExperimentalOrreryApi::class)
internal fun parsePastedTime(
    text: String,
    separator: String,
    amLabel: String,
    pmLabel: String,
): PastedTime? {
    val runs = digitRuns(text)
    if (runs.size !in 1..MAX_TIME_NUMBERS) return null
    val numbers = runs.map { text.substring(it) }
    val gaps = runs.zipWithNext { a, b -> text.substring(a.last + 1, b.first) }
    if (!areTimeNumbers(numbers) || !areTimeGaps(gaps, separator)) return null

    val before = text.substring(0, runs.first().first).trim()
    var after = text.substring(runs.last().last + 1).trim()
    if (gaps.isEmpty() || isSign(gaps[0], HOUR_SIGNS)) {
        val signs = listOf(HOUR_SIGNS, MINUTE_SIGNS, SECOND_SIGNS)[gaps.size]
        if (isSign(after.take(1), signs)) after = after.drop(1).trim()
    }
    val marker = before + after
    val period = dayPeriodOf(marker, amLabel, pmLabel)
    val isMarkerValid =
        if (marker.isEmpty()) {
            gaps.isNotEmpty()
        } else {
            period != null &&
                (before.isEmpty() || after.isEmpty())
        }
    return if (isMarkerValid) PastedTime(numbers[0].toInt(), numbers.getOrElse(1) { "" }, period) else null
}

private fun digitRuns(text: String): List<IntRange> {
    val runs = mutableListOf<IntRange>()
    var i = 0
    while (i < text.length) {
        val start = i
        while (i < text.length && text[i] in '0'..'9') i++
        if (i > start) runs += start until i else i++
    }
    return runs
}

/** An hour of one or two digits, then minute and second of exactly two. */
private fun areTimeNumbers(numbers: List<String>): Boolean =
    numbers[0].length <= TIME_FIELD_WIDTH &&
        numbers.drop(1).all { it.length == TIME_FIELD_WIDTH } &&
        (numbers.size < MAX_TIME_NUMBERS || numbers.last().toInt() <= LAST_MINUTE)

/** Whether [gaps] join hour, minute and second. Seconds need colons or signs: 14.05.30 may be a date. */
private fun areTimeGaps(
    gaps: List<String>,
    separator: String,
): Boolean =
    when (gaps.size) {
        0 -> true
        1 ->
            isColon(gaps[0]) ||
                isSign(gaps[0], HOUR_SIGNS) ||
                gaps[0] == "." ||
                (separator.isNotBlank() && (gaps[0] == separator || gaps[0] == separator.trim()))
        else -> gaps.all(::isColon) || (isSign(gaps[0], HOUR_SIGNS) && isSign(gaps[1], MINUTE_SIGNS))
    }

private fun isColon(gap: String): Boolean = gap == ":" || gap == "\uFF1A"

private fun isSign(
    gap: String,
    signs: String,
): Boolean = gap.trim().singleOrNull()?.let { it.lowercaseChar() in signs } == true

/** The half of the day [marker] names: ASCII am/pm or a localized label, in any case. */
@OptIn(ExperimentalOrreryApi::class)
private fun dayPeriodOf(
    marker: String,
    amLabel: String,
    pmLabel: String,
): DayPeriod? {
    // A dot in front belongs to the number, as in the date "16.12.".
    if (marker.isEmpty() || marker[0] == '.') return null
    val letters = markerLetters(marker)
    val isAm = letters.equals(markerLetters(normalizePaste(amLabel)), ignoreCase = true)
    val isPm = letters.equals(markerLetters(normalizePaste(pmLabel)), ignoreCase = true)
    return when {
        // Labels that do not tell the halves apart say nothing.
        isAm != isPm -> if (isAm) DayPeriod.Am else DayPeriod.Pm
        letters.equals("am", ignoreCase = true) -> DayPeriod.Am
        letters.equals("pm", ignoreCase = true) -> DayPeriod.Pm
        else -> null
    }
}

/** [marker] without the dots and spaces that vary between locale data versions (a. m., a.m.). */
private fun markerLetters(marker: String): String = marker.filterNot { it == '.' || it == ' ' }
