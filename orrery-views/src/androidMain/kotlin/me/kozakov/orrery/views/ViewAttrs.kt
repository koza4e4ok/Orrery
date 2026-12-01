package me.kozakov.orrery.views

import android.content.Context
import android.content.res.TypedArray
import android.util.AttributeSet
import kotlinx.datetime.LocalDate

/** Reads the `OrreryCalendarView` styleable into a [ViewConfig]; errors name the attribute. */
internal fun readViewConfig(
    context: Context,
    attrs: AttributeSet?,
    defStyleAttr: Int,
): ViewConfig {
    if (attrs == null && defStyleAttr == 0) return ViewConfig()
    val a = context.obtainStyledAttributes(attrs, R.styleable.OrreryCalendarView, defStyleAttr, 0)
    try {
        val defaults = ViewConfig()
        val config =
            defaults.copy(
                selectionMode =
                    a.enumAttr<OrrerySelectionMode>(
                        R.styleable.OrreryCalendarView_orrerySelectionMode,
                        "orrerySelectionMode",
                    ) ?: defaults.selectionMode,
                firstDayOfWeek =
                    a.enumAttr<OrreryFirstDayOfWeek>(
                        R.styleable.OrreryCalendarView_orreryFirstDayOfWeek,
                        "orreryFirstDayOfWeek",
                    ) ?: defaults.firstDayOfWeek,
                minDate = a.dateAttr(R.styleable.OrreryCalendarView_orreryMinDate, "orreryMinDate"),
                maxDate = a.dateAttr(R.styleable.OrreryCalendarView_orreryMaxDate, "orreryMaxDate"),
                minRangeDays = a.intAttr(R.styleable.OrreryCalendarView_orreryMinRangeDays) ?: 1,
                maxRangeDays = a.intAttr(R.styleable.OrreryCalendarView_orreryMaxRangeDays),
                maxSelectedDays = a.intAttr(R.styleable.OrreryCalendarView_orreryMaxSelectedDays),
                allowClear = a.getBoolean(R.styleable.OrreryCalendarView_orreryAllowClear, defaults.allowClear),
                stylePreset =
                    a.enumAttr<OrreryStylePreset>(R.styleable.OrreryCalendarView_orreryStylePreset, "orreryStylePreset")
                        ?: defaults.stylePreset,
                density = a.enumAttr<OrreryDensity>(R.styleable.OrreryCalendarView_orreryDensity, "orreryDensity"),
                showHeader = a.getBoolean(R.styleable.OrreryCalendarView_orreryShowHeader, defaults.showHeader),
                showTodayButton =
                    a.getBoolean(R.styleable.OrreryCalendarView_orreryShowTodayButton, defaults.showTodayButton),
                showWeekNumbers =
                    a.getBoolean(R.styleable.OrreryCalendarView_orreryShowWeekNumbers, defaults.showWeekNumbers),
                showOutDates =
                    a.getBoolean(R.styleable.OrreryCalendarView_orreryShowOutDates, defaults.showOutDates),
                scrollEnabled =
                    a.getBoolean(R.styleable.OrreryCalendarView_orreryScrollEnabled, defaults.scrollEnabled),
            )
        return config
    } catch (e: IllegalArgumentException) {
        // ViewConfig's own checks (min/max order, range day counts) name Kotlin properties.
        throw IllegalArgumentException("OrreryCalendarView XML attributes: ${e.message}", e)
    } finally {
        a.recycle()
    }
}

/** Strict ISO `yyyy-MM-dd`, e.g. `2026-07-08`; anything else fails with the attribute name. */
internal fun parseIsoDate(
    value: String,
    attribute: String,
): LocalDate =
    try {
        LocalDate.parse(value)
    } catch (e: IllegalArgumentException) {
        throw IllegalArgumentException("$attribute: expected an ISO date yyyy-MM-dd, got \"$value\"", e)
    }

private fun TypedArray.dateAttr(
    index: Int,
    attribute: String,
): LocalDate? = getString(index)?.let { parseIsoDate(it, attribute) }

private fun TypedArray.intAttr(index: Int): Int? = if (hasValue(index)) getInt(index, 0) else null

private inline fun <reified E : Enum<E>> TypedArray.enumAttr(
    index: Int,
    attribute: String,
): E? {
    if (!hasValue(index)) return null
    val ordinal = getInt(index, 0)
    val values = enumValues<E>()
    require(ordinal in values.indices) { "$attribute: unknown value $ordinal" }
    return values[ordinal]
}
