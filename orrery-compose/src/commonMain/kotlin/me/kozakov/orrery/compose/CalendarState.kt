package me.kozakov.orrery.compose

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.core.CalendarPages
import me.kozakov.orrery.core.OutDateStyle
import kotlin.math.abs

/** Far animated jumps teleport near the target first (months). */
internal const val FAR_JUMP_MONTHS: Int = 12

private val UNBOUNDED_START_MONTH = YearMonth(-19999, 1)
private val UNBOUNDED_END_MONTH = YearMonth(19999, 12)

/**
 * State holder for [HorizontalCalendar] and [VerticalCalendar]. Create it with
 * [rememberCalendarState].
 */
@Stable
@Suppress("TooManyFunctions")
public class CalendarState internal constructor(
    startMonth: YearMonth?,
    endMonth: YearMonth?,
    firstVisibleMonth: YearMonth,
    firstDayOfWeek: DayOfWeek,
    outDateStyle: OutDateStyle,
    visibleDaysOfWeek: Set<DayOfWeek> = ALL_DAYS_OF_WEEK_SET,
) {
    init {
        require(visibleDaysOfWeek.isNotEmpty()) {
            "visibleDaysOfWeek must not be empty"
        }
    }

    /** Inclusive range start; null scrolls unboundedly into the past. */
    public var startMonth: YearMonth? by mutableStateOf(startMonth)
        private set

    /** Inclusive range end; null scrolls unboundedly into the future. */
    public var endMonth: YearMonth? by mutableStateOf(endMonth)
        private set

    internal val effectiveStartMonth: YearMonth
        get() = startMonth ?: UNBOUNDED_START_MONTH

    internal val effectiveEndMonth: YearMonth
        get() = endMonth ?: UNBOUNDED_END_MONTH

    /** First day of each week row. Snapshot state: setting it re-lays out the grid. */
    public var firstDayOfWeek: DayOfWeek by mutableStateOf(firstDayOfWeek)

    /** Which days of the neighbouring months fill partial week rows. Snapshot state. */
    public var outDateStyle: OutDateStyle by mutableStateOf(outDateStyle)

    private var visibleDaysOfWeekState: Set<DayOfWeek> by mutableStateOf(visibleDaysOfWeek)

    /** Subset of weekdays rendered in each week row (must not be empty). */
    public var visibleDaysOfWeek: Set<DayOfWeek>
        get() = visibleDaysOfWeekState
        set(value) {
            require(value.isNotEmpty()) { "visibleDaysOfWeek must not be empty" }
            visibleDaysOfWeekState = value
        }

    /** List items per month: 2 when sticky headers add a header item per month. */
    internal var itemsPerMonth: Int = 1

    /**
     * Switches [itemsPerMonth] to [count] while keeping [firstVisibleMonth] in
     * place. Safe to call during composition, before the list of the new
     * layout measures, so no frame shows the month the old index maps to.
     */
    internal fun useItemsPerMonth(count: Int) {
        if (itemsPerMonth == count) return
        val visible = firstVisibleMonth
        val source = lastScrollSource
        itemsPerMonth = count
        val index = indexOf(visible)
        anchorSource = source
        anchorMonth = monthAtIndex(index)
        listState.requestScrollToItem(index)
    }

    internal val listState: LazyListState =
        LazyListState(
            firstVisibleItemIndex = indexOf(firstVisibleMonth),
        )

    /** Months in the effective range; unbounded sides count to the supported date extremes. */
    public val monthCount: Int
        get() = CalendarPages.monthCount(effectiveStartMonth, effectiveEndMonth)

    /** The month at the first visible page. Snapshot-observable. */
    public val firstVisibleMonth: YearMonth
        get() = CalendarPages.monthAt(effectiveStartMonth, listState.firstVisibleItemIndex / itemsPerMonth)

    /**
     * The dates painted by the month pages that currently intersect the
     * viewport (any pixel counts, so a half-swiped pager covers both months):
     * from the first date of the first visible month's grid to the last date
     * of the last visible month's grid. The in/out dates of partial weeks are
     * included unless [outDateStyle] is [OutDateStyle.None]; hidden
     * [visibleDaysOfWeek] do not narrow the range. Before the first layout
     * this is the grid of [firstVisibleMonth]. Snapshot-observable; see
     * [visibleDateRangeFlow] for a prefetching flow.
     */
    public val visibleDateRange: ClosedRange<LocalDate>
        get() = prefetchedDateRange(prefetchMonths = 0)

    /** [visibleDateRange] widened by [prefetchMonths] whole months per side, clamped to [startMonth]..[endMonth]. */
    internal fun prefetchedDateRange(prefetchMonths: Int): ClosedRange<LocalDate> {
        val lastPage = monthCount - 1
        val span = listState.visibleIndexSpan()
        val firstPage = ((span?.first ?: listState.firstVisibleItemIndex) / itemsPerMonth).coerceIn(0, lastPage)
        val lastVisiblePage = ((span?.last ?: 0) / itemsPerMonth).coerceIn(firstPage, lastPage)
        val first = CalendarPages.monthAt(effectiveStartMonth, firstPage)
        val last = CalendarPages.monthAt(effectiveStartMonth, lastVisiblePage)
        val exact =
            monthGridStart(first, firstDayOfWeek, outDateStyle)..monthGridEnd(last, firstDayOfWeek, outDateStyle)
        if (prefetchMonths == 0) return exact
        return widenWithin(
            exact = exact,
            wantedStart = CalendarPages.monthAt(first, -prefetchMonths).firstDay,
            wantedEnd = CalendarPages.monthAt(last, prefetchMonths).lastDay,
            minBound = startMonth?.firstDay,
            maxBound = endMonth?.lastDay,
        )
    }

    private var programmaticScrolls: Int by mutableIntStateOf(0)

    /** Month the last programmatic scroll (or the initial state) left visible. */
    private var anchorMonth: YearMonth by mutableStateOf(this.firstVisibleMonth)
    private var anchorSource: ScrollSource by mutableStateOf(ScrollSource.Initial)

    /**
     * What brought [firstVisibleMonth] into view: [ScrollSource.Initial] until
     * anything scrolls, [ScrollSource.Programmatic] during and after
     * [scrollToMonth]/[animateScrollToMonth] (and the date/today variants),
     * [ScrollSource.UserDrag] while the user drags or flings the pager and after
     * such a gesture settles on another month. Snapshot-observable.
     */
    public val lastScrollSource: ScrollSource
        get() {
            if (programmaticScrolls > 0) return ScrollSource.Programmatic
            if (listState.isScrollInProgress) return ScrollSource.UserDrag
            val visible = firstVisibleMonth
            // A target near the end of a vertical list can settle on an earlier first item.
            val clampedAtEnd = visible < anchorMonth && !listState.canScrollForward
            return if (visible != anchorMonth && !clampedAtEnd) ScrollSource.UserDrag else anchorSource
        }

    private suspend fun programmaticScroll(
        month: YearMonth,
        block: suspend () -> Unit,
    ) {
        anchorMonth = monthAtIndex(indexOf(month))
        anchorSource = ScrollSource.Programmatic
        programmaticScrolls++
        try {
            block()
        } finally {
            programmaticScrolls--
        }
    }

    /** Calendars currently composed with this state. */
    private var attachedCalendars = 0

    /** Called by a calendar while it hosts [listState]. */
    internal fun attach() {
        attachedCalendars++
    }

    internal fun detach() {
        attachedCalendars--
    }

    /** A calendar inside a subcomposed slot attaches in the layout after its parent's effects, so allow one frame. */
    private suspend fun awaitAttached(): Boolean {
        if (attachedCalendars == 0) withFrameNanos {}
        return attachedCalendars > 0
    }

    /** Target of the running programmatic scroll, or null when none is running. Snapshot-observable. */
    internal val runningScrollTarget: YearMonth?
        get() = if (programmaticScrolls > 0) anchorMonth else null

    /**
     * The month a header should name: the target of a running programmatic
     * scroll, else [firstVisibleMonth]. A target near the end of a vertical
     * list that settled on an earlier first item stays the target.
     */
    internal val headerMonth: YearMonth
        get() {
            val visible = firstVisibleMonth
            val clampedAtEnd =
                anchorSource == ScrollSource.Programmatic &&
                    visible < anchorMonth &&
                    !listState.isScrollInProgress &&
                    !listState.canScrollForward
            return runningScrollTarget ?: if (clampedAtEnd) anchorMonth else visible
        }

    /** Jumps to [month], clamped to [startMonth]..[endMonth]. */
    public suspend fun scrollToMonth(month: YearMonth) {
        programmaticScroll(month) {
            // Without a calendar on screen the list never lays out, and scrollToItem would wait for it.
            if (attachedCalendars == 0) {
                listState.requestScrollToItem(indexOf(month))
            } else {
                listState.scrollToItem(indexOf(month))
            }
        }
    }

    /**
     * Animates to [month], clamped to [startMonth]..[endMonth]. Far targets first
     * jump close to the target, then animate the rest. Jumps when no calendar
     * shows this state.
     */
    public suspend fun animateScrollToMonth(month: YearMonth) {
        programmaticScroll(month) {
            if (!awaitAttached()) {
                listState.requestScrollToItem(indexOf(month))
                return@programmaticScroll
            }
            val target = indexOf(month)
            val current = listState.firstVisibleItemIndex
            if (abs(target - current) > FAR_JUMP_MONTHS * itemsPerMonth) {
                val approach =
                    if (target > current) target - 2 * itemsPerMonth else target + 2 * itemsPerMonth
                listState.scrollToItem(approach.coerceIn(0, (monthCount - 1) * itemsPerMonth))
            }
            listState.animateScrollToItem(target)
        }
    }

    /**
     * Animates to the month after [firstVisibleMonth]; stays on the last
     * month when already there (clamped to [startMonth]..[endMonth]). While a
     * programmatic scroll runs, steps on from its target, so quick repeated
     * calls each move one month.
     */
    public suspend fun animateScrollToNextMonth() {
        animateScrollToMonth(relativeMonth(1))
    }

    /** Animates to the month before [firstVisibleMonth], clamped to [startMonth]. */
    public suspend fun animateScrollToPreviousMonth() {
        animateScrollToMonth(relativeMonth(-1))
    }

    /** Jumps to the month after [firstVisibleMonth], clamped to [endMonth]. */
    public suspend fun scrollToNextMonth() {
        scrollToMonth(relativeMonth(1))
    }

    /** Jumps to the month before [firstVisibleMonth], clamped to [startMonth]. */
    public suspend fun scrollToPreviousMonth() {
        scrollToMonth(relativeMonth(-1))
    }

    /** The month [offset] pages from the running scroll's target or the first visible one, within the range. */
    private fun relativeMonth(offset: Int): YearMonth {
        val page = indexOf(runningScrollTarget ?: firstVisibleMonth) / itemsPerMonth
        return CalendarPages.monthAt(effectiveStartMonth, (page + offset).coerceIn(0, monthCount - 1))
    }

    /** Animates back to the current month. */
    public suspend fun animateScrollToToday() {
        animateScrollToMonth(currentYearMonth())
    }

    /** Jumps to the month containing [date] (see [scrollToMonth]). */
    public suspend fun scrollToDate(date: LocalDate) {
        scrollToMonth(YearMonth(date.year, date.month))
    }

    /** Animated counterpart of [scrollToDate]. */
    public suspend fun animateScrollToDate(date: LocalDate) {
        animateScrollToMonth(YearMonth(date.year, date.month))
    }

    /** Changes the month range (null = unbounded side), keeping the visible month if still in range. */
    public fun updateRange(
        startMonth: YearMonth?,
        endMonth: YearMonth?,
    ) {
        if (startMonth != null && endMonth != null) {
            require(startMonth <= endMonth) { "startMonth must be <= endMonth" }
        }
        val visible = firstVisibleMonth
        val source = lastScrollSource
        this.startMonth = startMonth
        this.endMonth = endMonth
        val index = indexOf(visible)
        anchorSource = source
        anchorMonth = monthAtIndex(index)
        listState.requestScrollToItem(index)
    }

    /**
     * True when [month]'s grid item lies fully inside the viewport; keyboard
     * paging in [VerticalCalendar] then only moves focus. A month that is
     * off screen or only partly peeking at the top or bottom edge is
     * scrolled to instead.
     */
    internal fun isMonthVisible(month: YearMonth): Boolean {
        val gridIndex = indexOf(month) + itemsPerMonth - 1
        val info = listState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == gridIndex } ?: return false
        return item.offset >= info.viewportStartOffset && item.offset + item.size <= info.viewportEndOffset
    }

    internal fun indexOf(month: YearMonth): Int =
        CalendarPages.monthIndex(effectiveStartMonth, month).coerceIn(0, monthCount - 1) * itemsPerMonth

    private fun monthAtIndex(index: Int): YearMonth = CalendarPages.monthAt(effectiveStartMonth, index / itemsPerMonth)

    /** Holds [Saver]. */
    public companion object {
        /**
         * Saves the month range, [firstVisibleMonth], [firstDayOfWeek], [outDateStyle] and
         * [visibleDaysOfWeek] for `rememberSaveable`.
         */
        public val Saver: Saver<CalendarState, Any> =
            listSaver(
                save = {
                    listOf(
                        it.startMonth?.toString() ?: "",
                        it.endMonth?.toString() ?: "",
                        it.firstVisibleMonth.toString(),
                        it.firstDayOfWeek.ordinal,
                        it.outDateStyle.ordinal,
                        it.visibleDaysOfWeek.toBitMask(),
                    )
                },
                restore = {
                    CalendarState(
                        startMonth = (it[0] as String).takeIf(String::isNotEmpty)?.let(YearMonth::parse),
                        endMonth = (it[1] as String).takeIf(String::isNotEmpty)?.let(YearMonth::parse),
                        firstVisibleMonth = YearMonth.parse(it[2] as String),
                        firstDayOfWeek = DayOfWeek.entries[it[3] as Int],
                        outDateStyle = OutDateStyle.entries[it[4] as Int],
                        visibleDaysOfWeek =
                            (it.getOrNull(5) as? Int)?.let(::dayOfWeekSetFromBitMask)
                                ?: ALL_DAYS_OF_WEEK_SET,
                    )
                },
            )
    }
}

/** Tells [state] that the calling calendar shows it. */
@Composable
internal fun AttachedEffect(state: CalendarState) {
    DisposableEffect(state) {
        state.attach()
        onDispose { state.detach() }
    }
}

/**
 * Remembers saveable [CalendarState]. Null [startMonth]/[endMonth] (the
 * defaults) leave that side unbounded — the calendar scrolls indefinitely.
 */
@Composable
public fun rememberCalendarState(
    startMonth: YearMonth? = null,
    endMonth: YearMonth? = null,
    firstVisibleMonth: YearMonth = currentYearMonth(),
    firstDayOfWeek: DayOfWeek = PlatformDateFormat.firstDayOfWeek(),
    outDateStyle: OutDateStyle = OutDateStyle.EndOfRow,
): CalendarState =
    rememberSaveable(saver = CalendarState.Saver) {
        CalendarState(startMonth, endMonth, firstVisibleMonth, firstDayOfWeek, outDateStyle)
    }

/**
 * Remembers saveable [CalendarState] configured with [visibleDaysOfWeek]
 * (e.g. Monday–Friday work week).
 */
@Composable
public fun rememberCalendarState(
    startMonth: YearMonth? = null,
    endMonth: YearMonth? = null,
    firstVisibleMonth: YearMonth = currentYearMonth(),
    firstDayOfWeek: DayOfWeek = PlatformDateFormat.firstDayOfWeek(),
    outDateStyle: OutDateStyle = OutDateStyle.EndOfRow,
    visibleDaysOfWeek: Set<DayOfWeek> = ALL_DAYS_OF_WEEK_SET,
): CalendarState =
    rememberSaveable(saver = CalendarState.Saver) {
        CalendarState(
            startMonth = startMonth,
            endMonth = endMonth,
            firstVisibleMonth = firstVisibleMonth,
            firstDayOfWeek = firstDayOfWeek,
            outDateStyle = outDateStyle,
            visibleDaysOfWeek = visibleDaysOfWeek,
        )
    }
