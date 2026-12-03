package me.kozakov.orrery.views

import android.content.Context
import android.os.Bundle
import android.os.Parcelable
import android.util.AttributeSet
import android.util.Log
import android.view.View
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import me.kozakov.orrery.compose.CalendarDefaults
import me.kozakov.orrery.compose.CalendarDensity
import me.kozakov.orrery.compose.CalendarNavHeader
import me.kozakov.orrery.compose.CalendarStyle
import me.kozakov.orrery.compose.DayDecorators
import me.kozakov.orrery.compose.DefaultDay
import me.kozakov.orrery.compose.HorizontalCalendar
import me.kozakov.orrery.compose.currentYearMonth
import me.kozakov.orrery.compose.rememberCalendarSelectionState
import me.kozakov.orrery.compose.rememberCalendarState
import me.kozakov.orrery.compose.selectionChanges
import me.kozakov.orrery.compose.visibleMonthChanges
import me.kozakov.orrery.core.DayInfo
import me.kozakov.orrery.core.Selection
import me.kozakov.orrery.core.SelectionEvent
import java.util.Collections
import java.util.Objects

/**
 * A month calendar for View-based (XML) layouts: the Orrery Compose calendar
 * (`HorizontalCalendar` with `DefaultDay` cells) wrapped in an [AbstractComposeView],
 * so it needs no Compose code in the host app.
 *
 * Configure it with the `orrery*` XML attributes (see [selectionMode] and the other
 * properties for each one) or from code. Dates in XML are strict ISO `yyyy-MM-dd`; a
 * malformed value fails inflation with an [IllegalArgumentException] naming the attribute.
 *
 * The view owns its [selection]: read it at any time, set it programmatically (validated
 * like a tap) and observe it with [onSelectionChangedListener]. Taps that the selection
 * rules reject are reported to [onSelectionRejectedListener]. Give the view an `android:id`
 * to keep the selection and visible month across configuration changes.
 *
 * A setter that changes the selection rules ([selectionMode], [minDate], [maxDate],
 * [minRangeDays], [maxRangeDays], [maxSelectedDays], [allowClear], [firstDayOfWeek]) takes
 * effect for taps from the next frame on: a tap delivered in between still hits the old
 * rules, so it is dropped rather than applied under the new ones.
 *
 * Dates are kotlinx-datetime [LocalDate]s; every date setter also has a `(year, month,
 * dayOfMonth)` overload with a 1-based month for Java callers. On API 24 and 25 the app
 * needs core library desugaring, as for any kotlinx-datetime user.
 *
 * Colors follow the context's theme: each Material Components color attribute the theme sets
 * (`colorPrimary`, `colorOnSurface`, `colorSurfaceContainer` and the other Material 3 roles,
 * including those of a `ThemeOverlay` applied to the view) replaces the same role of the Material
 * 3 baseline scheme, which is dark when the theme is not a light theme. The app needs no
 * Material Components dependency for this; without it the baseline scheme is used. A Material
 * Components 2 or AppCompat theme defines only some of these roles (e.g. `colorPrimary`,
 * `colorSecondary`, `colorSurface`): those change, the rest keep the baseline's values. The
 * theme is read when the view is first shown and again only on a configuration change, so
 * changing the context's theme at run time has no effect until then.
 *
 * Mark dates with dots and short labels through [marks].
 *
 * Keyboard and D-pad: arrows move between days; Up on the first week row and Down on the last
 * move focus to the neighbouring control (the header buttons, or the view above or below)
 * instead of paging. When there is nothing focusable in that direction, the arrow pages to the
 * previous or next month as in `HorizontalCalendar`. Left and Right page at the ends of a row,
 * PageUp/PageDown page by month and Shift+arrows extend a range in range mode.
 *
 * All members must be called on the main thread.
 */
@Suppress("TooManyFunctions")
public class OrreryCalendarView
    @JvmOverloads
    constructor(
        context: Context,
        attrs: AttributeSet? = null,
        defStyleAttr: Int = 0,
    ) : AbstractComposeView(context, attrs, defStyleAttr) {
        /** Receives every change of [selection]: taps, programmatic sets and clears. */
        public fun interface OnSelectionChangedListener {
            /** Called on the main thread after [view]'s selection became [selection]. */
            public fun onSelectionChanged(
                view: OrreryCalendarView,
                selection: Selection,
            )
        }

        /** Receives taps and programmatic sets that the selection rules rejected. */
        public fun interface OnSelectionRejectedListener {
            /**
             * Called on the main thread with the reason, e.g. [SelectionEvent.OutOfRange] or
             * [SelectionEvent.RangeTooLong]; the selection is unchanged. New event types may be
             * added in a minor release: do not rely on an exhaustive `when`.
             */
            public fun onSelectionRejected(
                view: OrreryCalendarView,
                event: SelectionEvent,
            )
        }

        /** Receives changes of the month shown by the calendar. */
        public fun interface OnMonthChangedListener {
            /** Called on the main thread when [view] shows [year]-[month] (month 1..12). */
            public fun onMonthChanged(
                view: OrreryCalendarView,
                year: Int,
                month: Int,
            )
        }

        private class ScrollRequest(
            val month: YearMonth,
            val animate: Boolean,
        )

        private var config: ViewConfig by mutableStateOf(readViewConfig(context, attrs, defStyleAttr))
        private var selectionValue: Selection by mutableStateOf(Selection.Empty)
        private var visibleMonthValue: YearMonth by mutableStateOf(config.clampMonth(currentYearMonth()))
        private var scrollRequest: ScrollRequest? by mutableStateOf(null)
        private var marksValue: List<DayMark> by mutableStateOf(emptyList())
        private var warnedMissingId = false

        /** Notified of every selection change; null (the default) for none. */
        public var onSelectionChangedListener: OnSelectionChangedListener? = null

        /** Notified of rejected taps and sets; null (the default) for none. */
        public var onSelectionRejectedListener: OnSelectionRejectedListener? = null

        /** Notified when the visible month changes; null (the default) for none. */
        public var onMonthChangedListener: OnMonthChangedListener? = null

        /**
         * How taps select dates; XML `orrerySelectionMode`, default [OrrerySelectionMode.Single].
         * Changing the mode clears the selection.
         */
        public var selectionMode: OrrerySelectionMode
            get() = config.selectionMode
            set(value) = updateConfig(config.copy(selectionMode = value))

        /** First column of each week row; XML `orreryFirstDayOfWeek`, default [OrreryFirstDayOfWeek.Locale]. */
        public var firstDayOfWeek: OrreryFirstDayOfWeek
            get() = config.firstDayOfWeek
            set(value) = updateConfig(config.copy(firstDayOfWeek = value))

        /**
         * Earliest selectable and shown date, or null for no limit; XML `orreryMinDate`.
         * A selected date before it is dropped.
         *
         * @throws IllegalArgumentException if it is after [maxDate]; use [setDateRange] to move both.
         */
        public var minDate: LocalDate?
            get() = config.minDate
            set(value) = updateConfig(config.copy(minDate = value))

        /**
         * Latest selectable and shown date, or null for no limit; XML `orreryMaxDate`.
         * A selected date after it is dropped.
         *
         * @throws IllegalArgumentException if it is before [minDate]; use [setDateRange] to move both.
         */
        public var maxDate: LocalDate?
            get() = config.maxDate
            set(value) = updateConfig(config.copy(maxDate = value))

        /**
         * Shortest range in days, counting both ends, in [OrrerySelectionMode.Range];
         * XML `orreryMinRangeDays`, default 1.
         *
         * @throws IllegalArgumentException if below 1 or above [maxRangeDays].
         */
        public var minRangeDays: Int
            get() = config.minRangeDays
            set(value) = updateConfig(config.copy(minRangeDays = value))

        /**
         * Longest range in days, counting both ends, in [OrrerySelectionMode.Range], or null
         * (the default) for no limit; XML `orreryMaxRangeDays`.
         *
         * @throws IllegalArgumentException if below [minRangeDays].
         */
        public var maxRangeDays: Int?
            get() = config.maxRangeDays
            set(value) = updateConfig(config.copy(maxRangeDays = value))

        /**
         * Most dates selectable at once in [OrrerySelectionMode.Multi], or null (the default)
         * for no limit; XML `orreryMaxSelectedDays`.
         *
         * @throws IllegalArgumentException if below 1.
         */
        public var maxSelectedDays: Int?
            get() = config.maxSelectedDays
            set(value) = updateConfig(config.copy(maxSelectedDays = value))

        /**
         * Whether tapping the selected day, week or month again clears it (single, week and
         * month modes); XML `orreryAllowClear`, default false.
         */
        public var allowClear: Boolean
            get() = config.allowClear
            set(value) = updateConfig(config.copy(allowClear = value))

        /** Built-in day cell look; XML `orreryStylePreset`, default [OrreryStylePreset.MaterialCircle]. */
        public var stylePreset: OrreryStylePreset
            get() = config.stylePreset
            set(value) = updateConfig(config.copy(stylePreset = value))

        /**
         * Day cell height, or null (the default) for the [stylePreset]'s own density
         * ([OrreryDensity.Expanded] for [OrreryStylePreset.BorderedCard], otherwise
         * [OrreryDensity.Comfortable]); XML `orreryDensity`.
         */
        public var density: OrreryDensity?
            get() = config.density
            set(value) = updateConfig(config.copy(density = value))

        /** Whether the month title with previous and next buttons is shown; XML `orreryShowHeader`, default true. */
        public var showHeader: Boolean
            get() = config.showHeader
            set(value) = updateConfig(config.copy(showHeader = value))

        /**
         * Whether the header shows a Today button that scrolls back to the current month; XML
         * `orreryShowTodayButton`, default true. It appears only while another month is visible
         * and today lies within [minDate]..[maxDate], and never when [showHeader] is false.
         */
        public var showTodayButton: Boolean
            get() = config.showTodayButton
            set(value) = updateConfig(config.copy(showTodayButton = value))

        /** Whether a week number column is shown; XML `orreryShowWeekNumbers`, default false. */
        public var showWeekNumbers: Boolean
            get() = config.showWeekNumbers
            set(value) = updateConfig(config.copy(showWeekNumbers = value))

        /** Whether days of neighbouring months fill partial week rows; XML `orreryShowOutDates`, default true. */
        public var showOutDates: Boolean
            get() = config.showOutDates
            set(value) = updateConfig(config.copy(showOutDates = value))

        /** Whether the user can swipe between months; XML `orreryScrollEnabled`, default true. */
        public var scrollEnabled: Boolean
            get() = config.scrollEnabled
            set(value) = updateConfig(config.copy(scrollEnabled = value))

        /**
         * The current selection; [Selection.Empty] when nothing is selected.
         *
         * Setting it validates the value like a tap (mode, bounds, range and count limits); a
         * rejected value leaves the selection unchanged and is reported to
         * [onSelectionRejectedListener]. In week and month modes the value snaps to the whole
         * period containing its range start.
         *
         * @throws IllegalArgumentException if the value's shape does not fit [selectionMode],
         *   e.g. a range in single mode.
         */
        public var selection: Selection
            get() = selectionValue
            set(value) {
                val result = config.engine().replace(selectionValue, value)
                applyResult(result.selection, result.events)
            }

        /**
         * The marked dates, empty (the default) for none; the counterpart of CalendarView's scheme
         * dates. Each [DayMark] draws a dot in its colour below the day number, up to three dots a
         * day, and the first mark of a day with a label shows that label in its colour. Marks
         * outside [minDate]..[maxDate] are kept but not shown.
         *
         * TalkBack announces the number of marks of a day as events, followed by the label shown,
         * so give marks that carry meaning a [DayMark.label]: colour alone is only announced as
         * "N events". Mark colours are drawn as given (except on a selected day's filled circle,
         * which uses the selection's content colour); their contrast is up to the app.
         * Marks are app data, so they are not part of the saved state: set them again after a
         * configuration change, e.g. in `Activity.onCreate`.
         *
         * The setter copies the list, so later changes to it have no effect; the getter returns
         * an unmodifiable list.
         *
         * @throws IllegalArgumentException if the list contains null (possible from Java).
         */
        public var marks: List<DayMark>
            get() = marksValue
            set(value) {
                val copy = value.toList()
                val nullAt = copy.indexOfFirst(Objects::isNull)
                require(nullAt < 0) { "marks[$nullAt] is null: every element must be a DayMark" }
                marksValue = Collections.unmodifiableList(copy)
            }

        /** Removes all [marks]. */
        public fun clearMarks() {
            marksValue = emptyList()
        }

        /** The year of the month currently shown. */
        public val visibleYear: Int
            get() = visibleMonthValue.year

        /** The month (1..12) currently shown. */
        public val visibleMonth: Int
            get() = visibleMonthValue.month.number

        /**
         * Sets [minDate] and [maxDate] together (either may be null for no limit).
         *
         * @throws IllegalArgumentException if [min] is after [max].
         */
        public fun setDateRange(
            min: LocalDate?,
            max: LocalDate?,
        ) {
            updateConfig(config.copy(minDate = min, maxDate = max))
        }

        /** Sets [minDate] to [year]-[month]-[dayOfMonth] (month 1..12). */
        public fun setMinDate(
            year: Int,
            month: Int,
            dayOfMonth: Int,
        ) {
            minDate = LocalDate(year, month, dayOfMonth)
        }

        /** Sets [maxDate] to [year]-[month]-[dayOfMonth] (month 1..12). */
        public fun setMaxDate(
            year: Int,
            month: Int,
            dayOfMonth: Int,
        ) {
            maxDate = LocalDate(year, month, dayOfMonth)
        }

        /**
         * Applies a tap on [date], exactly as if the user tapped it: in single mode it selects
         * the day, in range mode it starts or ends the range, and so on. Rejections go to
         * [onSelectionRejectedListener].
         */
        public fun selectDate(date: LocalDate) {
            val result = config.engine().click(selectionValue, date)
            applyResult(result.selection, result.events)
        }

        /** Applies a tap on [year]-[month]-[dayOfMonth] (month 1..12); see [selectDate]. */
        public fun selectDate(
            year: Int,
            month: Int,
            dayOfMonth: Int,
        ) {
            selectDate(LocalDate(year, month, dayOfMonth))
        }

        /** Clears the selection to [Selection.Empty]. */
        public fun clearSelection() {
            applyResult(Selection.Empty, emptyList())
        }

        /**
         * Shows [year]-[month] (month 1..12), clamped to [minDate] and [maxDate]; with [animate]
         * the calendar pages there smoothly. [visibleYear] and [visibleMonth] update once the
         * calendar has moved, which needs the view to be attached.
         */
        @JvmOverloads
        public fun scrollToMonth(
            year: Int,
            month: Int,
            animate: Boolean = false,
        ) {
            scrollRequest = ScrollRequest(config.clampMonth(YearMonth(year, month)), animate)
        }

        /** Renders the calendar; called by [AbstractComposeView], not by apps. */
        @Composable
        override fun Content() {
            val configuration = LocalConfiguration.current
            val colorScheme = remember(configuration) { themeColorScheme(context) }
            // The view is the only store of saved state (onSaveInstanceState). This registry is never
            // performSave()d and starts empty, so rememberSaveable inside the calendar neither saves nor
            // restores a second copy. canBeSaved must accept: rememberSaveable throws on a value it rejects.
            val noSaving = remember { SaveableStateRegistry(restoredValues = null) { true } }
            CompositionLocalProvider(LocalSaveableStateRegistry provides noSaving) {
                MaterialTheme(colorScheme = colorScheme) {
                    // What a Surface would provide, without its background: the view stays transparent.
                    CompositionLocalProvider(LocalContentColor provides colorScheme.onSurface) {
                        CalendarContent(config)
                    }
                }
            }
        }

        /** Warns once per view when it has no id, because its state would not be saved. */
        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (id == NO_ID && isSaveEnabled && !warnedMissingId) {
                warnedMissingId = true
                Log.w(LOG_TAG, "OrreryCalendarView has no android:id: its selection is lost on rotation")
            }
        }

        /** Saves the selection and visible month; needs an `android:id` like any View state. */
        override fun onSaveInstanceState(): Parcelable =
            Bundle().also {
                SavedViewState.write(it, super.onSaveInstanceState(), selectionValue, visibleMonthValue)
            }

        /**
         * Restores what [onSaveInstanceState] saved. The saved selection is re-validated
         * against the settings in effect at restore time (anything invalid or malformed is
         * dropped without notifying) and does not notify [onSelectionChangedListener]. The
         * restored visible month does not notify [onMonthChangedListener] either.
         *
         * Apply settings from code before the state is restored, e.g. in `Activity.onCreate`:
         * a later change of the mode or bounds re-validates the restored selection like any
         * setter and drops it if it no longer fits. A multi selection of more than 10,000
         * days is treated as corrupt and not restored.
         */
        override fun onRestoreInstanceState(state: Parcelable?) {
            if (state !is Bundle) {
                super.onRestoreInstanceState(state)
                return
            }
            super.onRestoreInstanceState(SavedViewState.superState(state))
            SavedViewState.readSelection(state)?.let { selectionValue = revalidate(it, config) }
            SavedViewState.readVisibleMonth(state)?.let {
                val month = config.clampMonth(it)
                visibleMonthValue = month
                scrollRequest = ScrollRequest(month, animate = false)
            }
        }

        @Composable
        private fun CalendarContent(cfg: ViewConfig) {
            val weekStart = cfg.resolvedFirstDayOfWeek()
            val initialMonth = remember { cfg.clampMonth(visibleMonthValue) }
            val calendarState =
                rememberCalendarState(
                    startMonth = cfg.startMonth,
                    endMonth = cfg.endMonth,
                    firstVisibleMonth = initialMonth,
                    firstDayOfWeek = weekStart,
                )
            SideEffect {
                if (calendarState.firstDayOfWeek != weekStart) calendarState.firstDayOfWeek = weekStart
                if (calendarState.startMonth != cfg.startMonth || calendarState.endMonth != cfg.endMonth) {
                    calendarState.updateRange(cfg.startMonth, cfg.endMonth)
                }
            }
            LaunchedEffect(calendarState) {
                calendarState.visibleMonthChanges().collect { onVisibleMonth(it.month) }
            }
            LaunchedEffect(calendarState) {
                snapshotFlow { scrollRequest }.filterNotNull().collect { request ->
                    scrollRequest = null
                    if (request.animate) {
                        calendarState.animateScrollToMonth(request.month)
                    } else {
                        calendarState.scrollToMonth(request.month)
                    }
                }
            }

            val mode = remember(cfg) { cfg.resolvedMode() }
            val selectionState =
                rememberCalendarSelectionState(
                    mode = mode,
                    initialSelection = Snapshot.withoutReadObservation { selectionValue },
                    bounds = cfg.bounds,
                    onEvent = ::dispatchRejected,
                    minRangeDays = cfg.minRangeDays,
                    maxRangeDays = cfg.maxRangeDays,
                )
            val composedRules by rememberUpdatedState(cfg.selectionRules)
            LaunchedEffect(selectionState) {
                // A tap can be delivered after a setter changed the selection rules but before this
                // composition caught up: such a stale value from the old state is ignored.
                selectionState.selectionChanges().collect {
                    if (config.selectionRules == composedRules) applyResult(it, emptyList())
                }
            }
            LaunchedEffect(selectionState) {
                // Push view-side changes (setters, restore) into the Compose state, but only once
                // this composition uses the current rules: an older state could reject them.
                snapshotFlow { if (config.selectionRules == composedRules) selectionValue else null }
                    .filterNotNull()
                    .collect { if (selectionState.selection != it) selectionState.set(it) }
            }

            val style = cfg.calendarStyle()
            val marksByDate = remember(marksValue) { marksValue.groupBy { it.date } }
            val markDots =
                remember(marksByDate) {
                    listOf(DayDecorators.eventDots { date -> marksByDate[date].orEmpty().map { Color(it.colorArgb) } })
                }
            var focusedDate: LocalDate? by remember { mutableStateOf(null) }
            val focusManager = LocalFocusManager.current
            val leaveGrid =
                Modifier.onPreviewKeyEvent { event ->
                    val date = focusedDate
                    val direction =
                        if (event.type == KeyEventType.KeyDown && date != null && !event.hasModifiers) {
                            verticalExit(event.key, date, calendarState.visibleDateRange)
                        } else {
                            null
                        }
                    direction != null && (focusManager.moveFocus(direction) || exitFocus(direction))
                }
            Column(Modifier.fillMaxWidth().then(leaveGrid)) {
                if (cfg.showHeader) {
                    CalendarNavHeader(state = calendarState, showTodayButton = cfg.showTodayButton)
                }
                HorizontalCalendar(
                    state = calendarState,
                    userScrollEnabled = cfg.scrollEnabled,
                    showWeekNumbers = cfg.showWeekNumbers,
                    dragSelection = selectionState.takeIf { cfg.selectionMode == OrrerySelectionMode.Range },
                    dayContent = { day ->
                        DefaultDay(
                            day = day,
                            style = style,
                            modifier =
                                Modifier.testTag(DAY_TAG_PREFIX + day.date).onFocusChanged {
                                    if (it.hasFocus) {
                                        focusedDate = day.date
                                    } else if (focusedDate == day.date) {
                                        focusedDate = null
                                    }
                                },
                            selectionState = selectionState,
                            showOutDates = cfg.showOutDates,
                            info = marksByDate[day.date]?.dayInfo(),
                            decorators = markDots,
                        )
                    },
                )
            }
        }

        /** Moves focus to the next view in [direction] outside this one; false when there is none. */
        private fun exitFocus(direction: FocusDirection): Boolean {
            val viewDirection = if (direction == FocusDirection.Up) View.FOCUS_UP else View.FOCUS_DOWN
            return focusSearch(viewDirection)?.requestFocus(viewDirection) == true
        }

        private fun updateConfig(next: ViewConfig) {
            if (next == config) return
            config = next
            applyResult(revalidate(selectionValue, next), emptyList())
            scrollRequest?.let { scrollRequest = ScrollRequest(next.clampMonth(it.month), it.animate) }
        }

        private fun applyResult(
            next: Selection,
            events: List<SelectionEvent>,
        ) {
            if (next != selectionValue) {
                selectionValue = next
                onSelectionChangedListener?.onSelectionChanged(this, next)
            }
            events.forEach(::dispatchRejected)
        }

        private fun dispatchRejected(event: SelectionEvent) {
            onSelectionRejectedListener?.onSelectionRejected(this, event)
        }

        private fun onVisibleMonth(month: YearMonth) {
            if (month == visibleMonthValue) return
            visibleMonthValue = month
            onMonthChangedListener?.onMonthChanged(this, month.year, month.month.number)
        }

        internal companion object {
            /** Test tag of each day cell, followed by its ISO date. */
            const val DAY_TAG_PREFIX: String = "orrery-day-"

            private const val LOG_TAG = "OrreryCalendarView"
        }
    }

/** Keeps [selection] if it is still valid under [config], otherwise [Selection.Empty]. */
internal fun revalidate(
    selection: Selection,
    config: ViewConfig,
): Selection {
    if (selection == Selection.Empty) return selection
    // A shape that no longer fits the mode, e.g. a range after switching to single mode, is
    // dropped here: SelectionEngine.replace would throw for it.
    if (!selection.fitsShapeOf(config.selectionMode)) return Selection.Empty
    val result = config.engine().replace(Selection.Empty, selection)
    return if (result.events.isEmpty()) result.selection else Selection.Empty
}

/**
 * Up or Down when an arrow key on [date] would leave the [visible] grid, null otherwise. The
 * calendar pages to the next month there, which would keep D-pad focus inside the view for
 * ever; the view moves focus out of the grid instead and leaves paging to PageUp/PageDown.
 * With nothing focusable in that direction the key stays with the calendar, which pages.
 */
private fun verticalExit(
    key: Key,
    date: LocalDate,
    visible: ClosedRange<LocalDate>,
): FocusDirection? =
    when (key) {
        Key.DirectionUp -> FocusDirection.Up.takeIf { date.minus(1, DateTimeUnit.WEEK) < visible.start }
        Key.DirectionDown -> FocusDirection.Down.takeIf { date.plus(1, DateTimeUnit.WEEK) > visible.endInclusive }
        else -> null
    }

private val KeyEvent.hasModifiers: Boolean
    get() = isShiftPressed || isCtrlPressed || isAltPressed || isMetaPressed

/** The label and its colour of a day with these marks; null when none has a label. */
private fun List<DayMark>.dayInfo(): DayInfo? =
    firstOrNull { it.label != null }?.let {
        DayInfo(label = it.label, colorArgb = it.colorArgb.toLong() and 0xFFFFFFFFL)
    }

/** Whether this non-empty selection has the shape [mode] produces (mirrors SelectionEngine). */
private fun Selection.fitsShapeOf(mode: OrrerySelectionMode): Boolean =
    when (mode) {
        OrrerySelectionMode.None -> {
            false
        }

        OrrerySelectionMode.Single -> {
            single != null && rangeStart == null && multi.isEmpty()
        }

        OrrerySelectionMode.Range, OrrerySelectionMode.Week, OrrerySelectionMode.Month -> {
            single == null && rangeStart != null && multi.isEmpty()
        }

        OrrerySelectionMode.Multi -> {
            single == null && rangeStart == null && multi.isNotEmpty()
        }
    }

@Composable
private fun ViewConfig.calendarStyle(): CalendarStyle {
    val cells =
        when (density) {
            OrreryDensity.Compact -> CalendarDensity.Compact
            OrreryDensity.Comfortable -> CalendarDensity.Comfortable
            OrreryDensity.Expanded -> CalendarDensity.Expanded
            null -> null
        }
    val regular = cells ?: CalendarDensity.Comfortable
    val card = cells ?: CalendarDensity.Expanded
    return when (stylePreset) {
        OrreryStylePreset.MaterialCircle -> CalendarDefaults.style(density = regular)
        OrreryStylePreset.RoundedSquare -> CalendarDefaults.roundedSquareStyle(density = regular)
        OrreryStylePreset.SegmentedRange -> CalendarDefaults.segmentedRangeStyle(density = regular)
        OrreryStylePreset.BorderedCard -> CalendarDefaults.borderedCardStyle(density = card)
    }
}
