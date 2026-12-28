package me.kozakov.orrery.core

import kotlinx.datetime.LocalTime
import me.kozakov.orrery.ExperimentalOrreryApi

internal const val TIME_FIELD_WIDTH = 2
internal const val NOON_HOUR = 12
internal const val LAST_HOUR = 23
internal const val LAST_MINUTE = 59

/** The half of the day a 12-hour time belongs to. */
@ExperimentalOrreryApi
public enum class DayPeriod {
    /** Midnight up to, but not including, noon: `12:00 AM` is `00:00`. */
    Am,

    /** Noon up to, but not including, midnight: `12:00 PM` is `12:00`. */
    Pm,
}

/**
 * What [TimeInputPattern.extractInput] read from a text.
 *
 * @property digits The digit buffer for the field: up to [TimeInputPattern.maxDigits] ASCII digits.
 * @property period The AM/PM choice the text implies, or null when it implies none: keep the
 *   field's current choice then. Always null for a 24-hour field.
 */
@ExperimentalOrreryApi
public class TimeInput(
    public val digits: String,
    public val period: DayPeriod?,
) {
    override fun equals(other: Any?): Boolean = other is TimeInput && digits == other.digits && period == other.period

    override fun hashCode(): Int = 31 * digits.hashCode() + period.hashCode()

    override fun toString(): String = "TimeInput(digits=$digits, period=$period)"
}

/**
 * A masked numeric time input format: a two-digit hour, a separator and a two-digit minute, such
 * as `14:05` or `14.05`. It works like [DateInputPattern] for a [LocalTime] and serves both
 * clocks: with `is24Hour` the hour is `00`..`23`, without it `01`..`12` plus a [DayPeriod]
 * kept outside the digits, because AM/PM markers are localized text.
 *
 * A time field keeps only the digits the user typed (at most [maxDigits]) and shows them through
 * [formatDigits]. [extractDigits] reduces typed text to that buffer, [extractInput] also
 * understands pasted times with an AM/PM marker or in the other clock, [parse] reads a complete
 * buffer strictly, and [validateTimeInput] adds the bounds.
 *
 * Instances are immutable; get one from [of] or a preset such as [Colon].
 *
 * @property separator The literal shown between hour and minute, e.g. `:`.
 */
@ExperimentalOrreryApi
@Suppress("TooManyFunctions") // The cohesive formatting, parsing and cursor-mapping surface of one value type.
public class TimeInputPattern private constructor(
    private val mask: InputMask,
    public val separator: String,
) {
    /** Digits in a complete input: always 4 (two each for hour and minute). */
    public val maxDigits: Int = mask.maxDigits

    /**
     * Formats the hour and minute of [time]: `14:05` with [is24Hour], else `02:05` without an
     * AM/PM marker. Seconds are dropped.
     */
    public fun format(
        time: LocalTime,
        is24Hour: Boolean,
    ): String = mask.format(padded(if (is24Hour) time.hour else hour12Of(time.hour)) + padded(time.minute))

    /**
     * Shows [digits] with the separator: `"14"` gives `"14"` and `"140"` gives `"14:0"`. The
     * separator appears only once a minute digit exists. Text other than up to [maxDigits] ASCII
     * digits is first reduced as by [extractDigits], so the result is always bounded.
     */
    public fun formatDigits(digits: String): String =
        mask.format(if (mask.isClean(digits)) digits else mask.scanDigits(digits))

    /**
     * The pattern as a hint for an empty field, `HH:MM` by default. [uppercase] converts each
     * field's letters, which are `HH` with [is24Hour] and `hh` without it, then `mm`; the
     * separator is kept as it is.
     */
    public fun displayPlaceholder(
        is24Hour: Boolean,
        uppercase: (String) -> String = { it.uppercase() },
    ): String = mask.placeholder { letters -> uppercase(if (is24Hour) letters else letters.lowercase()) }

    /**
     * The time named by exactly [maxDigits] ASCII digits, or null when [digits] has another length
     * or content or names no real time on that clock (`24:00`, `12:60`; without [is24Hour] also
     * `00:30` and `13:00`). Never throws.
     *
     * A 12-hour time needs a [period]: without one the result is null, never an assumed AM.
     * [period] is ignored with [is24Hour].
     */
    public fun parse(
        digits: String,
        is24Hour: Boolean,
        period: DayPeriod? = null,
    ): LocalTime? {
        if (digits.length != maxDigits || !mask.isClean(digits)) return null
        val entered = readNumber(digits, 0, TIME_FIELD_WIDTH) ?: return null
        val minute = readNumber(digits, TIME_FIELD_WIDTH, TIME_FIELD_WIDTH) ?: return null
        val hour =
            when {
                is24Hour -> entered.takeIf { it <= LAST_HOUR }
                entered in 1..NOON_HOUR -> period?.let { hour24Of(entered, it) }
                else -> null
            }
        return if (hour != null && minute <= LAST_MINUTE) LocalTime(hour, minute) else null
    }

    /**
     * Reduces untrusted [rawInput] to up to [maxDigits] ASCII digits, in order. Decimal digits of
     * any script become ASCII and everything else is skipped. Only the first 64 characters are
     * looked at. This is the plain reduction for typing; see [extractInput] for pastes.
     */
    public fun extractDigits(rawInput: String): String = mask.scanDigits(rawInput)

    /**
     * Reads a pasted time from untrusted [rawInput] for a field on the given clock:
     *
     * - Hour and minute are two numbers joined by a colon, an hour sign (`14h05`, `2時05分`), a dot
     *   or the [separator] unless it is blank, in this order of preference: `2026-12-16T14:05` gives
     *   `1405`. A one-digit hour is padded: `2:05` gives `0205`.
     * - An AM/PM marker counts for the time right next to it: `am`/`pm`, also written `a.m.` or
     *   `a. m.`, and the localized [amLabel]/[pmLabel], in any case. Markers inside a longer word do
     *   not count. A marker also makes a time of a single number: `205 PM`, or `2 PM` for the hour
     *   only. Such a time comes before one written with a dot or the [separator] but no marker.
     * - Of several times the first is taken, but one that lacks a marker others have is passed over:
     *   `2:00 - 3:00 PM` gives 3:00 PM. Numbers with a dot or the [separator] that may be a date are
     *   not read as a time: never `16.12.2026`, and `16.12` only if it is the only candidate.
     * - A time in the other clock is converted: `14:05` gives `0205` and [DayPeriod.Pm] for a
     *   12-hour field, and `2:05 PM` gives `1405` with [is24Hour].
     *
     * A single number is taken as it is, like typing: `1405` stays `1405` on either clock. So does an
     * hour that contradicts its marker (`14:05 AM`). When nothing is clearly a time, as in
     * `12/16/2026`, `14 05` or `Dec 2026`, the digits are empty. Digits of any script are read,
     * invisible and control characters are dropped, and only the first 64 characters are looked at.
     * The result is not checked; pass it to [validateTimeInput].
     */
    public fun extractInput(
        rawInput: String,
        is24Hour: Boolean,
        amLabel: String = "AM",
        pmLabel: String = "PM",
    ): TimeInput {
        val text = normalizePaste(rawInput)
        val markers = findDayPeriods(text, amLabel, pmLabel)
        val time =
            findTime(text, normalizePaste(separator), markers)
                ?: return TimeInput(typedDigits(text), markers.firstOrNull()?.period.takeUnless { is24Hour })
        val period = time.marker?.period
        val hour24 = resolveHour24(time.hour, period)
        return when {
            hour24 == null -> TimeInput(padded(time.hour) + time.minute, period.takeUnless { is24Hour })
            is24Hour -> TimeInput(padded(hour24) + time.minute, null)
            else -> TimeInput(padded(hour12Of(hour24)) + time.minute, periodOf(hour24))
        }
    }

    /** The digits of a single number; none if they are complete but words around them mean something else. */
    private fun typedDigits(text: String): String {
        val digits = mask.scanDigits(text)
        val isTyped = digitRuns(text).size == 1 && (digits.length < maxDigits || text.none { it.isLetter() })
        return if (isTyped) digits else ""
    }

    /**
     * The offset in [formatDigits] output of a cursor before digit [digitOffset] of a
     * [digitsLength]-digit buffer. Total and monotonic; see [DateInputPattern.digitToDisplayOffset].
     */
    public fun digitToDisplayOffset(
        digitsLength: Int,
        digitOffset: Int,
    ): Int = mask.digitToDisplay(digitsLength, digitOffset)

    /**
     * The number of digits shown before [displayOffset] in the [formatDigits] output; the inverse
     * of [digitToDisplayOffset]. Total and monotonic.
     */
    public fun displayToDigitOffset(
        digitsLength: Int,
        displayOffset: Int,
    ): Int = mask.displayToDigit(digitsLength, displayOffset)

    override fun equals(other: Any?): Boolean = other is TimeInputPattern && separator == other.separator

    override fun hashCode(): Int = separator.hashCode()

    override fun toString(): String = "TimeInputPattern(separator=$separator)"

    /** Presets and the factory for other separators. */
    @ExperimentalOrreryApi
    public companion object {
        /** Hour and minute with a colon, `14:05`. */
        public val Colon: TimeInputPattern = of(":")

        /** Hour and minute with a dot, `14.05` (Finnish and others). */
        public val Dot: TimeInputPattern = of(".")

        /**
         * A pattern with the literal [separator] between hour and minute.
         *
         * @throws IllegalArgumentException if [separator] contains a digit or a control or bidi
         *   formatting character, or makes the pattern longer than 64 characters.
         */
        public fun of(separator: String = ":"): TimeInputPattern {
            val result =
                parseInputMask(
                    "HH" + quoteLiteral(separator) + "mm",
                    setOf(InputField.HOUR, InputField.MINUTE),
                ) { _, _ -> TIME_FIELD_WIDTH }
            val mask = requireNotNull(result.mask) { result.error.orEmpty() }
            return TimeInputPattern(mask, separator)
        }
    }
}

private fun padded(value: Int): String = buildString { appendPadded(this, value, TIME_FIELD_WIDTH) }

@OptIn(ExperimentalOrreryApi::class)
private fun periodOf(hour24: Int): DayPeriod = if (hour24 < NOON_HOUR) DayPeriod.Am else DayPeriod.Pm

private fun hour12Of(hour24: Int): Int = if (hour24 % NOON_HOUR == 0) NOON_HOUR else hour24 % NOON_HOUR

@OptIn(ExperimentalOrreryApi::class)
private fun hour24Of(
    hour12: Int,
    period: DayPeriod,
): Int = hour12 % NOON_HOUR + if (period == DayPeriod.Pm) NOON_HOUR else 0

/**
 * The 24-hour clock hour a pasted [hour] and [marker] name together, or null when they do not
 * settle it: 1..12 without a marker, an hour above 23, or a marker that contradicts the hour.
 */
@OptIn(ExperimentalOrreryApi::class)
internal fun resolveHour24(
    hour: Int,
    marker: DayPeriod?,
): Int? =
    when {
        hour in 1..NOON_HOUR -> marker?.let { hour24Of(hour, it) }
        hour > LAST_HOUR -> null
        else -> hour.takeIf { marker == null || marker == periodOf(hour) }
    }
