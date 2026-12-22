package me.kozakov.orrery.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CollapsibleScaffoldTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun collapseSwapsMonthForWeekAndBack() {
        lateinit var collapsible: CollapsibleCalendarState
        lateinit var scope: CoroutineScope
        rule.setContent {
            scope = rememberCoroutineScope()
            collapsible = rememberCollapsibleCalendarState()
            CollapsibleCalendarScaffold(
                calendarState =
                    rememberCalendarState(
                        startMonth = YearMonth(2026, 7),
                        endMonth = YearMonth(2026, 7),
                        firstVisibleMonth = YearMonth(2026, 7),
                        firstDayOfWeek = DayOfWeek.MONDAY,
                    ),
                weekState =
                    rememberWeekCalendarState(
                        startDate = LocalDate(2026, 7, 1),
                        endDate = LocalDate(2026, 7, 31),
                        firstVisibleDate = LocalDate(2026, 7, 9),
                        firstDayOfWeek = DayOfWeek.MONDAY,
                    ),
                state = collapsible,
                dayContent = { day -> Text(day.date.toString(), Modifier.testTag("d-${day.date}")) },
            ) { Text("content") }
        }
        assertTrue(collapsible.isExpanded)
        rule.onNodeWithTag("d-2026-07-27").assertIsDisplayed() // last-row day, visible only expanded
        rule.onNodeWithText("content").assertIsDisplayed()

        scope.launch { collapsible.collapse() }
        rule.waitForIdle()
        assertFalse(collapsible.isExpanded)
        rule.onNodeWithTag("d-2026-07-06").assertIsDisplayed() // week row of Jul 9
        rule.onNodeWithTag("d-2026-07-27").assertDoesNotExist() // month replaced by week

        scope.launch { collapsible.expand() }
        rule.waitForIdle()
        assertTrue(collapsible.isExpanded)
        rule.onNodeWithTag("d-2026-07-27").assertIsDisplayed()
    }

    @Test
    fun fiveRowMonthNextToSixRowMonthLeavesNoEmptyRow() {
        // July 2026 has five Monday-first rows and August six. The month pager can be as
        // tall as August's page, which used to size July's rows from it: an empty row
        // under the last week and a slice of the row above the anchor week while morphing.
        rule.setContent {
            CollapsibleCalendarScaffold(
                calendarState =
                    rememberCalendarState(
                        startMonth = YearMonth(2026, 7),
                        endMonth = YearMonth(2026, 8),
                        firstVisibleMonth = YearMonth(2026, 7),
                        firstDayOfWeek = DayOfWeek.MONDAY,
                    ),
                weekState =
                    rememberWeekCalendarState(
                        startDate = LocalDate(2026, 7, 1),
                        endDate = LocalDate(2026, 8, 31),
                        firstVisibleDate = LocalDate(2026, 7, 27),
                        firstDayOfWeek = DayOfWeek.MONDAY,
                    ),
                state = rememberCollapsibleCalendarState(),
                dayContent = { day -> Box(Modifier.fillMaxWidth().height(48.dp).testTag("d-${day.date}")) },
            ) { Text("content", Modifier.testTag("content")) }
        }
        rule.waitForIdle()
        val lastRowBottom = rule.onNodeWithTag("d-2026-07-27").getBoundsInRoot().bottom
        val contentTop = rule.onNodeWithTag("content").getBoundsInRoot().top
        assertEquals(lastRowBottom.value, contentTop.value, 1f)
    }

    @Test
    fun scrollWithoutAFlingStillSettlesOnAnAnchor() {
        // Mouse wheels and trackpads (desktop, web) scroll without a fling at the end, so
        // the calendar used to stay wherever the last delta left it, between two rows.
        val dispatcher = NestedScrollDispatcher()
        lateinit var collapsible: CollapsibleCalendarState
        rule.setContent {
            collapsible = rememberCollapsibleCalendarState()
            CollapsibleCalendarScaffold(
                calendarState =
                    rememberCalendarState(
                        startMonth = YearMonth(2026, 7),
                        endMonth = YearMonth(2026, 7),
                        firstVisibleMonth = YearMonth(2026, 7),
                        firstDayOfWeek = DayOfWeek.MONDAY,
                    ),
                weekState =
                    rememberWeekCalendarState(
                        startDate = LocalDate(2026, 7, 1),
                        endDate = LocalDate(2026, 7, 31),
                        firstVisibleDate = LocalDate(2026, 7, 9),
                        firstDayOfWeek = DayOfWeek.MONDAY,
                    ),
                state = collapsible,
                dayContent = { Box(Modifier.fillMaxWidth().height(48.dp)) },
            ) {
                Box(Modifier.fillMaxSize().nestedScroll(object : NestedScrollConnection {}, dispatcher))
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { dispatcher.dispatchPreScroll(Offset(0f, -40f), NestedScrollSource.UserInput) }
        val afterScroll = collapsible.expandFraction
        assertTrue("the scroll should start a collapse, was $afterScroll", afterScroll > 0f && afterScroll < 1f)
        rule.mainClock.advanceTimeBy(2_000)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(1f, collapsible.expandFraction)
    }

    @Test
    fun pagingAwayAndBackReturnsToTheChosenWeek() {
        lateinit var calendarState: CalendarState
        lateinit var weekState: WeekCalendarState
        lateinit var scope: CoroutineScope
        rule.setContent {
            scope = rememberCoroutineScope()
            calendarState =
                rememberCalendarState(
                    startMonth = YearMonth(2026, 7),
                    endMonth = YearMonth(2026, 9),
                    firstVisibleMonth = YearMonth(2026, 7),
                    firstDayOfWeek = DayOfWeek.MONDAY,
                )
            weekState =
                rememberWeekCalendarState(
                    startDate = LocalDate(2026, 7, 1),
                    endDate = LocalDate(2026, 9, 30),
                    firstVisibleDate = LocalDate(2026, 7, 16),
                    firstDayOfWeek = DayOfWeek.MONDAY,
                )
            CollapsibleCalendarScaffold(
                calendarState = calendarState,
                weekState = weekState,
                dayContent = { day -> Text(day.date.toString()) },
            ) { Text("content") }
        }
        val weekStart = {
            weekState.firstVisibleWeek.days
                .first()
                .date
        }
        rule.waitForIdle()
        scope.launch { calendarState.animateScrollToNextMonth() }
        rule.waitForIdle()
        assertEquals(LocalDate(2026, 7, 27), weekStart()) // the week of Aug 1
        scope.launch { calendarState.animateScrollToPreviousMonth() }
        rule.waitForIdle()
        assertEquals(LocalDate(2026, 7, 13), weekStart())
    }

    @Test
    fun hiddenWeekdaysLeaveNoEmptyRow() {
        // August 2026 starts on a Saturday: without weekends its first row is dropped, so the
        // month has five rows, not six, and the week of Aug 1 has no visible August day.
        val workWeek = DayOfWeek.entries.toSet() - setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
        lateinit var calendarState: CalendarState
        lateinit var weekState: WeekCalendarState
        lateinit var scope: CoroutineScope
        var headerDays = emptyList<DayOfWeek>()
        rule.setContent {
            scope = rememberCoroutineScope()
            calendarState =
                rememberCalendarState(
                    startMonth = YearMonth(2026, 7),
                    endMonth = YearMonth(2026, 8),
                    firstVisibleMonth = YearMonth(2026, 7),
                    firstDayOfWeek = DayOfWeek.MONDAY,
                    visibleDaysOfWeek = workWeek,
                )
            weekState =
                rememberWeekCalendarState(
                    startDate = LocalDate(2026, 7, 1),
                    endDate = LocalDate(2026, 8, 31),
                    firstVisibleDate = LocalDate(2026, 7, 16),
                    firstDayOfWeek = DayOfWeek.MONDAY,
                    visibleDaysOfWeek = workWeek,
                )
            CollapsibleCalendarScaffold(
                calendarState = calendarState,
                weekState = weekState,
                state = rememberCollapsibleCalendarState(),
                weekHeader = { headerDays = it },
                dayContent = { day -> Box(Modifier.fillMaxWidth().height(48.dp).testTag("d-${day.date}")) },
            ) { Text("content", Modifier.testTag("content")) }
        }
        rule.waitForIdle()
        assertEquals(workWeek.toList(), headerDays)

        scope.launch { calendarState.scrollToMonth(YearMonth(2026, 8)) }
        rule.waitForIdle()
        val lastRowBottom = rule.onNodeWithTag("d-2026-08-31").getBoundsInRoot().bottom
        val contentTop = rule.onNodeWithTag("content").getBoundsInRoot().top
        assertEquals(lastRowBottom.value, contentTop.value, 1f)
        val stripStart =
            weekState.firstVisibleWeek.days
                .first()
                .date
        assertEquals(LocalDate(2026, 8, 3), stripStart)
    }

    @Test
    fun collapseCalledAfterAScrollIsNotOverriddenByTheIdleSettle() {
        val dispatcher = NestedScrollDispatcher()
        lateinit var collapsible: CollapsibleCalendarState
        lateinit var scope: CoroutineScope
        rule.setContent {
            scope = rememberCoroutineScope()
            collapsible = rememberCollapsibleCalendarState()
            JulyScaffold(collapsible) {
                Box(Modifier.fillMaxSize().nestedScroll(object : NestedScrollConnection {}, dispatcher))
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { dispatcher.dispatchPreScroll(Offset(0f, -40f), NestedScrollSource.UserInput) }
        // Late enough that the calendar is still closer to the month when the settle is due.
        rule.mainClock.advanceTimeBy(100)
        rule.runOnUiThread { scope.launch { collapsible.collapse() } }
        rule.mainClock.advanceTimeBy(2_000)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(0f, collapsible.expandFraction)
    }

    @Test
    fun pickingADayBeforeTheWeekStripWasShownDoesNotWaitForIt() {
        lateinit var collapsible: CollapsibleCalendarState
        lateinit var weekState: WeekCalendarState
        lateinit var scope: CoroutineScope
        rule.setContent {
            scope = rememberCoroutineScope()
            collapsible = rememberCollapsibleCalendarState()
            weekState = rememberJulyWeekState()
            JulyScaffold(collapsible, weekState) { Text("content") }
        }
        rule.waitForIdle()
        // The expanded scaffold does not show the strip; the scroll used to suspend until it did.
        var scrolled = false
        scope.launch {
            weekState.scrollToDate(LocalDate(2026, 7, 22))
            scrolled = true
        }
        rule.waitForIdle()
        assertTrue(scrolled)

        scope.launch { collapsible.collapse() }
        rule.waitForIdle()
        rule.onNodeWithTag("d-2026-07-20").assertIsDisplayed()
    }

    @Composable
    private fun rememberJulyWeekState(): WeekCalendarState =
        rememberWeekCalendarState(
            startDate = LocalDate(2026, 7, 1),
            endDate = LocalDate(2026, 7, 31),
            firstVisibleDate = LocalDate(2026, 7, 9),
            firstDayOfWeek = DayOfWeek.MONDAY,
        )

    @Composable
    private fun JulyScaffold(
        state: CollapsibleCalendarState,
        weekState: WeekCalendarState = rememberJulyWeekState(),
        content: @Composable () -> Unit,
    ) {
        CollapsibleCalendarScaffold(
            calendarState =
                rememberCalendarState(
                    startMonth = YearMonth(2026, 7),
                    endMonth = YearMonth(2026, 7),
                    firstVisibleMonth = YearMonth(2026, 7),
                    firstDayOfWeek = DayOfWeek.MONDAY,
                ),
            weekState = weekState,
            state = state,
            dayContent = { day -> Box(Modifier.fillMaxWidth().height(48.dp).testTag("d-${day.date}")) },
            content = content,
        )
    }
}
