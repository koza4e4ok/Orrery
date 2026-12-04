package me.kozakov.orrery.compose

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.core.DayInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The month grid in a 320 dp window at large font scales (#178): the weekday header stays on
 * one line, falling back to narrow names for the whole row, and a day label that cannot show
 * three characters and an ellipsis is hidden while the day's description still says it.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = NARROW_WINDOW_QUALIFIERS)
class NarrowFontMonthGridSnapshotTest {
    @get:Rule val rule = createComposeRule()

    private val monday = DayOfWeek.MONDAY
    private val weekdays = DayOfWeek.entries

    private val labels =
        mapOf(
            LocalDate(2026, 10, 9) to DayInfo(label = "Pay day", colorArgb = 0xFF1E88E5),
            LocalDate(2026, 10, 14) to DayInfo(label = "Defenders Day", isHoliday = true),
            LocalDate(2026, 10, 22) to DayInfo(label = "初一"),
        )

    private val markDots =
        listOf(DayDecorators.eventDots { date -> if (date in labels) listOf(Color(0xFF1E88E5)) else emptyList() })

    private fun content() {
        rule.setContent {
            MaterialTheme {
                Surface {
                    HorizontalCalendar(
                        state =
                            rememberCalendarState(
                                startMonth = YearMonth(2026, 10),
                                endMonth = YearMonth(2026, 10),
                                firstVisibleMonth = YearMonth(2026, 10),
                                firstDayOfWeek = monday,
                            ),
                        dayContent = { day ->
                            DefaultDay(
                                day = day,
                                today = LocalDate(2026, 10, 28),
                                info = labels[day.date],
                                animateSelection = false,
                                // The mark's dot stays when its label is hidden.
                                decorators = markDots,
                            )
                        },
                    )
                }
            }
        }
    }

    private fun lineCount(text: String): Int {
        val results = mutableListOf<TextLayoutResult>()
        rule
            .onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single().lineCount
    }

    private fun assertLabelHidden(label: String) {
        val nodes = rule.onAllNodesWithText(label, useUnmergedTree = true)
        for (index in nodes.fetchSemanticsNodes().indices) {
            nodes[index].assertIsNotDisplayed()
        }
        // TalkBack still hears the label: it is part of the day's description.
        rule.onNode(hasContentDescription(label, substring = true)).assertExists()
    }

    @Test
    @Config(fontScale = 2f)
    fun headerNarrowAndLabelHiddenAt200() {
        content()
        rule.onRoot().captureRoboImage()
    }

    @Test
    @Config(fontScale = 1.3f)
    fun labelShownAt130() {
        content()
        rule.onRoot().captureRoboImage()
    }

    @Test
    @Config(fontScale = 2f)
    fun headerUsesNarrowNamesOnOneLineAndKeepsFullNamesAt200() {
        content()
        for (day in weekdays) {
            val full = PlatformDateFormat.weekdayFullName(day)
            val header = rule.onNodeWithContentDescription(full, useUnmergedTree = true)
            header.assert(hasText(PlatformDateFormat.weekdayName(day, narrow = true)))
            val results = mutableListOf<TextLayoutResult>()
            header.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
            assertEquals("$full header lines", 1, results.single().lineCount)
        }
        for (day in weekdays) {
            assertTrue(
                "short name of $day still shown",
                rule
                    .onAllNodesWithText(PlatformDateFormat.weekdayName(day, narrow = false), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isEmpty(),
            )
        }
    }

    @Test
    @Config(fontScale = 2f)
    fun labelsThatCannotShowThreeCharactersAreHiddenButAnnouncedAt200() {
        content()
        assertLabelHidden("Pay day")
        assertLabelHidden("Defenders Day")
        assertLabelHidden("初一")
    }

    @Test
    @Config(fontScale = 1.3f)
    fun labelsAndShortHeaderNamesAreShownAt130() {
        content()
        rule.onNodeWithText("Pay day", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Defenders Day", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("初一", useUnmergedTree = true).assertIsDisplayed()
        rule.onNode(hasContentDescription("Pay day", substring = true)).assertExists()
        for (day in weekdays) {
            val short = PlatformDateFormat.weekdayName(day, narrow = false)
            rule.onNodeWithText(short, useUnmergedTree = true).assertIsDisplayed()
            assertEquals("$short header lines", 1, lineCount(short))
        }
    }
}
