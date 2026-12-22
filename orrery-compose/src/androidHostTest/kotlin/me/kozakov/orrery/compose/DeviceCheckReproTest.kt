package me.kozakov.orrery.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.core.Selection
import me.kozakov.orrery.core.SelectionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Each test states the correct behavior, so a failure reproduces the suspected bug. */
@RunWith(AndroidJUnit4::class)
class DeviceCheckReproTest {
    @get:Rule
    val rule = createComposeRule()

    private val mon = LocalDate(2026, 7, 6)
    private val tue = LocalDate(2026, 7, 7)

    @Test
    fun dayValueStillReachesItsTargetWhenAnotherDayChangesMidway() {
        lateinit var lookup: (LocalDate) -> Float?
        var values by mutableStateOf(mapOf(mon to 0f, tue to 0f))
        rule.setContent { lookup = rememberAnimatedDayValues(values) }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { values = mapOf(mon to 1f, tue to 1f) }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(150)
        rule.waitForIdle()
        val midway = lookup(tue)!!
        assertTrue("setup: tue must be midway but is $midway", midway > 0f && midway < 1f)
        rule.runOnIdle { values = mapOf(mon to 0.5f, tue to 1f) }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(5_000)
        rule.waitForIdle()
        assertEquals(0.5f, lookup(mon)!!, 0.001f)
        assertEquals(1f, lookup(tue)!!, 0.001f)
    }

    @Test
    fun weekHeightFollowsAnimatedPaging() = weekHeight(animated = true)

    @Test
    fun weekHeightFollowsInstantPaging() = weekHeight(animated = false)

    @Test
    fun weekHeightFollowsASwipe() {
        lateinit var state: WeekCalendarState
        rule.setContent {
            state = rememberWeekCalendarState(firstVisibleDate = mon, firstDayOfWeek = DayOfWeek.MONDAY)
            WeekCalendar(state = state, modifier = Modifier.testTag("week"), weekHeader = null, dayContent = { day ->
                Box(Modifier.fillMaxWidth().height(if (day.date >= LocalDate(2026, 7, 13)) 120.dp else 40.dp))
            })
        }
        rule.onNodeWithTag("week").performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertTrue("setup: the swipe must change the week", state.firstVisibleWeek.days.first().date > mon)
        rule.onNodeWithTag("week").assertHeightIsEqualTo(120.dp)
    }

    private fun weekHeight(animated: Boolean) {
        lateinit var state: WeekCalendarState
        lateinit var scope: CoroutineScope
        rule.setContent {
            scope = rememberCoroutineScope()
            state = rememberWeekCalendarState(firstVisibleDate = mon, firstDayOfWeek = DayOfWeek.MONDAY)
            WeekCalendar(state = state, modifier = Modifier.testTag("week"), weekHeader = null, dayContent = { day ->
                val tall = day.date >= LocalDate(2026, 7, 13) && day.date < LocalDate(2026, 7, 20)
                Box(Modifier.fillMaxWidth().height(if (tall) 120.dp else 40.dp))
            })
        }
        rule.onNodeWithTag("week").assertHeightIsEqualTo(40.dp)
        rule.runOnIdle {
            scope.launch { if (animated) state.animateScrollToNextWeek() else state.scrollToNextWeek() }
        }
        rule.waitForIdle()
        assertEquals("setup: page", LocalDate(2026, 7, 13), state.firstVisibleWeek.days.first().date)
        rule.onNodeWithTag("week").assertHeightIsEqualTo(120.dp)
        rule.runOnIdle {
            scope.launch { if (animated) state.animateScrollToPreviousWeek() else state.scrollToPreviousWeek() }
        }
        rule.waitForIdle()
        rule.onNodeWithTag("week").assertHeightIsEqualTo(40.dp)
    }

    @Test
    fun dragUpdatesTheCurrentSelectionStateAfterASwap() {
        lateinit var first: CalendarSelectionState
        lateinit var second: CalendarSelectionState
        var useSecond by mutableStateOf(false)
        rule.setContent {
            first = rememberCalendarSelectionState(SelectionMode.Range())
            second = rememberCalendarSelectionState(SelectionMode.Range())
            HorizontalCalendar(
                state = rememberCalendarState(firstVisibleMonth = YearMonth(2026, 7), firstDayOfWeek = DayOfWeek.MONDAY),
                dragSelection = if (useSecond) second else first,
                dayContent = { day -> Box(Modifier.fillMaxWidth().height(40.dp).testTag(day.date.toString())) },
            )
        }
        // The gesture handler starts on the first touch, so drag once before the swap.
        longPressDrag("2026-07-07")
        val before = first.selection
        assertNotEquals("setup: the first drag must select", Selection.Empty, before)
        useSecond = true
        rule.waitForIdle()
        longPressDrag("2026-07-14")
        assertEquals("the replaced state must not change", before, first.selection)
        assertNotEquals("the current state must get the range", Selection.Empty, second.selection)
    }

    private fun longPressDrag(tag: String) {
        rule.onNodeWithTag(tag).performTouchInput {
            down(center)
            advanceEventTime(1_000)
            moveBy(Offset(width * 1f, 0f))
            moveBy(Offset(width * 1f, 0f))
            up()
        }
        rule.waitForIdle()
    }
}
