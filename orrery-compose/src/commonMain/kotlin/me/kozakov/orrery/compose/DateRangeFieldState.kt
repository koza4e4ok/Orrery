@file:OptIn(InternalOrreryApi::class) // The saved-state members are shared with orrery-views.

package me.kozakov.orrery.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.intl.Locale
import kotlinx.datetime.LocalDate
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.InternalOrreryApi
import me.kozakov.orrery.core.DateInputPattern
import me.kozakov.orrery.core.DateInputValidation
import me.kozakov.orrery.core.DateRangeInputValidation
import me.kozakov.orrery.core.DisabledDates
import me.kozakov.orrery.core.validateDateRangeInput

/**
 * State for [OrreryOutlinedDateRangeField] and [OrreryDateRangeField]: one
 * [OrreryDateFieldState] for each end, their combined [validation], and the resulting [value].
 * Partial and invalid input is kept as typed, so it survives recomposition and, through
 * [rememberOrreryDateRangeFieldState], process death.
 *
 * An unfinished or missing end is not an error while the user types; [validate] (called when
 * focus leaves the whole field and on the end field's IME action) makes it one until the next
 * edit. A complete range that breaks a rule is an error at once.
 */
@ExperimentalOrreryApi
@Stable
public class OrreryDateRangeFieldState internal constructor(
    pattern: DateInputPattern,
    minDate: LocalDate? = null,
    maxDate: LocalDate? = null,
    disabledDates: DisabledDates = DisabledDates.None,
    disallowDisabledInRange: Boolean = false,
    minRangeDays: Int = 1,
    maxRangeDays: Int? = null,
) {
    init {
        requireValidRangeDays(minRangeDays, maxRangeDays)
    }

    /** The start date's own state: its digits, pattern and validation. */
    public val startState: OrreryDateFieldState = OrreryDateFieldState("", pattern, minDate, maxDate, disabledDates)

    /** The end date's own state: its digits, pattern and validation. */
    public val endState: OrreryDateFieldState = OrreryDateFieldState("", pattern, minDate, maxDate, disabledDates)

    /** The input format of both ends, by default the locale's; see [rememberOrreryDateRangeFieldState]. */
    public val pattern: DateInputPattern
        get() = startState.pattern

    /** Earliest accepted date (inclusive), or null for no bound. */
    public val minDate: LocalDate?
        get() = startState.minDate

    /** Latest accepted date (inclusive), or null for no bound. */
    public val maxDate: LocalDate?
        get() = startState.maxDate

    /** Dates neither end accepts; see [disallowDisabledInRange] for the days between them. */
    public val disabledDates: DisabledDates
        get() = startState.disabledDates

    /** Whether a range may not contain a disabled date between its ends. */
    public var disallowDisabledInRange: Boolean by mutableStateOf(disallowDisabledInRange)
        private set

    /** Fewest days in a range, counting both ends. */
    public var minRangeDays: Int by mutableStateOf(minRangeDays)
        private set

    /** Most days in a range, counting both ends, or null for no limit. */
    public var maxRangeDays: Int? by mutableStateOf(maxRangeDays)
        private set

    /** Whether an empty end next to a filled one currently shows as an error; for orrery-views' saved state. */
    @InternalOrreryApi
    public var missingEndIsError: Boolean by mutableStateOf(false)
        private set

    private val validationState =
        derivedStateOf {
            validateDateRangeInput(
                startDigits = startState.rawDigits,
                endDigits = endState.rawDigits,
                pattern = this.pattern,
                minDate = this.minDate,
                maxDate = this.maxDate,
                disabledDates = this.disabledDates,
                disallowDisabledInRange = this.disallowDisabledInRange,
                minRangeDays = this.minRangeDays,
                maxRangeDays = this.maxRangeDays,
            )
        }

    /** Both inputs checked against the pattern, the bounds and the range rules. Snapshot-observable. */
    public val validation: DateRangeInputValidation
        get() = validationState.value

    /** The start date when it is valid by itself, even while [value] is null. */
    public val startDate: LocalDate?
        get() = startState.value

    /** The end date when it is valid by itself, even while [value] is null. */
    public val endDate: LocalDate?
        get() = endState.value

    /** The entered range when [validation] is [DateRangeInputValidation.Valid], else null. */
    public val value: ClosedRange<LocalDate>?
        get() = (validation as? DateRangeInputValidation.Valid)?.range

    /**
     * Whether the field shows an error: a wrong date in either end, a range that breaks a rule,
     * or an unfinished or missing end after [validate].
     */
    public val isError: Boolean
        get() =
            when (validation) {
                DateRangeInputValidation.Empty, is DateRangeInputValidation.Valid -> false
                is DateRangeInputValidation.Partial ->
                    startState.isError || endState.isError || isStartMissing || isEndMissing
                else -> true
            }

    internal val isStartMissing: Boolean
        get() = missingEndIsError && startState.isEmpty && !endState.isEmpty

    internal val isEndMissing: Boolean
        get() = missingEndIsError && endState.isEmpty && !startState.isEmpty

    /**
     * Shows [start] and [end] in the field; null empties that end. Clears pending errors for
     * unfinished and missing input. The dates are validated like typed ones, not corrected.
     */
    public fun setRange(
        start: LocalDate?,
        end: LocalDate?,
    ) {
        startState.setDate(start)
        endState.setDate(end)
        missingEndIsError = false
    }

    /** Empties both ends. */
    public fun clear(): Unit = setRange(null, null)

    /** Marks an unfinished or missing end as an error and returns whether the input is a valid range. */
    public fun validate(): Boolean {
        startState.validate()
        endState.validate()
        missingEndIsError = startState.isEmpty != endState.isEmpty
        return validation is DateRangeInputValidation.Valid
    }

    /**
     * Restores input saved as text, as [OrreryDateFieldState.restore] does for one date: both
     * ends are read in [savedPattern] and moved to the current [pattern], so digits are never
     * transposed.
     */
    @InternalOrreryApi
    @Suppress("LongParameterList")
    public fun restore(
        startDigits: String,
        endDigits: String,
        startIncompleteIsError: Boolean,
        endIncompleteIsError: Boolean,
        missingEndIsError: Boolean,
        savedPattern: DateInputPattern,
    ) {
        startState.restore(startDigits, startIncompleteIsError, savedPattern)
        endState.restore(endDigits, endIncompleteIsError, savedPattern)
        this.missingEndIsError = missingEndIsError
    }

    internal fun inputStart(text: String) = input(startState, text)

    internal fun inputEnd(text: String) = input(endState, text)

    private fun input(
        end: OrreryDateFieldState,
        text: String,
    ) {
        val before = end.rawDigits
        end.input(text)
        if (end.rawDigits != before) missingEndIsError = false
    }

    internal fun updatePattern(newPattern: DateInputPattern) {
        startState.updatePattern(newPattern)
        endState.updatePattern(newPattern)
    }

    @Suppress("LongParameterList")
    internal fun updateRules(
        minDate: LocalDate?,
        maxDate: LocalDate?,
        disabledDates: DisabledDates,
        disallowDisabledInRange: Boolean,
        minRangeDays: Int,
        maxRangeDays: Int?,
    ) {
        requireValidRangeDays(minRangeDays, maxRangeDays)
        for (end in listOf(startState, endState)) {
            end.minDate = minDate
            end.maxDate = maxDate
            end.disabledDates = disabledDates
        }
        this.disallowDisabledInRange = disallowDisabledInRange
        this.minRangeDays = minRangeDays
        this.maxRangeDays = maxRangeDays
    }

    internal companion object {
        /** Saves the typed text and pending errors; [create] supplies the pattern and rules on restoration. */
        internal fun saver(create: () -> OrreryDateRangeFieldState): Saver<OrreryDateRangeFieldState, Any> =
            Saver(
                save = {
                    listOf(
                        it.startState.rawDigits,
                        it.endState.rawDigits,
                        it.startState.incompleteIsError,
                        it.endState.incompleteIsError,
                        it.missingEndIsError,
                        it.pattern.pattern,
                    )
                },
                // Restored values are untrusted: anything of the wrong type or missing reads as empty.
                restore = { saved ->
                    val values = saved as? List<*> ?: emptyList<Any>()
                    create().apply {
                        restore(
                            startDigits = values.getOrNull(0) as? String ?: "",
                            endDigits = values.getOrNull(1) as? String ?: "",
                            startIncompleteIsError = values.getOrNull(2) == true,
                            endIncompleteIsError = values.getOrNull(3) == true,
                            missingEndIsError = values.getOrNull(4) == true,
                            savedPattern =
                                (values.getOrNull(5) as? String)?.let(DateInputPattern::parseOrNull) ?: pattern,
                        )
                    }
                },
            )
    }
}

@OptIn(ExperimentalOrreryApi::class)
private val OrreryDateFieldState.isEmpty: Boolean
    get() = validation == DateInputValidation.Empty

/**
 * Remembers a saveable [OrreryDateRangeFieldState]. With [pattern] null the field uses the
 * current locale's numeric date format and follows locale changes without transposing digits.
 * Changes to the bounds and range rules apply to the existing state; [initialStartDate] and
 * [initialEndDate] are read only on creation.
 *
 * @param disallowDisabledInRange Whether a disabled date between the ends is an error. A
 *   disabled start or end always is.
 * @param minRangeDays Fewest days in a range, counting both ends (at least 1).
 * @param maxRangeDays Most days in a range, counting both ends (at least [minRangeDays]), or
 *   null for no limit.
 */
@ExperimentalOrreryApi
@Composable
public fun rememberOrreryDateRangeFieldState(
    initialStartDate: LocalDate? = null,
    initialEndDate: LocalDate? = null,
    minDate: LocalDate? = null,
    maxDate: LocalDate? = null,
    disabledDates: DisabledDates = DisabledDates.None,
    disallowDisabledInRange: Boolean = false,
    minRangeDays: Int = 1,
    maxRangeDays: Int? = null,
    pattern: DateInputPattern? = null,
): OrreryDateRangeFieldState {
    requireValidRangeDays(minRangeDays, maxRangeDays)
    val locale = Locale.current
    val resolved = pattern ?: remember(locale) { localeDateInputPattern() }
    val create = {
        OrreryDateRangeFieldState(
            resolved,
            minDate,
            maxDate,
            disabledDates,
            disallowDisabledInRange,
            minRangeDays,
            maxRangeDays,
        )
    }
    val state =
        rememberSaveable(saver = OrreryDateRangeFieldState.saver(create)) {
            create().apply { setRange(initialStartDate, initialEndDate) }
        }
    SideEffect {
        state.updatePattern(resolved)
        state.updateRules(minDate, maxDate, disabledDates, disallowDisabledInRange, minRangeDays, maxRangeDays)
    }
    return state
}
