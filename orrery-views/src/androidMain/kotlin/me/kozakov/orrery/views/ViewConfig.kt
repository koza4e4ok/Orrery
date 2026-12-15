package me.kozakov.orrery.views

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.number
import me.kozakov.orrery.core.SelectionEngine
import me.kozakov.orrery.core.SelectionMode
import java.util.Calendar
import java.util.Locale

/** Every setting of an [OrreryCalendarView]; immutable so one state write recomposes once. */
internal data class ViewConfig(
    val selectionMode: OrrerySelectionMode = OrrerySelectionMode.Single,
    val firstDayOfWeek: OrreryFirstDayOfWeek = OrreryFirstDayOfWeek.Locale,
    val minDate: LocalDate? = null,
    val maxDate: LocalDate? = null,
    val minRangeDays: Int = 1,
    val maxRangeDays: Int? = null,
    val maxSelectedDays: Int? = null,
    val allowClear: Boolean = false,
    val stylePreset: OrreryStylePreset = OrreryStylePreset.MaterialCircle,
    // null keeps the style preset's own density (BorderedCard is Expanded, the others Comfortable).
    val density: OrreryDensity? = null,
    val showHeader: Boolean = true,
    val showTodayButton: Boolean = true,
    val showWeekNumbers: Boolean = false,
    val showOutDates: Boolean = true,
    val scrollEnabled: Boolean = true,
) {
    init {
        require(minRangeDays >= 1) { "minRangeDays must be >= 1, was $minRangeDays" }
        require(maxRangeDays == null || maxRangeDays >= minRangeDays) {
            "maxRangeDays must be null or >= minRangeDays ($minRangeDays), was $maxRangeDays"
        }
        require(maxSelectedDays == null || maxSelectedDays >= 1) {
            "maxSelectedDays must be null or >= 1, was $maxSelectedDays"
        }
        require(minDate == null || maxDate == null || minDate <= maxDate) {
            "minDate ($minDate) must be on or before maxDate ($maxDate)"
        }
    }

    /** Selectable dates, or null when neither end is set (one open end uses a far date). */
    val bounds: ClosedRange<LocalDate>?
        get() =
            if (minDate == null && maxDate == null) {
                null
            } else {
                (minDate ?: FAR_PAST)..(maxDate ?: FAR_FUTURE)
            }

    /**
     * The settings the selection rules (mode, bounds, range and count limits) depend on.
     * Changing any other setting never makes a tap from the previous composition stale.
     */
    val selectionRules: SelectionRules
        get() =
            SelectionRules(
                selectionMode,
                firstDayOfWeek,
                allowClear,
                maxSelectedDays,
                minDate,
                maxDate,
                minRangeDays,
                maxRangeDays,
            )

    val startMonth: YearMonth?
        get() = minDate?.let { YearMonth(it.year, it.month.number) }

    val endMonth: YearMonth?
        get() = maxDate?.let { YearMonth(it.year, it.month.number) }

    fun resolvedFirstDayOfWeek(locale: Locale = Locale.getDefault()): DayOfWeek =
        when (firstDayOfWeek) {
            OrreryFirstDayOfWeek.Locale -> {
                // java.util.Calendar: SUNDAY = 1 .. SATURDAY = 7; ISO: MONDAY = 1 .. SUNDAY = 7.
                val first = Calendar.getInstance(locale).firstDayOfWeek
                DayOfWeek(if (first == Calendar.SUNDAY) 7 else first - 1)
            }

            OrreryFirstDayOfWeek.Monday -> DayOfWeek.MONDAY

            OrreryFirstDayOfWeek.Tuesday -> DayOfWeek.TUESDAY

            OrreryFirstDayOfWeek.Wednesday -> DayOfWeek.WEDNESDAY

            OrreryFirstDayOfWeek.Thursday -> DayOfWeek.THURSDAY

            OrreryFirstDayOfWeek.Friday -> DayOfWeek.FRIDAY

            OrreryFirstDayOfWeek.Saturday -> DayOfWeek.SATURDAY

            OrreryFirstDayOfWeek.Sunday -> DayOfWeek.SUNDAY
        }

    fun resolvedMode(): SelectionMode {
        val weekStart = resolvedFirstDayOfWeek()
        return when (selectionMode) {
            OrrerySelectionMode.None -> SelectionMode.None
            OrrerySelectionMode.Single -> SelectionMode.Single(allowClear = allowClear)
            OrrerySelectionMode.Range -> SelectionMode.Range()
            OrrerySelectionMode.Multi -> SelectionMode.Multi(maxCount = maxSelectedDays)
            OrrerySelectionMode.Week -> SelectionMode.Week(firstDayOfWeek = weekStart, allowClear = allowClear)
            OrrerySelectionMode.Month -> SelectionMode.Month(allowClear = allowClear)
        }
    }

    fun engine(): SelectionEngine =
        SelectionEngine(
            mode = resolvedMode(),
            bounds = bounds,
            minRangeDays = minRangeDays,
            maxRangeDays = maxRangeDays,
        )

    /** Clamps [month] into the month range given by [minDate] and [maxDate]. */
    fun clampMonth(month: YearMonth): YearMonth {
        val start = startMonth
        val end = endMonth
        return when {
            start != null && month < start -> start
            end != null && month > end -> end
            else -> month
        }
    }

    /** See [selectionRules]; compared by value only. */
    data class SelectionRules(
        val selectionMode: OrrerySelectionMode,
        val firstDayOfWeek: OrreryFirstDayOfWeek,
        val allowClear: Boolean,
        val maxSelectedDays: Int?,
        val minDate: LocalDate?,
        val maxDate: LocalDate?,
        val minRangeDays: Int,
        val maxRangeDays: Int?,
    )

    private companion object {
        val FAR_PAST = LocalDate(1, 1, 1)
        val FAR_FUTURE = LocalDate(9999, 12, 31)
    }
}
