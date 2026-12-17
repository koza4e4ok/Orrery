@file:OptIn(InternalOrreryApi::class) // restore() and incompleteIsError are shared with orrery-views.

package me.kozakov.orrery.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.intl.Locale
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.InternalOrreryApi
import me.kozakov.orrery.core.DateInputPattern
import me.kozakov.orrery.core.DateInputValidation
import me.kozakov.orrery.core.DisabledDates
import me.kozakov.orrery.core.MonthInputPattern
import me.kozakov.orrery.core.MonthInputValidation
import me.kozakov.orrery.core.validateDateInput
import me.kozakov.orrery.core.validateMonthInput

private const val MIN_FIELD_YEAR = 1
private const val MAX_FIELD_YEAR = 9999

/**
 * State for [OrreryOutlinedDateField] and [OrreryDateField]: the digits typed so far
 * ([rawDigits]), their [validation] against [minDate], [maxDate] and [disabledDates], and the
 * resulting [value]. Partial and invalid input is kept as typed, so it survives recomposition
 * and, through [rememberOrreryDateFieldState], process death.
 *
 * An [DateInputValidation.Incomplete] input is not an error while the user types; [validate]
 * (called by the field on Enter and when it loses focus) makes it one until the next edit.
 */
@ExperimentalOrreryApi
@Stable
public class OrreryDateFieldState internal constructor(
    initialDigits: String,
    pattern: DateInputPattern,
    minDate: LocalDate?,
    maxDate: LocalDate?,
    disabledDates: DisabledDates,
) {
    /** The input format; follows the locale unless a pattern was passed to [rememberOrreryDateFieldState]. */
    public var pattern: DateInputPattern by mutableStateOf(pattern)
        private set

    /** Earliest accepted date (inclusive), or null for no bound. */
    public var minDate: LocalDate? by mutableStateOf(minDate)
        internal set

    /** Latest accepted date (inclusive), or null for no bound. */
    public var maxDate: LocalDate? by mutableStateOf(maxDate)
        internal set

    /** Dates the field rejects even inside [minDate]..[maxDate]. */
    public var disabledDates: DisabledDates by mutableStateOf(disabledDates)
        internal set

    /** The typed digits in [pattern]'s field order: 0 to 8 ASCII digits, without separators. Snapshot state. */
    public var rawDigits: String by mutableStateOf(pattern.extractDigits(initialDigits, allowIsoFallback = false))
        private set

    /** Whether an incomplete entry currently shows as an error; for orrery-views' saved state. */
    @InternalOrreryApi
    public var incompleteIsError: Boolean by mutableStateOf(false)
        private set

    private val validationState =
        derivedStateOf { validateDateInput(rawDigits, this.pattern, this.minDate, this.maxDate, this.disabledDates) }

    /** The current input checked against the pattern, the bounds and the disabled dates. Snapshot-observable. */
    public val validation: DateInputValidation
        get() = validationState.value

    /** The entered date when [validation] is [DateInputValidation.Valid], else null. */
    public val value: LocalDate?
        get() = (validation as? DateInputValidation.Valid)?.date

    /**
     * Whether the field shows an error: an impossible, out-of-range or disabled date, or an
     * incomplete one after [validate].
     */
    public val isError: Boolean
        get() =
            when (validation) {
                DateInputValidation.Empty, is DateInputValidation.Valid -> false
                is DateInputValidation.Incomplete -> incompleteIsError
                else -> true
            }

    /**
     * Shows [date] in the field, or clears it when null; clears a pending incomplete error.
     * A date outside the years 1..9999, which the field cannot show, also clears it.
     */
    public fun setDate(date: LocalDate?) {
        rawDigits = date?.let { digitsOf(it, pattern) }.orEmpty()
        incompleteIsError = false
    }

    /** Empties the field. */
    public fun clear(): Unit = setDate(null)

    /** Marks an incomplete input as an error and returns whether the input is a valid date. */
    public fun validate(): Boolean {
        incompleteIsError = true
        return validation is DateInputValidation.Valid
    }

    /**
     * Restores digits saved outside Compose (orrery-views), like [saver]: [digits] are read in
     * [savedPattern], the pattern they were typed in, through its bounded extractor, and then
     * moved to the current [pattern] by [updatePattern], so they are never transposed (a
     * complete date is rewritten in the current field order, a partial one in another order is
     * cleared).
     */
    @InternalOrreryApi
    public fun restore(
        digits: String,
        incompleteIsError: Boolean,
        savedPattern: DateInputPattern,
    ) {
        val current = pattern
        pattern = savedPattern
        rawDigits = savedPattern.extractDigits(digits, allowIsoFallback = false)
        this.incompleteIsError = incompleteIsError
        updatePattern(current)
    }

    /** Takes text typed or pasted into the field; a pasted ISO date is reordered to [pattern]. */
    internal fun input(text: String) {
        val digits = pattern.extractDigits(text)
        if (digits != rawDigits) incompleteIsError = false
        rawDigits = digits
    }

    /**
     * Switches to [newPattern] (after a locale change) without ever reinterpreting digits:
     * a complete date is rewritten in the new field order, a partial input is kept only when
     * the order is unchanged and cleared otherwise.
     */
    internal fun updatePattern(newPattern: DateInputPattern) {
        val old = pattern
        if (newPattern == old) return
        val date =
            when (val v = validation) {
                is DateInputValidation.Valid -> v.date
                is DateInputValidation.OutOfRange -> v.date
                is DateInputValidation.Disabled -> v.date
                else -> null
            }
        pattern = newPattern
        rawDigits =
            when {
                date != null -> digitsOf(date, newPattern).orEmpty()
                sameFieldOrder(old, newPattern) -> rawDigits
                else -> ""
            }
    }

    internal companion object {
        internal fun saver(
            pattern: DateInputPattern,
            minDate: LocalDate?,
            maxDate: LocalDate?,
            disabledDates: DisabledDates,
        ): Saver<OrreryDateFieldState, Any> =
            listSaver(
                save = { listOf(it.rawDigits, it.pattern.pattern, it.incompleteIsError) },
                restore = { saved ->
                    // Restored text is untrusted: an unknown pattern falls back to the current one,
                    // and the digits go through the bounded extractor again.
                    val restoredPattern = DateInputPattern.parseOrNull(saved[1] as String) ?: pattern
                    OrreryDateFieldState(saved[0] as String, restoredPattern, minDate, maxDate, disabledDates).apply {
                        incompleteIsError = saved[2] as Boolean
                        updatePattern(pattern)
                    }
                },
            )

        private val ORDER_PROBE = LocalDate(1234, 5, 6)

        private fun sameFieldOrder(
            a: DateInputPattern,
            b: DateInputPattern,
        ): Boolean = digitsOf(ORDER_PROBE, a) == digitsOf(ORDER_PROBE, b)

        private fun digitsOf(
            date: LocalDate,
            pattern: DateInputPattern,
        ): String? =
            if (date.year in MIN_FIELD_YEAR..MAX_FIELD_YEAR) {
                pattern.extractDigits(pattern.format(date), allowIsoFallback = false)
            } else {
                null
            }
    }
}

/**
 * Remembers a saveable [OrreryDateFieldState]. With [pattern] null the field uses the current
 * locale's numeric date format (`MM/dd/yyyy`, `dd.MM.yyyy`, `yyyy/MM/dd`, ...) and follows
 * locale changes without transposing digits. Changes to [minDate], [maxDate] and
 * [disabledDates] apply to the existing state; [initialDate] is read only on creation.
 */
@ExperimentalOrreryApi
@Composable
public fun rememberOrreryDateFieldState(
    initialDate: LocalDate? = null,
    minDate: LocalDate? = null,
    maxDate: LocalDate? = null,
    disabledDates: DisabledDates = DisabledDates.None,
    pattern: DateInputPattern? = null,
): OrreryDateFieldState {
    val locale = Locale.current
    val resolved = pattern ?: remember(locale) { localeDateInputPattern() }
    val state =
        rememberSaveable(saver = OrreryDateFieldState.saver(resolved, minDate, maxDate, disabledDates)) {
            OrreryDateFieldState("", resolved, minDate, maxDate, disabledDates).apply { setDate(initialDate) }
        }
    SideEffect {
        state.updatePattern(resolved)
        state.minDate = minDate
        state.maxDate = maxDate
        state.disabledDates = disabledDates
    }
    return state
}

/**
 * State for [OrreryOutlinedMonthField] and [OrreryMonthField]: the typed digits ([rawDigits]),
 * their [validation] against [minMonth] and [maxMonth], and the resulting [value]. Behaves like
 * [OrreryDateFieldState] for months.
 */
@ExperimentalOrreryApi
@Stable
public class OrreryMonthFieldState internal constructor(
    initialDigits: String,
    pattern: MonthInputPattern,
    minMonth: YearMonth?,
    maxMonth: YearMonth?,
) {
    /** The input format; follows the locale unless a pattern was passed to [rememberOrreryMonthFieldState]. */
    public var pattern: MonthInputPattern by mutableStateOf(pattern)
        private set

    /** Earliest accepted month (inclusive), or null for no bound. */
    public var minMonth: YearMonth? by mutableStateOf(minMonth)
        internal set

    /** Latest accepted month (inclusive), or null for no bound. */
    public var maxMonth: YearMonth? by mutableStateOf(maxMonth)
        internal set

    /** The typed digits in [pattern]'s field order, without separators. Snapshot state. */
    public var rawDigits: String by mutableStateOf(pattern.extractDigits(initialDigits, allowIsoFallback = false))
        private set

    /** Whether an incomplete entry currently shows as an error; for orrery-views' saved state. */
    @InternalOrreryApi
    public var incompleteIsError: Boolean by mutableStateOf(false)
        private set

    private val validationState =
        derivedStateOf { validateMonthInput(rawDigits, this.pattern, this.minMonth, this.maxMonth) }

    /** The current input checked against the pattern and the bounds. Snapshot-observable. */
    public val validation: MonthInputValidation
        get() = validationState.value

    /** The entered month when [validation] is [MonthInputValidation.Valid], else null. */
    public val value: YearMonth?
        get() = (validation as? MonthInputValidation.Valid)?.month

    /** Whether the field shows an error: an impossible or out-of-range month, or an incomplete one after [validate]. */
    public val isError: Boolean
        get() =
            when (validation) {
                MonthInputValidation.Empty, is MonthInputValidation.Valid -> false
                is MonthInputValidation.Incomplete -> incompleteIsError
                else -> true
            }

    /** Shows [month] in the field, or clears it when null or when [pattern] cannot show its year. */
    public fun setMonth(month: YearMonth?) {
        rawDigits = month?.let { digitsOf(it, pattern) }.orEmpty()
        incompleteIsError = false
    }

    /** Empties the field. */
    public fun clear(): Unit = setMonth(null)

    /** Marks an incomplete input as an error and returns whether the input is a valid month. */
    public fun validate(): Boolean {
        incompleteIsError = true
        return validation is MonthInputValidation.Valid
    }

    /** Like [OrreryDateFieldState.restore]: reads [digits] in [savedPattern], then moves them to [pattern]. */
    @InternalOrreryApi
    public fun restore(
        digits: String,
        incompleteIsError: Boolean,
        savedPattern: MonthInputPattern,
    ) {
        val current = pattern
        pattern = savedPattern
        rawDigits = savedPattern.extractDigits(digits, allowIsoFallback = false)
        this.incompleteIsError = incompleteIsError
        updatePattern(current)
    }

    internal fun input(text: String) {
        val digits = pattern.extractDigits(text)
        if (digits != rawDigits) incompleteIsError = false
        rawDigits = digits
    }

    /** Like [OrreryDateFieldState.updatePattern]: never reinterprets digits in another field order. */
    internal fun updatePattern(newPattern: MonthInputPattern) {
        val old = pattern
        if (newPattern == old) return
        val month =
            when (val v = validation) {
                is MonthInputValidation.Valid -> v.month
                is MonthInputValidation.OutOfRange -> v.month
                else -> null
            }
        pattern = newPattern
        rawDigits =
            when {
                month != null -> digitsOf(month, newPattern).orEmpty()
                sameFieldOrder(old, newPattern) -> rawDigits
                else -> ""
            }
    }

    internal companion object {
        internal fun saver(
            pattern: MonthInputPattern,
            minMonth: YearMonth?,
            maxMonth: YearMonth?,
        ): Saver<OrreryMonthFieldState, Any> =
            listSaver(
                save = { listOf(it.rawDigits, it.pattern.pattern, it.pattern.twoDigitYearBase, it.incompleteIsError) },
                restore = { saved ->
                    val restoredPattern =
                        MonthInputPattern.parseOrNull(saved[1] as String, saved[2] as Int) ?: pattern
                    OrreryMonthFieldState(saved[0] as String, restoredPattern, minMonth, maxMonth).apply {
                        incompleteIsError = saved[3] as Boolean
                        updatePattern(pattern)
                    }
                },
            )

        private val ORDER_PROBE = YearMonth(2034, 5)
        private const val SHORT_YEAR_DIGITS = 4
        private const val CENTURY = 100

        private fun orderProbeFor(pattern: MonthInputPattern): YearMonth {
            if (pattern.maxDigits != SHORT_YEAR_DIGITS) return ORDER_PROBE
            val base = pattern.twoDigitYearBase
            val candidate = base - base % CENTURY + ORDER_PROBE.year % CENTURY
            val year = if (candidate < base) candidate + CENTURY else candidate
            return YearMonth(year, ORDER_PROBE.month)
        }

        private fun sameFieldOrder(
            a: MonthInputPattern,
            b: MonthInputPattern,
        ): Boolean {
            if (a.maxDigits != b.maxDigits) return false
            val da = digitsOf(orderProbeFor(a), a)
            val db = digitsOf(orderProbeFor(b), b)
            return da != null && da == db
        }

        private fun digitsOf(
            month: YearMonth,
            pattern: MonthInputPattern,
        ): String? =
            try {
                pattern.extractDigits(pattern.format(month), allowIsoFallback = false)
            } catch (_: IllegalArgumentException) {
                null // A year the pattern cannot show (outside 1..9999 or a yy window).
            }
    }
}

/**
 * Remembers a saveable [OrreryMonthFieldState]. With [pattern] null the field uses the current
 * locale's numeric month format (`MM/yyyy`, `MM.yyyy`, `yyyy/MM`, ...) and follows locale
 * changes; pass [MonthInputPattern.MmYy] for a card-expiry field.
 */
@ExperimentalOrreryApi
@Composable
public fun rememberOrreryMonthFieldState(
    initialMonth: YearMonth? = null,
    minMonth: YearMonth? = null,
    maxMonth: YearMonth? = null,
    pattern: MonthInputPattern? = null,
): OrreryMonthFieldState {
    val locale = Locale.current
    val resolved = pattern ?: remember(locale) { localeMonthInputPattern() }
    val state =
        rememberSaveable(saver = OrreryMonthFieldState.saver(resolved, minMonth, maxMonth)) {
            OrreryMonthFieldState("", resolved, minMonth, maxMonth).apply { setMonth(initialMonth) }
        }
    SideEffect {
        state.updatePattern(resolved)
        state.minMonth = minMonth
        state.maxMonth = maxMonth
    }
    return state
}
