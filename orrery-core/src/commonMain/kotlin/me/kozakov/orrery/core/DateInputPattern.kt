package me.kozakov.orrery.core

import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import me.kozakov.orrery.ExperimentalOrreryApi

private const val DATE_YEAR_WIDTH = 4
private const val DATE_FIELD_WIDTH = 2

/**
 * A masked numeric date input format such as `dd.MM.yyyy`, `MM/dd/yyyy` or `yyyy年MM月dd日`:
 * the three fields `yyyy`, `MM` and `dd` in any order, each exactly once, with any literal
 * text around and between them.
 *
 * A date field keeps only the digits the user typed (at most [maxDigits], always 8) and shows
 * them through [formatDigits]; [digitToDisplayOffset] and [displayToDigitOffset] map cursor
 * positions between the two. [extractDigits] turns untrusted text (typing, pastes, restored
 * state) into that digit buffer, [parse] reads a complete buffer strictly, and
 * [validateDateInput] adds the range and disabled-date checks.
 *
 * Only years 1 to 9999 can be entered. Instances are immutable; get one from [parse],
 * [parseOrNull] or a preset such as [Iso].
 *
 * @property pattern The normalized pattern: every field widened to `yyyy`, `MM` or `dd`, and
 *   literals quoted only where java.time would read them as pattern letters, e.g. `dd.MM.yyyy`.
 */
@ExperimentalOrreryApi
@Suppress("TooManyFunctions") // The cohesive formatting, parsing and cursor-mapping surface of one value type.
public class DateInputPattern private constructor(
    private val mask: InputMask,
) {
    public val pattern: String = mask.pattern

    /** Digits in a complete input: always 8 (four for the year, two each for month and day). */
    public val maxDigits: Int = mask.maxDigits

    /**
     * Formats [date] with this pattern, e.g. `16.12.2026`.
     *
     * @throws IllegalArgumentException if the year of [date] is outside 1..9999.
     */
    public fun format(date: LocalDate): String = mask.format(digitsOf(date))

    /**
     * Shows [digits] with the pattern's literals, as a masked field displays them: `"1612"` gives
     * `"16.12"` and `"16122026"` gives `"16.12.2026"`. A literal appears only once a digit follows
     * it or the input is complete, so a partial input never ends in a separator.
     *
     * [digits] is normally the output of [extractDigits]; any other text is first reduced to its
     * leading digits the same way (without the ISO conversion), so the result is always bounded.
     */
    public fun formatDigits(digits: String): String = mask.format(clean(digits))

    /**
     * The pattern as a hint for an empty field, e.g. `DD.MM.YYYY` or `YYYY年MM月DD日`.
     * [uppercase] converts each field's letters (`dd`, `MM`, `yyyy`); pass a locale-aware
     * function where needed. Literals are kept as they are.
     */
    public fun displayPlaceholder(uppercase: (String) -> String = { it.uppercase() }): String =
        mask.placeholder(uppercase)

    /**
     * The date named by exactly [maxDigits] ASCII digits in this pattern's field order, or null
     * when [digits] has another length or content or names no real date (for example February 29
     * in a common year, month `00` or `13`, day `00` or `32`, or year `0000`). Never throws.
     */
    public fun parse(digits: String): LocalDate? {
        if (digits.length != maxDigits || !mask.isClean(digits)) return null
        val year = fieldValue(digits, InputField.YEAR)
        val month = fieldValue(digits, InputField.MONTH)
        val day = fieldValue(digits, InputField.DAY)
        return if (isValidInputDate(year, month, day)) LocalDate(year, month, day) else null
    }

    /**
     * Reduces untrusted [rawInput] to the digit buffer of a date field: up to [maxDigits] ASCII
     * digits, in order. Decimal digits of any script (fullwidth `１`, Arabic-Indic `١`, ...) become
     * ASCII; everything else is skipped. Only the first 64 characters are looked at, so a pasted
     * megabyte costs the same as a keystroke.
     *
     * With [allowIsoFallback], input that is exactly one valid ISO date `yyyy-MM-dd` (surrounding
     * whitespace allowed) is converted to this pattern's field order, so pasting `2026-12-16` into
     * a `dd.MM.yyyy` field gives `16122026` rather than `20261216`.
     */
    public fun extractDigits(
        rawInput: String,
        allowIsoFallback: Boolean = true,
    ): String {
        if (allowIsoFallback) {
            val iso = readIsoFields(rawInput, withDay = true)
            if (iso != null && isValidInputDate(iso[0], iso[1], iso[2])) {
                return digitsOf(iso[0], iso[1], iso[2])
            }
        }
        return mask.scanDigits(rawInput)
    }

    /**
     * The offset in [formatDigits] output of a cursor that sits before digit [digitOffset] of a
     * [digitsLength]-digit buffer (after the last digit when [digitOffset] equals the length).
     * Total and monotonic: out-of-range arguments are clamped, so it suits Compose `OffsetMapping`.
     */
    public fun digitToDisplayOffset(
        digitsLength: Int,
        digitOffset: Int,
    ): Int = mask.digitToDisplay(digitsLength, digitOffset)

    /**
     * The number of digits of a [digitsLength]-digit buffer shown before [displayOffset] in the
     * [formatDigits] output; the inverse of [digitToDisplayOffset]. Total and monotonic like it.
     */
    public fun displayToDigitOffset(
        digitsLength: Int,
        displayOffset: Int,
    ): Int = mask.displayToDigit(digitsLength, displayOffset)

    override fun equals(other: Any?): Boolean = other is DateInputPattern && mask == other.mask

    override fun hashCode(): Int = mask.hashCode()

    override fun toString(): String = "DateInputPattern(pattern=$pattern)"

    private fun clean(digits: String): String = if (mask.isClean(digits)) digits else mask.scanDigits(digits)

    private fun fieldValue(
        digits: String,
        field: InputField,
    ): Int {
        val start = mask.offsetOf(field)
        return readNumber(digits, start, mask.widthOf(field)) ?: 0
    }

    private fun digitsOf(date: LocalDate): String {
        require(date.year in MIN_INPUT_YEAR..MAX_INPUT_YEAR) { "Date input supports years 1..9999" }
        return digitsOf(date.year, date.month.number, date.day)
    }

    private fun digitsOf(
        year: Int,
        month: Int,
        day: Int,
    ): String {
        val out = StringBuilder(maxDigits)
        for (f in mask.fields) {
            val value =
                when (f.field) {
                    InputField.YEAR -> year
                    InputField.MONTH -> month
                    InputField.DAY -> day
                }
            appendPadded(out, value, f.width)
        }
        return out.toString()
    }

    /** Parsing entry points and common presets. */
    @ExperimentalOrreryApi
    public companion object {
        /** ISO 8601, `yyyy-MM-dd`. */
        public val Iso: DateInputPattern = parse("yyyy-MM-dd")

        /** United States, `MM/dd/yyyy`. */
        public val Us: DateInputPattern = parse("MM/dd/yyyy")

        /** Dotted day-month-year, `dd.MM.yyyy` (German, Ukrainian and others). */
        public val European: DateInputPattern = parse("dd.MM.yyyy")

        /** Slashed day-month-year, `dd/MM/yyyy` (Spanish, British and others). */
        public val SlashDmy: DateInputPattern = parse("dd/MM/yyyy")

        /** Slashed year-month-day, `yyyy/MM/dd` (Japanese, Chinese). */
        public val Japanese: DateInputPattern = parse("yyyy/MM/dd")

        /**
         * Parses a java.time style [pattern] with the fields `y` (or `u`), `M` (or `L`) and `d`,
         * each exactly once and of any width up to `yyyy`, `MM` and `dd`, to which it is widened
         * (`d/M/yy` becomes `dd/MM/yyyy`). Text in single quotes is literal and `''` is a quote;
         * other non-letter characters are literal as well.
         *
         * @throws IllegalArgumentException if [pattern] is longer than 64 characters, has an
         *   unterminated quote, a missing or repeated field, another unquoted ASCII letter, a
         *   digit, or a control or bidi formatting character.
         */
        public fun parse(pattern: String): DateInputPattern {
            val result = parseDateMask(pattern)
            val mask = requireNotNull(result.mask) { result.error.orEmpty() }
            return DateInputPattern(mask)
        }

        /** Like [parse], but returns null instead of throwing for an invalid [pattern]. */
        public fun parseOrNull(pattern: String): DateInputPattern? =
            parseDateMask(pattern).mask?.let(::DateInputPattern)

        private fun parseDateMask(pattern: String): MaskParseResult =
            parseInputMask(pattern, setOf(InputField.YEAR, InputField.MONTH, InputField.DAY)) { field, letters ->
                when (field) {
                    InputField.YEAR -> DATE_YEAR_WIDTH.takeIf { letters <= DATE_YEAR_WIDTH }
                    else -> DATE_FIELD_WIDTH.takeIf { letters <= DATE_FIELD_WIDTH }
                }
            }
    }
}
