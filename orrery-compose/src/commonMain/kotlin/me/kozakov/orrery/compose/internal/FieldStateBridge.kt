@file:OptIn(ExperimentalOrreryApi::class)

package me.kozakov.orrery.compose.internal

import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.InternalOrreryApi
import me.kozakov.orrery.compose.OrreryDateFieldState
import me.kozakov.orrery.compose.OrreryDateRangeFieldState
import me.kozakov.orrery.compose.OrreryMonthFieldState
import me.kozakov.orrery.compose.localeDateInputPattern
import me.kozakov.orrery.compose.localeMonthInputPattern
import me.kozakov.orrery.core.DateInputPattern
import me.kozakov.orrery.core.DisabledDates
import me.kozakov.orrery.core.MonthInputPattern

/*
 * Lets orrery-views own an input field state outside composition: the views create it in their
 * constructor, so properties, validate() and state restoration work before the view is attached.
 */

/** A new empty date field state; [pattern] null uses the default locale's numeric date format. */
@InternalOrreryApi
public fun newOrreryDateFieldState(pattern: DateInputPattern?): OrreryDateFieldState =
    OrreryDateFieldState("", pattern ?: localeDateInputPattern(), null, null, DisabledDates.None)

/** Applies the bounds and disabled dates of a view to [state]. */
@InternalOrreryApi
public fun updateOrreryDateFieldBounds(
    state: OrreryDateFieldState,
    minDate: LocalDate?,
    maxDate: LocalDate?,
    disabledDates: DisabledDates,
) {
    state.minDate = minDate
    state.maxDate = maxDate
    state.disabledDates = disabledDates
}

/**
 * Switches [state] to [pattern], or to the default locale's format when null, keeping a
 * complete date and never reinterpreting digits (as on a locale change in Compose).
 */
@InternalOrreryApi
public fun updateOrreryDateFieldPattern(
    state: OrreryDateFieldState,
    pattern: DateInputPattern?,
) {
    state.updatePattern(pattern ?: localeDateInputPattern())
}

/** A new empty date range field state; [pattern] null uses the default locale's numeric date format. */
@InternalOrreryApi
public fun newOrreryDateRangeFieldState(pattern: DateInputPattern?): OrreryDateRangeFieldState =
    OrreryDateRangeFieldState(pattern ?: localeDateInputPattern())

/** Applies the bounds, disabled dates and range rules of a view to [state]. */
@Suppress("LongParameterList")
@InternalOrreryApi
public fun updateOrreryDateRangeFieldRules(
    state: OrreryDateRangeFieldState,
    minDate: LocalDate?,
    maxDate: LocalDate?,
    disabledDates: DisabledDates,
    disallowDisabledInRange: Boolean,
    minRangeDays: Int,
    maxRangeDays: Int?,
) {
    state.updateRules(minDate, maxDate, disabledDates, disallowDisabledInRange, minRangeDays, maxRangeDays)
}

/** Like [updateOrreryDateFieldPattern] for both ends of a range. */
@InternalOrreryApi
public fun updateOrreryDateRangeFieldPattern(
    state: OrreryDateRangeFieldState,
    pattern: DateInputPattern?,
) {
    state.updatePattern(pattern ?: localeDateInputPattern())
}

/** A new empty month field state; [pattern] null uses the default locale's numeric month format. */
@InternalOrreryApi
public fun newOrreryMonthFieldState(pattern: MonthInputPattern?): OrreryMonthFieldState =
    OrreryMonthFieldState("", pattern ?: localeMonthInputPattern(), null, null)

/** Applies the bounds of a view to [state]. */
@InternalOrreryApi
public fun updateOrreryMonthFieldBounds(
    state: OrreryMonthFieldState,
    minMonth: YearMonth?,
    maxMonth: YearMonth?,
) {
    state.minMonth = minMonth
    state.maxMonth = maxMonth
}

/** Like [updateOrreryDateFieldPattern] for months. */
@InternalOrreryApi
public fun updateOrreryMonthFieldPattern(
    state: OrreryMonthFieldState,
    pattern: MonthInputPattern?,
) {
    state.updatePattern(pattern ?: localeMonthInputPattern())
}
