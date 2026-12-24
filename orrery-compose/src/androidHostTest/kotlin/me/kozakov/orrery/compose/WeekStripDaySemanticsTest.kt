package me.kozakov.orrery.compose

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.datetime.LocalDate
import me.kozakov.orrery.core.CalendarDay
import me.kozakov.orrery.core.DayPosition
import me.kozakov.orrery.core.DisabledDates
import me.kozakov.orrery.core.Selection
import me.kozakov.orrery.core.SelectionMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** What [WeekStripDay] tells accessibility services, and its click behaviour. */
@RunWith(AndroidJUnit4::class)
class WeekStripDaySemanticsTest {
    @get:Rule
    val rule = createComposeRule()

    private val date = LocalDate(2026, 11, 23)
    private val farAway = LocalDate(2026, 1, 1)

    private fun hasContent(value: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(value))

    private fun hasState(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    private val hasNoState = SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription)

    private val day get() = rule.onNodeWithTag("day")

    private fun show(
        progress: Float? = null,
        today: LocalDate = farAway,
        selected: Boolean = false,
        enabled: Boolean = true,
        disabled: DisabledDates = DisabledDates.None,
        progressDescription: String? = null,
        describeDay: ((DayAnnouncement) -> String)? = null,
        onClick: ((CalendarDay) -> Unit)? = null,
    ) {
        rule.setContent {
            val selection =
                rememberCalendarSelectionState(
                    mode = SelectionMode.Single(),
                    initialSelection = if (selected) Selection(single = date) else Selection.Empty,
                    disabled = disabled,
                )
            WeekStripDay(
                day = CalendarDay(date, DayPosition.MonthDate),
                progress = { progress },
                modifier = Modifier.width(52.dp).testTag("day"),
                selectionState = selection,
                progressDescription = progressDescription ?: CalendarDefaults.weekStripProgressDescription(),
                today = today,
                enabled = enabled,
                describeDay = describeDay,
                onClick = onClick,
            )
        }
    }

    @Test
    fun progressFollowsTheFullDate() {
        show(progress = 0.4f)
        day.assert(hasContent("Monday, November 23, 2026, Progress: 40%")).assert(hasNoState)
    }

    @Test
    fun visibleWeekdayIsNotAnnounced() {
        show()
        val texts =
            day
                .fetchSemanticsNode()
                .config
                .getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .map { it.text }
        assertEquals(listOf("23"), texts)
    }

    @Test
    fun missingProgressIsNotAnnounced() {
        show(progress = null)
        day.assert(hasContent("Monday, November 23, 2026"))
    }

    @Test
    fun nanProgressIsNotAnnounced() {
        show(progress = Float.NaN)
        day.assert(hasContent("Monday, November 23, 2026"))
    }

    @Test
    fun strayPercentSignInTheTemplateIsAnnouncedAsIs() {
        show(progress = 0.4f, progressDescription = "%1\$d% done")
        day.assert(hasContent("Monday, November 23, 2026, 40% done"))
    }

    @Test
    fun zeroProgressIsAnnounced() {
        show(progress = 0f)
        day.assert(hasContent("Monday, November 23, 2026, Progress: 0%"))
    }

    @Test
    fun progressIsClamped() {
        show(progress = 1.8f)
        day.assert(hasContent("Monday, November 23, 2026, Progress: 100%"))
    }

    @Test
    @Config(qualifiers = "uk")
    fun progressIsLocalized() {
        show(progress = 0.4f)
        val dateText = PlatformDateFormat.formatDate(date, DateFormattingStyle.Full)
        day.assert(hasContent("$dateText, Прогрес: 40%"))
    }

    @Test
    fun progressUpdatesTheDescription() {
        var values by mutableStateOf(mapOf(date to 0.2f))
        rule.setContent {
            WeekStripDay(
                day = CalendarDay(date, DayPosition.MonthDate),
                progress = rememberAnimatedDayValues(values),
                modifier = Modifier.width(52.dp).testTag("day"),
                today = farAway,
            )
        }
        day.assert(hasContent("Monday, November 23, 2026, Progress: 20%"))
        values = mapOf(date to 0.8f)
        rule.waitForIdle()
        day.assert(hasContent("Monday, November 23, 2026, Progress: 80%"))
    }

    @Test
    fun describeDayReceivesTheDefaultText() {
        show(progress = 0.4f, describeDay = { "${it.contentDescription}!" })
        day.assert(hasContent("Monday, November 23, 2026, Progress: 40%!"))
    }

    @Test
    fun selectedTodayIsAButtonWithBothStates() {
        show(today = date, selected = true)
        day
            .assertIsSelected()
            .assert(hasState("Selected, Today"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
    }

    @Test
    fun clickSelectsAndCallsBack() {
        var clicked: CalendarDay? = null
        show(onClick = { clicked = it })
        day.assertIsNotSelected().assertHasClickAction().performClick()
        day.assertIsSelected()
        rule.runOnIdle { assertEquals(date, clicked?.date) }
    }

    @Test
    fun dateDisabledBySelectionStateIsUnavailable() {
        show(disabled = DisabledDates { dates(date) })
        day.assertIsNotEnabled().assert(hasState("Unavailable"))
    }

    @Test
    fun disabledDayIsUnavailable() {
        var clicks = 0
        show(progress = 0.4f, enabled = false, onClick = { clicks++ })
        day
            .assertIsNotEnabled()
            .assert(hasContent("Monday, November 23, 2026, Progress: 40%"))
            .assert(hasState("Unavailable"))
            .performClick()
        rule.runOnIdle { assertEquals(0, clicks) }
    }
}
