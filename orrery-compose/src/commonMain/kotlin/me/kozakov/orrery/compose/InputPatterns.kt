@file:OptIn(ExperimentalOrreryApi::class)

package me.kozakov.orrery.compose

import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.core.DateInputPattern
import me.kozakov.orrery.core.MonthInputPattern

/*
 * Bridges between the platform pattern strings of PlatformDateFormat and the
 * masked input engine of orrery-core, which owns parsing, formatting and
 * validation (#198).
 */

/** [pattern] with every y/M/d field widened to yyyy, MM and dd; `yyyy-MM-dd` when it is not a numeric date pattern. */
internal fun normalizeInputPattern(pattern: String): String =
    (DateInputPattern.parseOrNull(pattern) ?: DateInputPattern.Iso).pattern

/**
 * [pattern] with the month widened to MM and the year to yyyy (a two-letter year too, so the
 * field never guesses a century); `yyyy-MM` when it is not a numeric month pattern.
 */
internal fun normalizeMonthInputPattern(pattern: String): String =
    (MonthInputPattern.parseOrNull(widenYear(pattern)) ?: MonthInputPattern.Iso).pattern

/** The current locale's date input pattern, from [PlatformDateFormat.inputDatePattern]. */
internal fun localeDateInputPattern(): DateInputPattern =
    DateInputPattern.parseOrNull(PlatformDateFormat.inputDatePattern()) ?: DateInputPattern.Iso

/** The current locale's month input pattern, from [PlatformDateFormat.inputMonthPattern]. */
internal fun localeMonthInputPattern(): MonthInputPattern =
    MonthInputPattern.parseOrNull(PlatformDateFormat.inputMonthPattern()) ?: MonthInputPattern.Iso

/** Replaces each unquoted run of y or u with yyyy. */
private fun widenYear(pattern: String): String {
    val out = StringBuilder(pattern.length + 2)
    var quoted = false
    var i = 0
    while (i < pattern.length) {
        val c = pattern[i]
        when {
            c == '\'' -> {
                quoted = !quoted
                out.append(c)
                i++
            }
            !quoted && (c == 'y' || c == 'u') -> {
                while (i < pattern.length && pattern[i] == c) i++
                out.append("yyyy")
            }
            else -> {
                out.append(c)
                i++
            }
        }
    }
    return out.toString()
}

// Kept solely for klib ABI stability against v1.0.0: the Compose compiler emitted synthetic
// $stableprop declarations for this private type into v1.0.0's orrery-compose.klib.api, and
// tools/api-compat.py forbids any removal against a 1.0.0+ baseline.
@Suppress("unused")
private sealed interface PatternToken {
    data class Literal(
        val text: String,
    ) : PatternToken

    data class Field(
        val letter: Char,
        val width: Int,
    ) : PatternToken
}
