package me.kozakov.orrery.core

/*
 * Shared engine behind DateInputPattern, MonthInputPattern (#198) and TimeInputPattern (#214): a pattern is a
 * leading literal followed by numeric fields, each with the literal that follows it.
 * Everything here is hand-written single-pass code over bounded input; no regular
 * expressions and no exceptions on the typing path. Entered digits and dates are never
 * logged: they can be birth dates or card expiry dates.
 */

/** Longest pattern [parseInputMask] accepts. */
internal const val MAX_PATTERN_LENGTH = 64

/** At most this many characters of user input are scanned, however long the paste. */
internal const val MAX_INPUT_SCAN_CHARS = 64

internal const val MIN_INPUT_YEAR = 1
internal const val MAX_INPUT_YEAR = 9999

private const val ISO_DATE_LENGTH = 10
private const val ISO_MONTH_LENGTH = 7
private const val ISO_YEAR_DIGITS = 4
private const val ISO_FIELD_DIGITS = 2
private val ISO_MONTH_FIELD_STARTS = listOf(0, ISO_YEAR_DIGITS + 1)
private val ISO_DATE_FIELD_STARTS = ISO_MONTH_FIELD_STARTS + (ISO_YEAR_DIGITS + ISO_FIELD_DIGITS + 2)

internal enum class InputField(
    val letter: Char,
) {
    YEAR('y'),
    MONTH('M'),
    DAY('d'),
    HOUR('H'),
    MINUTE('m'),
}

/** One numeric field of a mask and the literal shown after it (the trailing literal for the last field). */
internal class MaskField(
    val field: InputField,
    val width: Int,
    val separator: String,
)

internal class InputMask(
    private val leading: String,
    val fields: List<MaskField>,
) {
    val maxDigits: Int = fields.sumOf { it.width }

    /** The canonical pattern text: widened fields, literals quoted only where java.time needs it. */
    val pattern: String =
        buildString {
            append(quoteLiteral(leading))
            for (f in fields) {
                append(f.letters())
                append(quoteLiteral(f.separator))
            }
        }

    /** Index of the first digit of [field] in a full digit string. */
    fun offsetOf(field: InputField): Int {
        var offset = 0
        for (f in fields) {
            if (f.field == field) return offset
            offset += f.width
        }
        return -1
    }

    fun widthOf(field: InputField): Int = fields.firstOrNull { it.field == field }?.width ?: 0

    /** Whether [digits] is already 0..[maxDigits] ASCII digits. */
    fun isClean(digits: String): Boolean = digits.length <= maxDigits && digits.all { it in '0'..'9' }

    /** Up to [maxDigits] decimal digits of [raw] in order, as ASCII, scanning at most [MAX_INPUT_SCAN_CHARS]. */
    fun scanDigits(raw: String): String {
        val out = StringBuilder(maxDigits)
        val limit = minOf(raw.length, MAX_INPUT_SCAN_CHARS)
        var i = 0
        while (i < limit && out.length < maxDigits) {
            val digit = raw[i].digitToIntOrNull()
            if (digit != null) out.append('0' + digit)
            i++
        }
        return out.toString()
    }

    /** Inserts the literals around [digits], which must be clean (see [isClean]). */
    fun format(digits: String): String {
        val n = digits.length
        if (n == 0) return ""
        val out = StringBuilder(leading)
        var pos = 0
        for (f in fields) {
            val take = minOf(f.width, n - pos)
            if (take <= 0) break
            out.append(digits, pos, pos + take)
            pos += take
            // A separator only appears once the next digit exists (or the input is complete),
            // so backspace never has to delete a literal the user did not type.
            if (n > pos || n == maxDigits) out.append(f.separator)
        }
        return out.toString()
    }

    fun placeholder(uppercase: (String) -> String): String =
        buildString {
            append(leading)
            for (f in fields) {
                append(uppercase(f.letters()))
                append(f.separator)
            }
        }

    /** Length of [format] output for [digitsLength] digits. */
    fun displayLength(digitsLength: Int): Int {
        val n = digitsLength.coerceIn(0, maxDigits)
        if (n == 0) return 0
        var length = leading.length + n
        var cumulative = 0
        for (f in fields) {
            cumulative += f.width
            if (n > cumulative || n == maxDigits) length += f.separator.length
            if (cumulative >= n) break
        }
        return length
    }

    /**
     * Display offset of a cursor placed before digit [digitOffset] (after the last digit when it equals
     * the length). Total: both arguments are clamped, so it never throws and stays in the display bounds.
     */
    fun digitToDisplay(
        digitsLength: Int,
        digitOffset: Int,
    ): Int {
        val n = digitsLength.coerceIn(0, maxDigits)
        if (n == 0) return 0
        val k = digitOffset.coerceIn(0, n)
        var offset = leading.length + k
        var cumulative = 0
        for (f in fields) {
            cumulative += f.width
            if (cumulative < k || (cumulative == k && k < n)) offset += f.separator.length
        }
        return offset
    }

    /** Number of digits shown before display offset [displayOffset]. Total and clamped like [digitToDisplay]. */
    fun displayToDigit(
        digitsLength: Int,
        displayOffset: Int,
    ): Int {
        val n = digitsLength.coerceIn(0, maxDigits)
        if (n == 0) return 0
        val target = displayOffset.coerceIn(0, displayLength(n))
        var pos = leading.length
        if (target <= pos) return 0
        var cumulative = 0
        for (f in fields) {
            val take = minOf(f.width, n - cumulative)
            if (target <= pos + take) return cumulative + (target - pos)
            pos += take
            cumulative += take
            if (n > cumulative || n == maxDigits) pos += f.separator.length
            if (target <= pos) return cumulative
        }
        return n
    }

    override fun equals(other: Any?): Boolean = other is InputMask && pattern == other.pattern

    override fun hashCode(): Int = pattern.hashCode()
}

/** Result of [parseInputMask]: the mask, or why the pattern was rejected. */
internal class MaskParseResult(
    val mask: InputMask?,
    val error: String?,
)

/**
 * Parses an input [pattern] made of the [required] field letters (each exactly once) and
 * literals, java.time style: `'text'` quotes, `''` is a quote. `u` reads as `y` and `L` as `M`.
 * [widthFor] maps a field and its letter count to the normalized width, or null if unsupported.
 */
internal fun parseInputMask(
    pattern: String,
    required: Set<InputField>,
    widthFor: (InputField, Int) -> Int?,
): MaskParseResult {
    precheckPattern(pattern)?.let { return MaskParseResult(null, it) }
    val tokenizer = MaskTokenizer(pattern, required, widthFor)
    val error = tokenizer.run()
    return when {
        error != null -> MaskParseResult(null, error)
        tokenizer.fields.size != required.size ->
            MaskParseResult(null, "Input pattern must contain each of ${required.letters()} exactly once")
        else -> MaskParseResult(InputMask(tokenizer.leading, tokenizer.fields), null)
    }
}

private fun Set<InputField>.letters(): String = joinToString(", ") { it.letter.toString() }

private fun precheckPattern(pattern: String): String? =
    when {
        pattern.length > MAX_PATTERN_LENGTH -> "Input pattern is longer than $MAX_PATTERN_LENGTH characters"
        pattern.any { isForbiddenPatternChar(it) } -> "Input pattern contains a control or bidi character"
        pattern.any { it.digitToIntOrNull() != null } -> "Input pattern literals must not contain digits"
        else -> null
    }

private class MaskTokenizer(
    private val pattern: String,
    private val required: Set<InputField>,
    private val widthFor: (InputField, Int) -> Int?,
) {
    var leading: String = ""
    val fields = mutableListOf<MaskField>()
    private val literal = StringBuilder()
    private var pendingField: InputField? = null
    private var pendingWidth = 0

    /** Tokenizes the whole pattern; returns an error message or null. */
    fun run(): String? {
        var i = 0
        var error: String? = null
        while (i < pattern.length && error == null) {
            val c = pattern[i]
            val field = fieldOf(c)
            when {
                c == '\'' -> {
                    i = readQuoted(i) ?: pattern.length.also { error = "Unterminated quote in input pattern" }
                }
                field != null -> {
                    var end = i
                    while (end < pattern.length && pattern[end] == c) end++
                    error = addField(field, end - i)
                    i = end
                }
                c in 'a'..'z' || c in 'A'..'Z' -> error = "Unsupported letter '$c' in input pattern; quote literal text"
                else -> {
                    literal.append(c)
                    i++
                }
            }
        }
        flush()
        return error
    }

    private fun fieldOf(c: Char): InputField? =
        when (c) {
            'y', 'u' -> InputField.YEAR
            'M', 'L' -> InputField.MONTH
            'd' -> InputField.DAY
            'H' -> InputField.HOUR
            'm' -> InputField.MINUTE
            else -> null
        }?.takeIf { it in required }

    private fun addField(
        field: InputField,
        letters: Int,
    ): String? {
        val width = widthFor(field, letters) ?: return "Unsupported field width $letters for '${field.letter}'"
        if (field == pendingField || fields.any { it.field == field }) {
            return "Field '${field.letter}' appears more than once in input pattern"
        }
        flush()
        pendingField = field
        pendingWidth = width
        return null
    }

    /** Attaches the collected literal to the previous field, or makes it the leading literal. */
    private fun flush() {
        val text = literal.toString()
        literal.clear()
        val previous = pendingField
        if (previous == null) {
            leading += text
        } else {
            fields += MaskField(previous, pendingWidth, text)
            pendingField = null
        }
    }

    /**
     * Reads the quoted text opening at [start] into the literal; returns the index after it, or
     * null if unterminated.
     */
    private fun readQuoted(start: Int): Int? {
        var i = start + 1
        if (i < pattern.length && pattern[i] == '\'') {
            literal.append('\'')
            return i + 1
        }
        while (i < pattern.length) {
            when {
                pattern[i] != '\'' -> literal.append(pattern[i++])
                i + 1 < pattern.length && pattern[i + 1] == '\'' -> {
                    literal.append('\'')
                    i += 2
                }
                else -> return i + 1
            }
        }
        return null
    }
}

/**
 * C0/C1 controls, DEL, line/paragraph separators and the Unicode bidi controls: they could hide
 * or reorder what the user sees (Trojan Source style), so a pattern may not contain them.
 */
internal fun isForbiddenPatternChar(c: Char): Boolean =
    c < ' ' ||
        c in '\u007F'..'\u009F' ||
        c == '\u061C' ||
        c == '\u200E' ||
        c == '\u200F' ||
        c in '\u2028'..'\u202E' ||
        c in '\u2066'..'\u2069'

/**
 * Quotes [text] when java.time would read part of it as a pattern letter or reserved symbol.
 * Text made only of apostrophes is written as doubled apostrophes without outer quotes:
 * `''''` would read back as two apostrophes, `''` reads back as one.
 */
internal fun quoteLiteral(text: String): String =
    when {
        text.isNotEmpty() && text.all { it == '\'' } -> text.replace("'", "''")
        text.any { it in 'a'..'z' || it in 'A'..'Z' || it in "'[]{}#" } -> "'" + text.replace("'", "''") + "'"
        else -> text
    }

/**
 * Reads an exact ISO `yyyy-MM-dd` ([withDay]) or `yyyy-MM` value from [raw], surrounding whitespace
 * and invisible format characters allowed, and returns its numeric fields (not yet range-checked);
 * null for anything else, including input longer than [MAX_INPUT_SCAN_CHARS].
 */
internal fun readIsoFields(
    raw: String,
    withDay: Boolean,
): IntArray? {
    val iso = if (raw.length > MAX_INPUT_SCAN_CHARS) "" else raw.trim { isIsoPaddingChar(it) }
    val fieldStarts = if (withDay) ISO_DATE_FIELD_STARTS else ISO_MONTH_FIELD_STARTS
    val expected = if (withDay) ISO_DATE_LENGTH else ISO_MONTH_LENGTH
    if (iso.length != expected || fieldStarts.drop(1).any { iso[it - 1] != '-' }) return null
    val values = IntArray(fieldStarts.size)
    for (i in fieldStarts.indices) {
        val width = if (i == 0) ISO_YEAR_DIGITS else ISO_FIELD_DIGITS
        values[i] = readNumber(iso, fieldStarts[i], width) ?: return null
    }
    return values
}

/**
 * Whitespace, or an invisible format character (category Cf: LRM/RLM, ALM, the bidi embeddings,
 * overrides and isolates, zero-width spaces and joiners, the BOM) that copying from RTL UIs,
 * spreadsheets or CSV files often leaves around a value.
 */
private fun isIsoPaddingChar(c: Char): Boolean = c.isWhitespace() || c.category == CharCategory.FORMAT

private fun MaskField.letters(): String = field.letter.toString().repeat(width)

/** Value of the [count] decimal digits (any script) at [start], or null if one is not a digit. */
internal fun readNumber(
    text: String,
    start: Int,
    count: Int,
): Int? {
    var value = 0
    for (i in start until start + count) {
        val digit = text[i].digitToIntOrNull() ?: return null
        value = value * 10 + digit
    }
    return value
}

// isLeapYear and daysInMonth are shared with RecurrenceExpansion.kt.

/** Whether the fields name a real Gregorian date in years 1..9999, checked without exceptions. */
internal fun isValidInputDate(
    year: Int,
    month: Int,
    day: Int,
): Boolean = year in MIN_INPUT_YEAR..MAX_INPUT_YEAR && month in 1..12 && day in 1..daysInMonth(year, month)

/** Appends [value] to [out] zero-padded to [width] digits. */
internal fun appendPadded(
    out: StringBuilder,
    value: Int,
    width: Int,
) {
    val text = value.toString()
    repeat(width - text.length) { out.append('0') }
    out.append(text)
}
