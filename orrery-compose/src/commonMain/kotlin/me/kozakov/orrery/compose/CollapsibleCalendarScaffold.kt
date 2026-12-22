package me.kozakov.orrery.compose

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.MutatorMutex
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.core.CalendarDay
import me.kozakov.orrery.core.CalendarWeek
import me.kozakov.orrery.core.DayPosition
import me.kozakov.orrery.core.daysOfWeek
import me.kozakov.orrery.core.monthGrid
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Snap stops of [CollapsibleCalendarScaffold]. [TwoWeeks] is only a snap
 * target when [CollapsibleCalendarState.enableTwoWeekStop] is on; at its
 * fraction the scaffold shows exactly two week rows.
 *
 * New entries/subtypes may be added in a minor release: do not rely on an exhaustive
 * `when` over this type across versions; add an `else` branch.
 *
 * @property expandFraction The [CollapsibleCalendarState.expandFraction] of this stop.
 */
public enum class CollapsibleCalendarAnchor(
    public val expandFraction: Float,
) {
    /** Collapsed to a single week row (the week of the scaffold's `weekState`). */
    Week(0f),

    /** Two week rows. */
    TwoWeeks(0.35f),

    /** Fully expanded to the whole month. */
    Month(1f),
}

/**
 * Expand/collapse state for [CollapsibleCalendarScaffold]. Create it with
 * [rememberCollapsibleCalendarState].
 */
@Stable
public class CollapsibleCalendarState internal constructor(
    initialFraction: Float,
    /** Whether drags and flings also settle on [CollapsibleCalendarAnchor.TwoWeeks]. */
    public val enableTwoWeekStop: Boolean,
) {
    internal constructor(initialExpanded: Boolean) : this(if (initialExpanded) 1f else 0f, false)

    /** 1f = full month visible, 0f = single week row. Snapshot-observable. */
    public var expandFraction: Float by mutableFloatStateOf(initialFraction.coerceIn(0f, 1f))
        private set

    /** True when [expandFraction] is above 0.5f (closer to the month than to the week). */
    public val isExpanded: Boolean
        get() = expandFraction > 0.5f

    /** Snap stops in collapse order: Week, (TwoWeeks,) Month. */
    internal val anchors: List<CollapsibleCalendarAnchor> =
        if (enableTwoWeekStop) {
            CollapsibleCalendarAnchor.entries
        } else {
            listOf(CollapsibleCalendarAnchor.Week, CollapsibleCalendarAnchor.Month)
        }

    /** The enabled anchor closest to [expandFraction]. Snapshot-observable. */
    public val currentAnchor: CollapsibleCalendarAnchor
        get() {
            val fraction = expandFraction
            return anchors.minBy { abs(it.expandFraction - fraction) }
        }

    /** True while a direct drag on the calendar is in progress. Snapshot-observable. */
    internal var isDragging: Boolean by mutableStateOf(false)

    /**
     * Pixel geometry of the scaffold showing this state, if any. With it, settles
     * spring the visible height in pixels instead of [expandFraction], so the
     * calendar edge keeps one continuous speed through the TwoWeeks point, where
     * the fraction-to-height mapping changes slope.
     */
    internal var geometry: CollapsibleGeometry? = null

    /** True while [animateTo] runs, whether an app or a gesture started it. */
    internal var isAnimating: Boolean = false
        private set

    private val mutex = MutatorMutex()

    /** Animates to [CollapsibleCalendarAnchor.Month] (fully expanded). */
    public suspend fun expand(): Unit = animateTo(1f)

    /** Animates to [CollapsibleCalendarAnchor.Week] (single week row). */
    public suspend fun collapse(): Unit = animateTo(0f)

    /** Animates to [anchor]; works for [CollapsibleCalendarAnchor.TwoWeeks] even without [enableTwoWeekStop]. */
    public suspend fun animateTo(anchor: CollapsibleCalendarAnchor): Unit = animateTo(anchor.expandFraction)

    /**
     * Springs [expandFraction] to [target], starting at [initialVelocity]
     * (expand fraction per second, positive = expanding) so a released drag or
     * fling keeps its momentum.
     */
    internal suspend fun animateTo(
        target: Float,
        initialVelocity: Float = 0f,
    ) {
        val coerced = target.coerceIn(0f, 1f)
        mutex.mutate {
            isAnimating = true
            try {
                springTo(coerced, initialVelocity)
            } finally {
                isAnimating = false
            }
        }
    }

    private suspend fun springTo(
        target: Float,
        initialVelocity: Float,
    ) {
        val pixels = geometry
        val startFraction = expandFraction
        val startPx = pixels?.heightAt(startFraction) ?: 0f
        val targetPx = pixels?.heightAt(target) ?: 0f
        if (pixels != null && abs(targetPx - startPx) >= 1f) {
            // Spring the height itself: heightAt is piecewise linear with a different
            // slope on each side of TwoWeeks, so a spring on the fraction would change
            // the on-screen speed abruptly there and crawl through the last row.
            animate(
                initialValue = startPx,
                targetValue = targetPx,
                initialVelocity = pixels.pixelVelocity(startFraction, initialVelocity),
                animationSpec = SettlePixelSpring,
            ) { value, _ ->
                expandFraction = pixels.fractionAt(value)
            }
        } else {
            animate(
                initialValue = startFraction,
                targetValue = target,
                initialVelocity = initialVelocity,
                animationSpec = SettleSpring,
            ) { value, _ ->
                expandFraction = value.coerceIn(0f, 1f)
            }
        }
        // Land exactly on the anchor, whatever the float round trip through pixels gave.
        expandFraction = target
    }

    /** Cancels a running [animateTo] so a drag can take over. */
    internal suspend fun stopAnimation() {
        mutex.mutate(MutatePriority.UserInput) {}
    }

    internal fun dragBy(delta: Float): Float {
        val old = expandFraction
        expandFraction = (old + delta).coerceIn(0f, 1f)
        return expandFraction - old
    }

    internal fun snapTo(fraction: Float) {
        expandFraction = fraction.coerceIn(0f, 1f)
    }

    /**
     * Where a released drag settles: the next anchor in the fling direction when
     * |[velocity]| exceeds [velocityThreshold] (px/s, positive = expanding), else
     * the nearest anchor (ties collapse).
     */
    internal fun settleTarget(
        velocity: Float,
        velocityThreshold: Float,
    ): Float {
        val fraction = expandFraction
        val stops = anchors.map { it.expandFraction }
        return when {
            velocity < 0f && -velocity > velocityThreshold ->
                stops.lastOrNull { it < fraction - SETTLE_EPSILON } ?: stops.first()

            velocity > 0f && velocity > velocityThreshold ->
                stops.firstOrNull { it > fraction + SETTLE_EPSILON } ?: stops.last()

            // Nearest stop; on a tie the lower (more collapsed) one wins.
            else -> stops.minBy { stop -> abs(stop - fraction) + (if (stop > fraction) SETTLE_EPSILON else 0f) }
        }
    }

    /** Holds [Saver]. */
    public companion object {
        /**
         * Saves only [isExpanded]: it restores to the month or the week and without
         * [enableTwoWeekStop].
         */
        public val Saver: Saver<CollapsibleCalendarState, Boolean> =
            Saver(
                save = { it.isExpanded },
                restore = { CollapsibleCalendarState(it) },
            )

        /** Saves the current anchor and the two-week flag. */
        internal val AnchorSaver: Saver<CollapsibleCalendarState, Any> =
            listSaver(
                save = { listOf(it.currentAnchor.ordinal, it.enableTwoWeekStop) },
                restore = {
                    CollapsibleCalendarState(
                        initialFraction = CollapsibleCalendarAnchor.entries[it[0] as Int].expandFraction,
                        enableTwoWeekStop = it[1] as Boolean,
                    )
                },
            )
    }
}

private const val SETTLE_EPSILON = 0.001f

private val SettleSpring =
    spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

/** [SettleSpring] for a height in pixels: settles once within half a pixel. */
private val SettlePixelSpring =
    spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
        visibilityThreshold = 0.5f,
    )

/**
 * Remembers a saveable [CollapsibleCalendarState] that starts expanded
 * (month) when [initialExpanded] is true, otherwise collapsed (week).
 */
@Composable
public fun rememberCollapsibleCalendarState(initialExpanded: Boolean = true): CollapsibleCalendarState =
    rememberSaveable(saver = CollapsibleCalendarState.Saver) {
        CollapsibleCalendarState(initialExpanded)
    }

/**
 * Remembers a saveable [CollapsibleCalendarState] that starts at [initialAnchor]
 * and, with [enableTwoWeekStop], also settles on [CollapsibleCalendarAnchor.TwoWeeks].
 */
@Composable
public fun rememberCollapsibleCalendarState(
    initialAnchor: CollapsibleCalendarAnchor,
    enableTwoWeekStop: Boolean = false,
): CollapsibleCalendarState = rememberAnchoredCollapsibleState(initialAnchor.expandFraction, enableTwoWeekStop)

/** [rememberCollapsibleCalendarState] with a [CollapsibleCalendarAnchor.TwoWeeks] stop switch. */
@Composable
public fun rememberCollapsibleCalendarState(
    initialExpanded: Boolean = true,
    enableTwoWeekStop: Boolean,
): CollapsibleCalendarState = rememberAnchoredCollapsibleState(if (initialExpanded) 1f else 0f, enableTwoWeekStop)

@Composable
private fun rememberAnchoredCollapsibleState(
    initialFraction: Float,
    enableTwoWeekStop: Boolean,
): CollapsibleCalendarState =
    rememberSaveable(enableTwoWeekStop, saver = CollapsibleCalendarState.AnchorSaver) {
        CollapsibleCalendarState(initialFraction, enableTwoWeekStop)
    }

/**
 * Replaces the original CalendarLayout: a month calendar that collapses into
 * a week row as the [content] below is scrolled up, and expands back when the
 * content is scrolled down at its top. Vertical drags directly on the week
 * header and the calendar collapse/expand it too. Programmatic control via
 * [CollapsibleCalendarState.expand]/[CollapsibleCalendarState.collapse].
 *
 * [dayHeight] is the row height assumed until the rows are measured; after
 * that the collapse geometry follows the measured rows (large text, labels).
 */
@Composable
public fun CollapsibleCalendarScaffold(
    calendarState: CalendarState,
    weekState: WeekCalendarState,
    modifier: Modifier = Modifier,
    state: CollapsibleCalendarState = rememberCollapsibleCalendarState(),
    dayHeight: Dp = 48.dp,
    gesturesEnabled: Boolean = true,
    weekHeader: (@Composable ColumnScope.(List<DayOfWeek>) -> Unit)? = { CalendarDefaults.WeekHeader(it) },
    dayContent: @Composable BoxScope.(CalendarDay) -> Unit,
    content: @Composable () -> Unit,
) {
    CollapsibleCalendarScaffoldImpl(
        calendarState = calendarState,
        weekState = weekState,
        modifier = modifier,
        state = state,
        dayHeight = dayHeight,
        gesturesEnabled = gesturesEnabled,
        enableDirectDrag = true,
        dragHandle = null,
        weekNumber = null,
        weekHeader = weekHeader,
        dayContent = dayContent,
        content = content,
    )
}

/**
 * [CollapsibleCalendarScaffold] with direct-drag options. With
 * [enableDirectDrag] (default), vertical drags on the week header, the
 * calendar grid and the optional [dragHandle] (drawn below the calendar, for
 * example [CalendarDefaults.CollapsibleDragHandle]) collapse and expand the
 * calendar even when [content] does not scroll; releases snap to the
 * [CollapsibleCalendarAnchor]s enabled on [state]. [gesturesEnabled] = false
 * turns off both nested-scroll and direct-drag gestures.
 *
 * While collapsed, paging the week strip horizontally keeps [calendarState]
 * on the paged week's month, and while expanded, paging months keeps
 * [weekState] inside the visible month.
 *
 * [dayHeight] is the row height assumed until the rows are measured; after
 * that the collapse geometry follows the measured rows (large text, labels).
 *
 * @param showWeekNumbers Shows a leading week-number column in both the month
 *   grid and the collapsed week strip, as in [HorizontalCalendar].
 * @param weekNumber Content of that column for each week.
 */
@Composable
public fun CollapsibleCalendarScaffold(
    calendarState: CalendarState,
    weekState: WeekCalendarState,
    modifier: Modifier = Modifier,
    state: CollapsibleCalendarState = rememberCollapsibleCalendarState(),
    dayHeight: Dp = 48.dp,
    gesturesEnabled: Boolean = true,
    enableDirectDrag: Boolean = true,
    dragHandle: (@Composable () -> Unit)? = null,
    showWeekNumbers: Boolean = false,
    weekNumber: @Composable (CalendarWeek) -> Unit = { CalendarDefaults.WeekNumber(it) },
    weekHeader: (@Composable ColumnScope.(List<DayOfWeek>) -> Unit)? = {
        CalendarDefaults.WeekHeader(it, leadingSpacer = showWeekNumbers)
    },
    dayContent: @Composable BoxScope.(CalendarDay) -> Unit,
    content: @Composable () -> Unit,
) {
    CollapsibleCalendarScaffoldImpl(
        calendarState = calendarState,
        weekState = weekState,
        modifier = modifier,
        state = state,
        dayHeight = dayHeight,
        gesturesEnabled = gesturesEnabled,
        enableDirectDrag = enableDirectDrag,
        dragHandle = dragHandle,
        weekNumber = if (showWeekNumbers) weekNumber else null,
        weekHeader = weekHeader,
        dayContent = dayContent,
        content = content,
    )
}

/** A Material 3 grab bar for the `dragHandle` slot of [CollapsibleCalendarScaffold]. */
@Composable
public fun CalendarDefaults.CollapsibleDragHandle(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
) {
    Box(modifier.fillMaxWidth().height(20.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(width = 32.dp, height = 4.dp).background(color, RoundedCornerShape(2.dp)))
    }
}

/**
 * Pixel geometry of the morph: heights and the vertical shift of the month
 * grid as a function of the expand fraction. Week (0f) shows the anchor week
 * row, TwoWeeks shows exactly that row plus its neighbour, Month (1f) all rows.
 */
internal class CollapsibleGeometry(
    private val dayPx: Float,
    private val rows: Int,
    private val anchorRow: Int,
) {
    private val twoWeeks = CollapsibleCalendarAnchor.TwoWeeks.expandFraction
    private val twoWeekTopRow = anchorRow.coerceAtMost(rows - 2).coerceAtLeast(0)
    private val minHeight = dayPx
    private val midHeight = dayPx * minOf(2, rows)
    private val maxHeight = dayPx * rows

    fun heightAt(fraction: Float): Float =
        if (fraction >= twoWeeks) {
            lerp(midHeight, maxHeight, (fraction - twoWeeks) / (1f - twoWeeks))
        } else {
            lerp(minHeight, midHeight, fraction / twoWeeks)
        }

    fun shiftAt(fraction: Float): Float =
        if (fraction >= twoWeeks) {
            lerp(twoWeekTopRow * dayPx, 0f, (fraction - twoWeeks) / (1f - twoWeeks))
        } else {
            lerp(anchorRow * dayPx, twoWeekTopRow * dayPx, fraction / twoWeeks)
        }

    fun fractionAt(height: Float): Float {
        val h = height.coerceIn(minHeight, maxHeight)
        return if (h >= midHeight) {
            val span = maxHeight - midHeight
            if (span <= 0f) 1f else twoWeeks + (h - midHeight) / span * (1f - twoWeeks)
        } else {
            val span = midHeight - minHeight
            if (span <= 0f) 0f else (h - minHeight) / span * twoWeeks
        }
    }

    /**
     * Converts a release velocity in px/s (positive = expand) into expand
     * fraction per second at [fraction], using the slope of the segment the
     * fraction is on ([heightAt] is piecewise linear around TwoWeeks).
     */
    fun fractionVelocity(
        fraction: Float,
        velocityPx: Float,
    ): Float {
        val upper = fraction >= twoWeeks
        val spanPx = if (upper) maxHeight - midHeight else midHeight - minHeight
        val spanFraction = if (upper) 1f - twoWeeks else twoWeeks
        return if (spanPx <= 0f) 0f else velocityPx * spanFraction / spanPx
    }

    /** The inverse of [fractionVelocity]: expand fraction per second at [fraction] to px/s. */
    fun pixelVelocity(
        fraction: Float,
        fractionVelocity: Float,
    ): Float {
        val upper = fraction >= twoWeeks
        val spanPx = if (upper) maxHeight - midHeight else midHeight - minHeight
        val spanFraction = if (upper) 1f - twoWeeks else twoWeeks
        return fractionVelocity * spanPx / spanFraction
    }

    /** Applies a vertical drag of [deltaPx] (positive = expand); returns the consumed pixels. */
    fun dragBy(
        state: CollapsibleCalendarState,
        deltaPx: Float,
    ): Float {
        val old = heightAt(state.expandFraction)
        val new = (old + deltaPx).coerceIn(minHeight, maxHeight)
        if (new == old) return 0f
        state.snapTo(fractionAt(new))
        return new - old
    }

    private fun lerp(
        start: Float,
        stop: Float,
        fraction: Float,
    ): Float = start + (stop - start) * fraction.coerceIn(0f, 1f)
}

private val SETTLE_VELOCITY_THRESHOLD = 125.dp

/** Quiet time after the last nested-scroll delta before the calendar settles on an anchor. */
private const val SCROLL_IDLE_SETTLE_MILLIS = 150L

/** The one settle animation a scroll or fling owns, and whether a pointer is held down. */
private class ScrollSettle {
    private var job: Job? = null
    var pointerDown: Boolean = false

    fun replace(next: Job) {
        job?.cancel()
        job = next
    }
}

private fun CalendarWeek.startDate(): LocalDate = days.first().date

private fun CalendarWeek.touches(month: YearMonth): Boolean =
    days.any { YearMonth(it.date.year, it.date.month) == month }

/** The rows the month pager shows for [month], without the hidden weekdays. */
private fun CalendarState.visibleWeeks(month: YearMonth): List<CalendarWeek> =
    monthGrid(month, firstDayOfWeek, outDateStyle, visibleDaysOfWeek).weeks

/** The first day of [month] on a visible weekday. */
private fun CalendarState.firstVisibleDay(month: YearMonth): LocalDate =
    visibleWeeks(month)
        .flatMap { it.days }
        .firstOrNull { it.position == DayPosition.MonthDate }
        ?.date
        ?: month.firstDay

@Composable
private fun CollapsibleCalendarScaffoldImpl(
    calendarState: CalendarState,
    weekState: WeekCalendarState,
    modifier: Modifier,
    state: CollapsibleCalendarState,
    dayHeight: Dp,
    gesturesEnabled: Boolean,
    enableDirectDrag: Boolean,
    dragHandle: (@Composable () -> Unit)?,
    weekNumber: (@Composable (CalendarWeek) -> Unit)?,
    weekHeader: (@Composable ColumnScope.(List<DayOfWeek>) -> Unit)?,
    dayContent: @Composable BoxScope.(CalendarDay) -> Unit,
    content: @Composable () -> Unit,
) {
    val visibleMonth = calendarState.firstVisibleMonth
    val weeks =
        remember(
            visibleMonth,
            calendarState.firstDayOfWeek,
            calendarState.outDateStyle,
            calendarState.visibleDaysOfWeek,
        ) {
            calendarState.visibleWeeks(visibleMonth)
        }
    val rows = weeks.size
    // By range: a week's first visible day depends on which weekdays are hidden.
    val weekStart = weekState.firstVisibleWeekStart
    val weekDates = weekStart..weekStart.shiftDays(6)
    val anchorRow = weeks.indexOfFirst { it.startDate() in weekDates }.coerceAtLeast(0)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val minRowPx = with(density) { dayHeight.toPx() }
    // Rows wrap their day cells, so they can be taller or shorter than dayHeight; once
    // measured, the morph follows the real rows so no slice of a neighbour row shows.
    var measuredRowPx by remember { mutableFloatStateOf(0f) }
    val rowPx = if (measuredRowPx > 0f) measuredRowPx else minRowPx
    val geometry = remember(rowPx, rows, anchorRow) { CollapsibleGeometry(rowPx, rows, anchorRow) }
    val currentGeometry by rememberUpdatedState(geometry)
    SideEffect { state.geometry = geometry }
    DisposableEffect(state) { onDispose { state.geometry = null } }
    val thresholdPx = with(density) { SETTLE_VELOCITY_THRESHOLD.toPx() }
    val currentThresholdPx by rememberUpdatedState(thresholdPx)
    val settle = remember(state) { ScrollSettle() }

    // Collapsed: paging the week strip moves the month pager along.
    LaunchedEffect(calendarState, weekState, state) {
        snapshotFlow { weekState.firstVisibleWeek }.collect { week ->
            if (state.expandFraction > 0f) return@collect
            val current = calendarState.firstVisibleMonth
            if (week.touches(current)) return@collect
            val start = week.startDate()
            val date = if (YearMonth(start.year, start.month) > current) start else week.days.last().date
            calendarState.scrollToMonth(YearMonth(date.year, date.month))
        }
    }
    // Expanded: paging months keeps the week strip inside the visible month. Paging back to
    // the month of the week the app or user last chose returns to that week.
    LaunchedEffect(calendarState, weekState, state) {
        var chosen = weekState.firstVisibleWeek
        var synced: LocalDate? = null
        snapshotFlow { calendarState.firstVisibleMonth }.collect { month ->
            if (state.expandFraction <= 0f) return@collect
            val current = weekState.firstVisibleWeek
            if (current.startDate() != synced) chosen = current
            val target =
                when {
                    chosen.touches(month) -> chosen.startDate()
                    current.touches(month) -> return@collect
                    else -> calendarState.firstVisibleDay(month)
                }
            if (target == current.startDate()) return@collect
            weekState.scrollToDate(target)
            synced = weekState.firstVisibleWeek.startDate()
        }
    }

    val connection =
        remember(state, gesturesEnabled) {
            object : NestedScrollConnection {
                override fun onPreScroll(
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (!gesturesEnabled) return Offset.Zero
                    val dy = available.y
                    if (dy < 0f && state.expandFraction > 0f) {
                        return Offset(0f, consumeScroll(dy))
                    }
                    return Offset.Zero
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (!gesturesEnabled) return Offset.Zero
                    val dy = available.y
                    if (dy > 0f && state.expandFraction < 1f) {
                        return Offset(0f, consumeScroll(dy))
                    }
                    return Offset.Zero
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    val fraction = state.expandFraction
                    if (gesturesEnabled && fraction > 0f && fraction < 1f) {
                        val target = state.settleTarget(available.y, velocityThreshold = 0f)
                        val velocity = currentGeometry.fractionVelocity(fraction, available.y)
                        settle.replace(scope.launch { state.animateTo(target, initialVelocity = velocity) })
                        return available
                    }
                    return Velocity.Zero
                }

                /**
                 * Applies a scroll delta to the calendar. A running settle is cancelled so it
                 * does not fight the scroll, and a settle is scheduled for when the deltas stop:
                 * mouse wheels and trackpads (desktop, web) and a content fling that runs into
                 * the calendar send no fling of their own, which used to leave the calendar
                 * stuck between rows.
                 */
                private fun consumeScroll(dy: Float): Float {
                    val consumed = currentGeometry.dragBy(state, dy)
                    if (consumed != 0f) {
                        settle.replace(
                            scope.launch {
                                delay(SCROLL_IDLE_SETTLE_MILLIS)
                                // A held finger or mouse button still owns the gesture; its
                                // release dispatches a fling that settles instead.
                                if (settle.pointerDown || state.isDragging) return@launch
                                // An expand() or collapse() called since the last delta wins.
                                if (state.isAnimating) return@launch
                                val fraction = state.expandFraction
                                if (state.anchors.none { it.expandFraction == fraction }) {
                                    state.animateTo(state.settleTarget(0f, currentThresholdPx))
                                }
                            },
                        )
                    }
                    return consumed
                }
            }
        }
    val dragState = rememberDraggableState { delta -> currentGeometry.dragBy(state, delta) }
    val dragModifier =
        Modifier.draggable(
            state = dragState,
            orientation = Orientation.Vertical,
            enabled = gesturesEnabled && enableDirectDrag,
            onDragStarted = {
                state.isDragging = true
                state.stopAnimation()
            },
            onDragStopped = { velocity ->
                state.isDragging = false
                val target = state.settleTarget(velocity, thresholdPx)
                val fractionVelocity = currentGeometry.fractionVelocity(state.expandFraction, velocity)
                state.animateTo(target, initialVelocity = fractionVelocity)
            },
        )
    Column(
        modifier
            .pointerInput(settle) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        settle.pointerDown = event.changes.any { it.pressed }
                    }
                }
            }.nestedScroll(connection),
    ) {
        Column(dragModifier) {
            weekHeader?.invoke(this, daysOfWeek(calendarState.firstDayOfWeek, calendarState.visibleDaysOfWeek))
            // Only the month/week swap recomposes; every frame of a drag or settle
            // reads expandFraction in layout (height) and placement (shift) alone,
            // so the month grid is not recomposed 60+ times a second.
            val showMonth by remember(state) { derivedStateOf { state.expandFraction > 0f || state.isDragging } }
            Box(
                Modifier
                    .fillMaxWidth()
                    .layout { measurable, constraints ->
                        val height =
                            currentGeometry
                                .heightAt(state.expandFraction)
                                .roundToInt()
                                .coerceIn(constraints.minHeight, constraints.maxHeight)
                        val fixed = constraints.copy(minHeight = height, maxHeight = height)
                        val placeable = measurable.measure(fixed)
                        layout(placeable.width, height) { placeable.place(0, 0) }
                    }.clipToBounds(),
            ) {
                // The month grid stays fully opaque while it morphs: the clip and
                // the vertical shift leave only the anchor week row visible at 0f,
                // so swapping in the week pager once settled shows no blink.
                if (showMonth) {
                    // Rows come from the visible month's own page: the pager can be as tall as a
                    // six-row neighbour, which made a five-row month show a slice of the row above
                    // the anchor week and an empty row below it while morphing.
                    CollapsibleMonthPager(
                        state = calendarState,
                        showWeekNumbers = weekNumber != null,
                        weekNumber = weekNumber ?: { CalendarDefaults.WeekNumber(it) },
                        onVisiblePageHeight = { month, height ->
                            val pageRows = calendarState.visibleWeeks(month).size
                            if (height > 0 && pageRows > 0) measuredRowPx = height.toFloat() / pageRows
                        },
                        dayContent = dayContent,
                        modifier =
                            Modifier
                                .wrapContentHeight(align = Alignment.Top, unbounded = true)
                                .offset { IntOffset(0, -currentGeometry.shiftAt(state.expandFraction).roundToInt()) },
                    )
                } else {
                    WeekCalendar(
                        state = weekState,
                        modifier = Modifier.onSizeChanged { if (it.height > 0) measuredRowPx = it.height.toFloat() },
                        showWeekNumbers = weekNumber != null,
                        weekNumber = weekNumber ?: { CalendarDefaults.WeekNumber(it) },
                        weekHeader = null,
                        dayContent = dayContent,
                    )
                }
            }
            dragHandle?.invoke()
        }
        Box(Modifier.weight(1f)) { content() }
    }
}
