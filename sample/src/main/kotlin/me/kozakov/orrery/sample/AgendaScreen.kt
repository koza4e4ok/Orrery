package me.kozakov.orrery.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toJavaLocalDate
import me.kozakov.orrery.compose.Agenda
import me.kozakov.orrery.compose.CalendarDefaults
import me.kozakov.orrery.compose.CalendarNavHeader
import me.kozakov.orrery.compose.CollapsibleCalendarAnchor
import me.kozakov.orrery.compose.CollapsibleCalendarScaffold
import me.kozakov.orrery.compose.CollapsibleDragHandle
import me.kozakov.orrery.compose.DayDecorators
import me.kozakov.orrery.compose.DaySchedule
import me.kozakov.orrery.compose.DefaultDay
import me.kozakov.orrery.compose.HorizontalCalendar
import me.kozakov.orrery.compose.WeekEventBanners
import me.kozakov.orrery.compose.WeekSchedule
import me.kozakov.orrery.compose.YearCalendar
import me.kozakov.orrery.compose.currentDate
import me.kozakov.orrery.compose.rememberAgendaState
import me.kozakov.orrery.compose.rememberCalendarSelectionState
import me.kozakov.orrery.compose.rememberCalendarState
import me.kozakov.orrery.compose.rememberCollapsibleCalendarState
import me.kozakov.orrery.compose.rememberScheduleState
import me.kozakov.orrery.compose.rememberWeekCalendarState
import me.kozakov.orrery.compose.rememberYearCalendarState
import me.kozakov.orrery.core.CalendarDay
import me.kozakov.orrery.core.CalendarEvent
import me.kozakov.orrery.core.DayPosition
import me.kozakov.orrery.core.EventOverlapMode
import me.kozakov.orrery.core.Selection
import me.kozakov.orrery.core.SelectionMode
import me.kozakov.orrery.core.eventsByDate
import me.kozakov.orrery.lunar.LunarDayInfoProvider
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** How the agenda screen shows the event dataset. */
private enum class AgendaMode(
    val label: String,
) {
    List("Agenda"),
    Month("Month"),
    Day("Day"),
    Week("Week"),
}

/** Working hours shown by the [DaySchedule] / [WeekSchedule] time grids. */
private const val WORK_DAY_START_HOUR = 7

private const val COMPACT_HEIGHT_DP = 480

/** Below this width the Week grid pages two days at a time, so side-by-side event titles stay readable. */
private const val COMPACT_WIDTH_DP = 600
private const val COMPACT_WEEK_DAYS = 2
private const val WORK_DAY_END_HOUR = 22

/** Hour heights the time grids' Zoom chip animates between. */
private val DefaultHourHeight = 60.dp
private val ZoomedHourHeight = 104.dp

/**
 * Personal agenda: a collapsible calendar (Month / TwoWeeks / Week stops, direct drag and a
 * grab handle) with event dots, count badges, a Mon–Fri filter and a synchronized [Agenda];
 * a month grid with multi-day [WeekEventBanners]; or the same events in a [DaySchedule] /
 * [WeekSchedule] time grid limited to working hours, with side-by-side or stacked overlapping events, page
 * chevrons, an animated zoom and an Edit mode that creates, moves and resizes events by drag.
 */
@Composable
internal fun AgendaScreen() {
    val today = remember { currentDate() }
    var mode by rememberSaveable { mutableStateOf(AgendaMode.List) }
    var showYearOverview by rememberSaveable { mutableStateOf(false) }
    var stackedOverlap by rememberSaveable { mutableStateOf(false) }
    var zoomed by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var workWeekOnly by rememberSaveable { mutableStateOf(false) }
    var now by remember { mutableStateOf(systemTimeOfDay()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L)
            now = systemTimeOfDay()
        }
    }
    val rangeStart = remember(today) { today.minus(90, DateTimeUnit.DAY) }
    val rangeEnd = remember(today) { today.plus(90, DateTimeUnit.DAY) }
    val calendarState = rememberCalendarState()
    val weekState =
        rememberWeekCalendarState(
            startDate = LocalDate(today.year - 1, 1, 1),
            endDate = LocalDate(today.year + 1, 12, 31),
        )
    // The Month grid shares calendarState, so the filter applies only while the agenda is shown.
    LaunchedEffect(workWeekOnly, mode) {
        val days = if (workWeekOnly && mode == AgendaMode.List) WORK_WEEK else ALL_DAYS
        calendarState.visibleDaysOfWeek = days
        weekState.visibleDaysOfWeek = days
    }
    val yearState = rememberYearCalendarState(firstVisibleYear = today.year)
    val agendaState =
        rememberAgendaState(
            startDate = rangeStart,
            endDate = rangeEnd,
            initialVisibleDate = today,
        )
    val scheduleState =
        rememberScheduleState(
            startDate = rangeStart,
            endDate = rangeEnd,
            firstVisibleDate = today,
            minHour = WORK_DAY_START_HOUR,
            maxHour = WORK_DAY_END_HOUR,
        )
    val overlapMode = if (stackedOverlap) EventOverlapMode.Stacked() else EventOverlapMode.SideBySide
    val collapsible =
        rememberCollapsibleCalendarState(
            initialAnchor = CollapsibleCalendarAnchor.Month,
            enableTwoWeekStop = true,
        )
    val selection =
        rememberCalendarSelectionState(
            mode = SelectionMode.Single(),
            initialSelection = Selection(single = today),
        )
    val scope = rememberCoroutineScope()
    // Edits from the time grids replace this list; like all sample data it lives in memory only.
    var eventList by remember(rangeStart, rangeEnd) { mutableStateOf(SampleData.eventListFor(rangeStart..rangeEnd)) }
    val events = remember(eventList) { eventList.eventsByDate(rangeStart..rangeEnd) }
    val onSlotCreate =
        { date: LocalDate, start: LocalTime, end: LocalTime ->
            eventList = ScheduleEdits.create(eventList, date, start, end)
        }.takeIf { editing }
    val onEventMove =
        { event: CalendarEvent<Nothing>, date: LocalDate, start: LocalTime, end: LocalTime ->
            eventList = ScheduleEdits.reschedule(eventList, event, date, start, end)
        }.takeIf { editing }
    val onEventResize =
        { event: CalendarEvent<Nothing>, start: LocalTime, end: LocalTime ->
            eventList = ScheduleEdits.reschedule(eventList, event, event.span.startDate, start, end)
        }.takeIf { editing }
    val bannerEvents = remember(events) { events.values.flatten().distinctBy { it.id } }
    val lunarProvider = remember { LunarDayInfoProvider() }
    val decorators =
        listOf(
            DayDecorators.eventDotsForEvents(eventsByDate = { date -> events[date].orEmpty() }),
            DayDecorators.badge { date -> events[date].orEmpty().size },
        )
    val selectedDay = selection.selection.single ?: today
    // Sync the views to a newly selected day, but not again after rotation, which would undo paging.
    var syncedDay by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(selectedDay) {
        if (syncedDay == selectedDay.toString()) return@LaunchedEffect
        syncedDay = null
        try {
            // The collapsed calendar shows weekState's week, so it follows the selection too.
            weekState.scrollToDate(selectedDay)
            scheduleState.scrollToDate(selectedDay)
            agendaState.animateScrollToDate(selectedDay)
        } finally {
            // Rotating mid-scroll syncs again; a user's own scroll does not.
            if (isActive) syncedDay = selectedDay.toString()
        }
    }
    // The month header has no calendar under it in the time-grid modes: it follows the paged-to
    // date, and its arrows move the schedule.
    val scheduleHeaderState =
        rememberCalendarState(
            startMonth = YearMonth(rangeStart.year, rangeStart.month),
            endMonth = YearMonth(rangeEnd.year, rangeEnd.month),
        )
    val timeGrid = mode == AgendaMode.Day || mode == AgendaMode.Week
    val scheduleDate = scheduleState.firstVisibleDate
    LaunchedEffect(timeGrid, scheduleDate) {
        if (!timeGrid) return@LaunchedEffect
        val scheduleMonth = YearMonth(scheduleDate.year, scheduleDate.month)
        calendarState.scrollToMonth(scheduleMonth)
        scheduleHeaderState.scrollToMonth(scheduleMonth)
        snapshotFlow { scheduleHeaderState.firstVisibleMonth }.collect { month ->
            // In the screen's scope: the new date restarts this effect, which would cancel the scroll.
            if (month != scheduleMonth) scope.launch { scheduleState.scrollToDate(month.firstDay) }
        }
    }

    val dayEventsCount = events[selectedDay].orEmpty().size
    val lunarSubtitle = remember(selectedDay) { lunarProvider.info(selectedDay)?.label ?: "Schedule" }

    // Short windows (landscape phones) drop the big date header so the time grid keeps its room.
    val window = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current.density
    val compactHeight = window.height / density < COMPACT_HEIGHT_DP
    val weekDays = if (window.width / density < COMPACT_WIDTH_DP) COMPACT_WEEK_DAYS else 7
    Column(Modifier.fillMaxSize()) {
        if (!compactHeight) {
            SampleHeroHeader(
                date = selectedDay,
                today = today,
                subtitle = "$lunarSubtitle · $dayEventsCount event${if (dayEventsCount == 1) "" else "s"}",
                yearOverviewActive = showYearOverview,
                onTodayClick = {
                    showYearOverview = false
                    scope.launch {
                        calendarState.animateScrollToToday()
                        weekState.animateScrollToDate(today)
                        agendaState.animateScrollToDate(today)
                        scheduleState.animateScrollToDate(today)
                    }
                    selection.set(Selection(single = today))
                },
                onToggleYearOverview = { showYearOverview = !showYearOverview },
            )
        }
        // Scrolls rather than squeezing the last chip at large font scales.
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AgendaMode.entries.forEach { option ->
                FilterChip(
                    selected = option == mode && !showYearOverview,
                    onClick = {
                        showYearOverview = false
                        mode = option
                    },
                    label = { Text(option.label) },
                )
            }
            if (!showYearOverview && mode == AgendaMode.List) {
                FilterChip(
                    selected = workWeekOnly,
                    onClick = { workWeekOnly = !workWeekOnly },
                    label = { Text("Mon–Fri") },
                )
            }
        }
        if (!showYearOverview && (mode == AgendaMode.Day || mode == AgendaMode.Week)) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // One page is a day in Day mode and a week in Week mode.
                IconButton(onClick = { scope.launch { scheduleState.animateScrollToPreviousPage() } }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous page")
                }
                IconButton(onClick = { scope.launch { scheduleState.animateScrollToNextPage() } }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next page")
                }
                FilterChip(
                    selected = editing,
                    onClick = { editing = !editing },
                    label = { Text("Edit") },
                )
                FilterChip(
                    selected = stackedOverlap,
                    onClick = { stackedOverlap = !stackedOverlap },
                    label = { Text("Stacked overlap") },
                )
                FilterChip(
                    selected = zoomed,
                    onClick = {
                        zoomed = !zoomed
                        scope.launch {
                            scheduleState.animateHourHeightTo(if (zoomed) ZoomedHourHeight else DefaultHourHeight)
                        }
                    },
                    label = { Text("Zoom") },
                )
            }
            if (!compactHeight) {
                Text(
                    if (editing) {
                        "Long-press and drag empty time to add an event; drag an event or its edges to change it"
                    } else {
                        "Working hours $WORK_DAY_START_HOUR:00–$WORK_DAY_END_HOUR:00"
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HorizontalDivider()
        if (showYearOverview) {
            YearCalendar(
                state = yearState,
                modifier = Modifier.fillMaxSize().padding(8.dp),
                onMonthClick = { ym: YearMonth ->
                    showYearOverview = false
                    scope.launch {
                        calendarState.scrollToMonth(ym)
                        weekState.scrollToDate(ym.firstDay)
                        agendaState.scrollToDate(ym.firstDay)
                        scheduleState.scrollToDate(ym.firstDay)
                    }
                    selection.set(Selection(single = ym.firstDay))
                },
            )
        } else {
            // In short windows the time-grid modes rely on their day header for the dates.
            if (!compactHeight || mode == AgendaMode.List || mode == AgendaMode.Month) {
                CalendarNavHeader(state = if (timeGrid) scheduleHeaderState else calendarState)
            }
            when (mode) {
                AgendaMode.Day ->
                    DaySchedule(
                        events = { date -> events[date].orEmpty() },
                        state = scheduleState,
                        today = today,
                        currentTime = now,
                        modifier = Modifier.fillMaxSize(),
                        overlapMode = overlapMode,
                        onSlotCreate = onSlotCreate,
                        onEventMove = onEventMove,
                        onEventResize = onEventResize,
                    )

                AgendaMode.Week ->
                    WeekSchedule(
                        events = { date -> events[date].orEmpty() },
                        state = scheduleState,
                        daysPerPage = weekDays,
                        today = today,
                        currentTime = now,
                        modifier = Modifier.fillMaxSize(),
                        overlapMode = overlapMode,
                        onSlotCreate = onSlotCreate,
                        onEventMove = onEventMove,
                        onEventResize = onEventResize,
                    )

                // Multi-day events as Google Calendar-style title banners over each week row.
                AgendaMode.Month ->
                    HorizontalCalendar(
                        state = calendarState,
                        modifier = Modifier.fillMaxWidth(),
                        weekOverlay = { week ->
                            WeekEventBanners(
                                week = week,
                                events = bannerEvents,
                                maxVisibleLanes = 3,
                                onEventClick = { event -> selection.set(Selection(single = event.span.startDate)) },
                                onOverflowClick = { date, _ ->
                                    selection.set(Selection(single = date))
                                    mode = AgendaMode.List
                                },
                            )
                        },
                        dayContent = { day ->
                            BannerDayNumber(
                                day = day,
                                selected = day.date == selectedDay,
                                isToday = day.date == today,
                                onClick = { selection.set(Selection(single = day.date)) },
                            )
                        },
                    )

                AgendaMode.List ->
                    CollapsibleCalendarScaffold(
                        calendarState = calendarState,
                        weekState = weekState,
                        state = collapsible,
                        enableDirectDrag = true,
                        dragHandle = { CalendarDefaults.CollapsibleDragHandle() },
                        dayContent = { day ->
                            DefaultDay(
                                day = day,
                                selectionState = selection,
                                today = today,
                                decorators = decorators,
                            )
                        },
                    ) {
                        Agenda(
                            events = { date -> events[date].orEmpty() },
                            state = agendaState,
                            today = today,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
            }
        }
    }
}

/** A compact day number that leaves room below it for the [WeekEventBanners] lanes. */
@Composable
private fun BannerDayNumber(
    day: CalendarDay,
    selected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val background =
        when {
            selected -> colors.primary
            isToday -> colors.primaryContainer
            else -> Color.Transparent
        }
    val content =
        when {
            selected -> colors.onPrimary
            day.position != DayPosition.MonthDate -> colors.onSurfaceVariant.copy(alpha = 0.5f)
            isToday -> colors.onPrimaryContainer
            else -> colors.onSurface
        }
    Box(
        Modifier
            .fillMaxWidth()
            .height(24.dp)
            .clickable(onClick = onClick)
            // The week header is hidden from screen readers, so the cell says its full date.
            .semantics {
                contentDescription = fullDate(day.date)
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(22.dp).background(background, CircleShape), contentAlignment = Alignment.Center) {
            Text(
                "${day.date.day}",
                style = MaterialTheme.typography.labelMedium,
                color = content,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

/** The date with its weekday in the current locale, for example "Thursday, November 26, 2026". */
private fun fullDate(date: LocalDate): String =
    date.toJavaLocalDate().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))

private fun systemTimeOfDay(): LocalTime {
    val now = java.time.LocalTime.now()
    return LocalTime(now.hour, now.minute)
}
