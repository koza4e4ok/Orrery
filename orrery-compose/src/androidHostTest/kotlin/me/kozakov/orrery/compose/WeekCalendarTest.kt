package me.kozakov.orrery.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WeekCalendarTest {
    @get:Rule
    val rule = createComposeRule()

    private lateinit var state: WeekCalendarState
    private lateinit var scope: CoroutineScope

    private fun set() {
        rule.setContent {
            scope = rememberCoroutineScope()
            state =
                rememberWeekCalendarState(
                    startDate = LocalDate(2026, 7, 1),
                    endDate = LocalDate(2026, 8, 31),
                    firstVisibleDate = LocalDate(2026, 7, 9),
                    firstDayOfWeek = DayOfWeek.MONDAY,
                )
            WeekCalendar(
                state = state,
                dayContent = { day -> Text(day.date.toString(), Modifier.testTag("d-${day.date}")) },
            )
        }
    }

    @Test
    fun showsTheWeekContainingFirstVisibleDate() {
        set()
        // Week of Thu Jul 9 (Mon start) = Mon Jul 6 .. Sun Jul 12
        rule.onNodeWithTag("d-2026-07-06").assertIsDisplayed()
        rule.onNodeWithTag("d-2026-07-12").assertIsDisplayed()
        assertEquals(
            LocalDate(2026, 7, 6),
            state.firstVisibleWeek.days
                .first()
                .date,
        )
    }

    @Test
    fun scrollToDateMovesToItsWeek() {
        set()
        scope.launch { state.scrollToDate(LocalDate(2026, 8, 20)) } // Thursday
        rule.waitForIdle()
        rule.onNodeWithTag("d-2026-08-17").assertIsDisplayed() // that week's Monday
        assertEquals(
            LocalDate(2026, 8, 17),
            state.firstVisibleWeek.days
                .first()
                .date,
        )
    }

    /** Days are 40 dp tall, except 120 dp in the week of Jul 13. */
    private fun setWithTallSecondWeek() {
        rule.setContent {
            scope = rememberCoroutineScope()
            state =
                rememberWeekCalendarState(
                    firstVisibleDate = LocalDate(2026, 7, 6),
                    firstDayOfWeek = DayOfWeek.MONDAY,
                )
            WeekCalendar(
                state = state,
                modifier = Modifier.testTag("week"),
                weekHeader = null,
                dayContent = { day ->
                    val tall = day.date in LocalDate(2026, 7, 13)..LocalDate(2026, 7, 19)
                    Box(Modifier.fillMaxWidth().height(if (tall) 120.dp else 40.dp))
                },
            )
        }
        rule.onNodeWithTag("week").assertHeightIsEqualTo(40.dp)
    }

    @Test
    fun heightFollowsAnimatedPagingBothWays() {
        setWithTallSecondWeek()
        scope.launch { state.animateScrollToNextWeek() }
        rule.waitForIdle()
        rule.onNodeWithTag("week").assertHeightIsEqualTo(120.dp)
        scope.launch { state.animateScrollToPreviousWeek() }
        rule.waitForIdle()
        rule.onNodeWithTag("week").assertHeightIsEqualTo(40.dp)
    }

    @Test
    fun heightFollowsInstantPagingBothWays() {
        setWithTallSecondWeek()
        scope.launch { state.scrollToNextWeek() }
        rule.waitForIdle()
        rule.onNodeWithTag("week").assertHeightIsEqualTo(120.dp)
        scope.launch { state.scrollToPreviousWeek() }
        rule.waitForIdle()
        rule.onNodeWithTag("week").assertHeightIsEqualTo(40.dp)
    }

    @Test
    fun heightFollowsASwipe() {
        setWithTallSecondWeek()
        // Slow, so it settles on the next week instead of flinging past it.
        rule.onNodeWithTag("week").performTouchInput {
            swipeLeft(startX = right * 0.9f, endX = right * 0.2f, durationMillis = 2_000)
        }
        rule.waitForIdle()
        assertEquals(
            LocalDate(2026, 7, 13),
            state.firstVisibleWeek.days
                .first()
                .date,
        )
        rule.onNodeWithTag("week").assertHeightIsEqualTo(120.dp)
    }

    @Test
    fun aTallWeekKeepsItsHeightWhileDraggedTowardAShorterOne() {
        setWithTallSecondWeek()
        scope.launch { state.scrollToNextWeek() }
        rule.waitForIdle()
        rule.onNodeWithTag("week").performTouchInput {
            down(center)
            moveBy(Offset(viewConfiguration.touchSlop + 20f, 0f))
        }
        rule.waitForIdle()
        assertEquals(
            LocalDate(2026, 7, 6),
            state.firstVisibleWeek.days
                .first()
                .date,
        )
        rule.onNodeWithTag("week").assertHeightIsEqualTo(120.dp)
        rule.onNodeWithTag("week").performTouchInput { up() }
    }

    @Test
    fun scrollingWithoutACalendarOnScreenFinishes() {
        var finished = false
        rule.setContent {
            scope = rememberCoroutineScope()
            state =
                rememberWeekCalendarState(
                    firstVisibleDate = LocalDate(2026, 7, 6),
                    firstDayOfWeek = DayOfWeek.MONDAY,
                )
        }
        scope.launch {
            state.scrollToDate(LocalDate(2026, 8, 20))
            state.animateScrollToNextWeek()
            finished = true
        }
        rule.waitForIdle()
        assertTrue("the scroll must not wait for a layout", finished)
        assertEquals(
            LocalDate(2026, 8, 24),
            state.firstVisibleWeek.days
                .first()
                .date,
        )
    }
}
