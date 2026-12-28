package me.kozakov.orrery.core

import me.kozakov.orrery.ExperimentalOrreryApi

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

/** An hour and up to two minute digits; [minute] is empty when only the hour was given. */
internal class TimeParts(
    val hour: Int,
    val minute: String,
)

/** Finds the time in normalized [text], or null when its digits should be taken in order. */
internal fun findTimeParts(
    text: String,
    separator: String,
    hasMarker: Boolean,
): TimeParts? {
    val runs = digitRuns(text)
    val first = runs.firstOrNull() ?: return null
    val pairs = runs.zipWithNext().filter { (a, b) -> a.length() <= TIME_FIELD_WIDTH && b.length() <= TIME_FIELD_WIDTH }
    val pair =
        pairs.firstOrNull { (a, b) -> isTimeSeparator(text.substring(a.last + 1, b.first), separator) }
            ?: pairs.firstOrNull()?.takeIf { it.first == first }
    return when {
        pair != null -> TimeParts(text.substring(pair.first).toInt(), text.substring(pair.second))
        !hasMarker || first.length() > 2 * TIME_FIELD_WIDTH -> null
        first.length() <= TIME_FIELD_WIDTH -> TimeParts(text.substring(first).toInt(), "")
        else -> {
            // "205 PM": the last two digits are the minute.
            val split = first.last + 1 - TIME_FIELD_WIDTH
            TimeParts(text.substring(first.first, split).toInt(), text.substring(split, first.last + 1))
        }
    }
}

private fun isTimeSeparator(
    gap: String,
    separator: String,
): Boolean = gap.trim().let { it == ":" || it == "\uFF1A" || it == separator.trim() }

private fun IntRange.length(): Int = last - first + 1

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

/** The first AM/PM marker in normalized [text]: ASCII `am`/`pm` or a localized label. */
@OptIn(ExperimentalOrreryApi::class)
internal fun findDayPeriod(
    text: String,
    amLabel: String,
    pmLabel: String,
): DayPeriod? {
    val am = markerLetters(amLabel)
    val pm = markerLetters(pmLabel)
    // Labels that do not tell the halves apart say nothing.
    val localized =
        listOf(am to DayPeriod.Am, pm to DayPeriod.Pm).takeUnless { am.equals(pm, ignoreCase = true) }.orEmpty()
    val markers = (localized + listOf("am" to DayPeriod.Am, "pm" to DayPeriod.Pm)).filter { it.first.isNotEmpty() }
    return text.indices.firstNotNullOfOrNull { i ->
        markers.firstOrNull { (letters, _) -> isMarkerAt(text, i, letters) }?.second
    }
}

/** [label] without the dots and spaces that vary between locale data versions (`a. m.`, `a.m.`). */
private fun markerLetters(label: String): String = normalizePaste(label).filterNot { isMarkerFiller(it) }

private fun isMarkerFiller(c: Char): Boolean = c == '.' || c == ' '

private fun isMarkerAt(
    text: String,
    start: Int,
    letters: String,
): Boolean {
    if (start > 0 && isWordLetter(text[start - 1])) return false
    var i = start
    for ((matched, letter) in letters.withIndex()) {
        while (matched > 0 && i < text.length && isMarkerFiller(text[i])) i++
        if (i >= text.length || !text[i].equals(letter, ignoreCase = true)) return false
        i++
    }
    return i >= text.length || !isWordLetter(text[i])
}

/** A letter of a script that separates words; CJK text runs on, so its neighbours do not count. */
private fun isWordLetter(c: Char): Boolean = c.isLetter() && c !in '\u2E80'..'\uD7FF'
