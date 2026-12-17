package me.kozakov.orrery.core

import kotlinx.datetime.YearMonth
import kotlinx.datetime.number
import me.kozakov.orrery.ExperimentalOrreryApi

private const val MONTH_YEAR_WIDTH = 4
private const val MONTH_SHORT_YEAR_WIDTH = 2
private const val MONTH_FIELD_WIDTH = 2
private const val CENTURY = 100
private const val DEFAULT_TWO_DIGIT_YEAR_BASE = 2000
private const val MAX_TWO_DIGIT_YEAR_BASE = 9900

/**
 * A masked numeric month input format such as `MM/yyyy`, `MM/yy` or `yyyy-MM`: the fields
 * `MM` and `yyyy` (or the two-digit `yy`) in either order, each exactly once, with any literal
 * text around and between them. It works like [DateInputPattern] for a [YearMonth], for example
 * a billing period or a card expiry date.
 *
 * Only years 1 to 9999 can be entered. With a two-digit year, `yy` names the year in the
 * hundred-year window that starts at [twoDigitYearBase]. Instances are immutable; get one from
 * [parse], [parseOrNull] or a preset such as [MmYyyy].
 *
 * @property pattern The normalized pattern: the month widened to `MM`, the year to `yyyy` (or
 *   `yy` when the pattern has exactly two year letters), e.g. `MM/yy`.
 * @property twoDigitYearBase First year of the window a two-digit year falls in: with 2000,
 *   `26` is 2026; with 1950, `26` is 2026 and `60` is 1960. Unused by four-digit-year patterns.
 */
@ExperimentalOrreryApi
@Suppress("TooManyFunctions") // The cohesive formatting, parsing and cursor-mapping surface of one value type.
public class MonthInputPattern private constructor(
    private val mask: InputMask,
    public val twoDigitYearBase: Int,
) {
    public val pattern: String = mask.pattern

    /** Digits in a complete input: 6 with a four-digit year, 4 with a two-digit one. */
    public val maxDigits: Int = mask.maxDigits

    private val shortYear: Boolean = mask.widthOf(InputField.YEAR) == MONTH_SHORT_YEAR_WIDTH

    /**
     * Formats [month] with this pattern, e.g. `12/2026` or `12/26`.
     *
     * @throws IllegalArgumentException if the year of [month] cannot be entered with this pattern:
     *   outside 1..9999, or for a two-digit year outside the window of [twoDigitYearBase].
     */
    public fun format(month: YearMonth): String = mask.format(digitsOf(month))

    /**
     * Shows [digits] with the pattern's literals: `"12"` gives `"12"` and `"1226"` gives `"12/26"`.
     * A literal appears only once a digit follows it or the input is complete. Text other than up to
     * [maxDigits] ASCII digits is first reduced to its leading digits, as by [extractDigits]
     * (without the ISO conversion), so `"2026-12"` gives `"20/2612"` for `MM/yyyy`.
     */
    public fun formatDigits(digits: String): String = mask.format(clean(digits))

    /**
     * The pattern as a hint for an empty field, e.g. `MM/YYYY`. [uppercase] converts each field's
     * letters (`MM`, `yyyy`, `yy`); literals are kept as they are.
     */
    public fun displayPlaceholder(uppercase: (String) -> String = { it.uppercase() }): String =
        mask.placeholder(uppercase)

    /**
     * The month named by exactly [maxDigits] ASCII digits in this pattern's field order, or null
     * when [digits] has another length or content, the month is not `01`..`12`, or the year is
     * outside 1..9999. Never throws.
     */
    public fun parse(digits: String): YearMonth? {
        if (digits.length != maxDigits || !mask.isClean(digits)) return null
        val month = fieldValue(digits, InputField.MONTH)
        val year = yearOf(fieldValue(digits, InputField.YEAR))
        val valid = month in 1..12 && year in MIN_INPUT_YEAR..MAX_INPUT_YEAR
        return if (valid) YearMonth(year, month) else null
    }

    /**
     * Reduces untrusted [rawInput] to the digit buffer of a month field: up to [maxDigits] ASCII
     * digits, in order, with decimal digits of any script made ASCII and everything else skipped.
     * Only the first 64 characters are looked at.
     *
     * With [allowIsoFallback], input that is exactly one valid ISO month `yyyy-MM` (surrounding
     * whitespace allowed) whose year this pattern can show is converted to this pattern's field
     * order: `2026-12` gives `122026` for `MM/yyyy` and `1226` for `MM/yy`.
     */
    public fun extractDigits(
        rawInput: String,
        allowIsoFallback: Boolean = true,
    ): String {
        if (allowIsoFallback) {
            val iso = readIsoFields(rawInput, withDay = false)
            if (iso != null && iso[1] in 1..12 && canShowYear(iso[0])) return digitsOf(iso[0], iso[1])
        }
        return mask.scanDigits(rawInput)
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

    override fun equals(other: Any?): Boolean =
        other is MonthInputPattern && mask == other.mask && twoDigitYearBase == other.twoDigitYearBase

    override fun hashCode(): Int = 31 * mask.hashCode() + twoDigitYearBase

    override fun toString(): String = "MonthInputPattern(pattern=$pattern, twoDigitYearBase=$twoDigitYearBase)"

    private fun clean(digits: String): String = if (mask.isClean(digits)) digits else mask.scanDigits(digits)

    private fun fieldValue(
        digits: String,
        field: InputField,
    ): Int = readNumber(digits, mask.offsetOf(field), mask.widthOf(field)) ?: 0

    private fun yearOf(entered: Int): Int {
        if (!shortYear) return entered
        val year = twoDigitYearBase - twoDigitYearBase % CENTURY + entered
        return if (year < twoDigitYearBase) year + CENTURY else year
    }

    private fun canShowYear(year: Int): Boolean =
        year in MIN_INPUT_YEAR..MAX_INPUT_YEAR &&
            (!shortYear || year in twoDigitYearBase until twoDigitYearBase + CENTURY)

    private fun digitsOf(month: YearMonth): String {
        require(canShowYear(month.year)) { "Year cannot be entered with this month input pattern" }
        return digitsOf(month.year, month.month.number)
    }

    private fun digitsOf(
        year: Int,
        month: Int,
    ): String {
        val out = StringBuilder(maxDigits)
        for (f in mask.fields) {
            when (f.field) {
                InputField.MONTH -> appendPadded(out, month, f.width)
                else -> appendPadded(out, if (shortYear) year % CENTURY else year, f.width)
            }
        }
        return out.toString()
    }

    /** Parsing entry points and common presets. */
    @ExperimentalOrreryApi
    public companion object {
        /** Month and four-digit year, `MM/yyyy`. */
        public val MmYyyy: MonthInputPattern = parse("MM/yyyy")

        /** Month and two-digit year, `MM/yy`, as on payment cards; years 2000..2099. */
        public val MmYy: MonthInputPattern = parse("MM/yy")

        /** ISO 8601, `yyyy-MM`. */
        public val Iso: MonthInputPattern = parse("yyyy-MM")

        /**
         * Parses a java.time style [pattern] with the fields `y` (or `u`) and `M` (or `L`), each
         * exactly once. The month is widened to `MM`; a year of exactly two letters stays `yy`
         * (a two-digit year in the window of [twoDigitYearBase], clamped to 0..9900), any other
         * year width becomes `yyyy`. Quoting works as in [DateInputPattern.parse].
         *
         * @throws IllegalArgumentException if [pattern] is longer than 64 characters, has an
         *   unterminated quote, a missing or repeated field, another unquoted ASCII letter, a
         *   digit, or a control or bidi formatting character.
         */
        public fun parse(
            pattern: String,
            twoDigitYearBase: Int = DEFAULT_TWO_DIGIT_YEAR_BASE,
        ): MonthInputPattern {
            val result = parseMonthMask(pattern)
            val mask = requireNotNull(result.mask) { result.error.orEmpty() }
            return MonthInputPattern(mask, twoDigitYearBase.coerceIn(0, MAX_TWO_DIGIT_YEAR_BASE))
        }

        /** Like [parse], but returns null instead of throwing for an invalid [pattern]. */
        public fun parseOrNull(
            pattern: String,
            twoDigitYearBase: Int = DEFAULT_TWO_DIGIT_YEAR_BASE,
        ): MonthInputPattern? =
            parseMonthMask(pattern).mask?.let {
                MonthInputPattern(it, twoDigitYearBase.coerceIn(0, MAX_TWO_DIGIT_YEAR_BASE))
            }

        private fun parseMonthMask(pattern: String): MaskParseResult =
            parseInputMask(pattern, setOf(InputField.YEAR, InputField.MONTH)) { field, letters ->
                when {
                    field == InputField.MONTH -> MONTH_FIELD_WIDTH.takeIf { letters <= MONTH_FIELD_WIDTH }
                    letters == MONTH_SHORT_YEAR_WIDTH -> MONTH_SHORT_YEAR_WIDTH
                    else -> MONTH_YEAR_WIDTH.takeIf { letters <= MONTH_YEAR_WIDTH }
                }
            }
    }
}
