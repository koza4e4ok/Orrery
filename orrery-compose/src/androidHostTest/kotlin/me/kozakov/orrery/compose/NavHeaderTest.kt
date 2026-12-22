package me.kozakov.orrery.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavHeaderTest {
    @get:Rule
    val rule = createComposeRule()

    private fun content(
        onTitleClick: (() -> Unit)? = null,
        firstVisible: YearMonth = YearMonth(2026, 8),
        startMonth: YearMonth? = YearMonth(2026, 7),
        endMonth: YearMonth? = YearMonth(2026, 9),
        showTodayButton: Boolean = false,
        today: YearMonth = YearMonth(2026, 7),
        todayLabel: String? = null,
    ): () -> CalendarState {
        lateinit var state: CalendarState
        rule.setContent {
            MaterialTheme {
                state =
                    rememberCalendarState(
                        startMonth = startMonth,
                        endMonth = endMonth,
                        firstVisibleMonth = firstVisible,
                        firstDayOfWeek = DayOfWeek.MONDAY,
                    )
                Column {
                    if (todayLabel != null) {
                        CalendarNavHeader(
                            state = state,
                            onTitleClick = onTitleClick,
                            showTodayButton = showTodayButton,
                            today = today,
                            todayLabel = todayLabel,
                            title = { month -> Text(month.toString(), Modifier.testTag("title")) },
                        )
                    } else {
                        CalendarNavHeader(
                            state = state,
                            onTitleClick = onTitleClick,
                            showTodayButton = showTodayButton,
                            today = today,
                            title = { month -> Text(month.toString(), Modifier.testTag("title")) },
                        )
                    }
                    HorizontalCalendar(
                        state = state,
                        dayContent = { day -> DefaultDay(day = day, animateSelection = false) },
                    )
                }
            }
        }
        return { state }
    }

    @Test
    fun nextAndPreviousButtonsPageTheCalendar() {
        val state = content()
        rule.onNodeWithContentDescription("Next month").performClick()
        rule.waitForIdle()
        assertEquals(YearMonth(2026, 9), state().firstVisibleMonth)
        rule.onNodeWithContentDescription("Previous month").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Previous month").performClick()
        rule.waitForIdle()
        assertEquals(YearMonth(2026, 7), state().firstVisibleMonth)
    }

    @Test
    fun buttonsDisableAtRangeBounds() {
        content(firstVisible = YearMonth(2026, 7))
        rule.onNodeWithContentDescription("Previous month").assertIsNotEnabled()
        rule.onNodeWithContentDescription("Next month").assertIsEnabled()
    }

    @Test
    fun buttonsStayEnabledWithOpenBounds() {
        content(startMonth = null, endMonth = null)
        rule.onNodeWithContentDescription("Previous month").assertIsEnabled()
        rule.onNodeWithContentDescription("Next month").assertIsEnabled()
    }

    @Test
    fun titleClickInvokesCallback() {
        var clicked = false
        content(onTitleClick = { clicked = true })
        // the clickable title Box merges its children's semantics
        rule.onNodeWithTag("title", useUnmergedTree = true).performClick()
        rule.runOnIdle { assertTrue(clicked) }
    }

    @Test
    fun todayButtonIsHiddenByDefault() {
        content(firstVisible = YearMonth(2026, 9))
        rule.onNodeWithText("Today").assertDoesNotExist()
    }

    @Test
    fun todayButtonJumpsBackToTodayAndHides() {
        val state = content(firstVisible = YearMonth(2026, 9), showTodayButton = true, today = YearMonth(2026, 7))
        rule.onNodeWithText("Today").assertIsDisplayed().performClick()
        rule.waitForIdle()
        assertEquals(YearMonth(2026, 7), state().firstVisibleMonth)
        rule.onNodeWithText("Today").assertDoesNotExist()
    }

    @Test
    fun todayButtonAppearsAfterPagingAwayFromToday() {
        content(firstVisible = YearMonth(2026, 7), showTodayButton = true, today = YearMonth(2026, 7))
        rule.onNodeWithText("Today").assertDoesNotExist()
        rule.onNodeWithContentDescription("Next month").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Today").assertIsDisplayed()
    }

    @Test
    fun todayButtonHidesWhenTodayIsOutsideTheMonthRange() {
        content(firstVisible = YearMonth(2026, 8), showTodayButton = true, today = YearMonth(2027, 1))
        rule.onNodeWithText("Today").assertDoesNotExist()
    }

    @Test
    fun todayButtonUsesCustomLabel() {
        content(
            firstVisible = YearMonth(2026, 9),
            showTodayButton = true,
            today = YearMonth(2026, 7),
            todayLabel = "Back to now",
        )
        rule.onNodeWithText("Back to now").assertIsDisplayed()
    }

    @Test
    fun titleChangesWithTheTapAndASecondTapMovesOnAnotherMonth() {
        val state = content(firstVisible = YearMonth(2026, 7))
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription("Next month").performClick()
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        assertEquals("setup: the page must still be moving", YearMonth(2026, 7), state().firstVisibleMonth)
        // Unmerged: the outgoing title is still fading out next to the new one.
        rule.onNodeWithText("2026-08", useUnmergedTree = true).assertExists()

        rule.onNodeWithContentDescription("Next month").performClick()
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(YearMonth(2026, 9), state().firstVisibleMonth)
        rule.onNodeWithText("2026-09", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("2026-08", useUnmergedTree = true).assertDoesNotExist()
    }
}
