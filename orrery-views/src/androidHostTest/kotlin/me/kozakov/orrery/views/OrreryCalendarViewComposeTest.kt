package me.kozakov.orrery.views

import android.util.Log
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import me.kozakov.orrery.compose.currentYearMonth
import me.kozakov.orrery.core.Selection
import me.kozakov.orrery.core.SelectionEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog

/** The view hosted in a real Activity: taps, listeners and programmatic changes reach Compose. */
@RunWith(AndroidJUnit4::class)
class OrreryCalendarViewComposeTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var view: OrreryCalendarView

    private fun show(configure: OrreryCalendarView.() -> Unit) {
        rule.runOnUiThread {
            view = OrreryCalendarView(rule.activity)
            view.firstDayOfWeek = OrreryFirstDayOfWeek.Monday
            // One month only, so every day tag is unique on screen.
            view.setDateRange(LocalDate(2026, 7, 1), LocalDate(2026, 7, 31))
            view.configure()
            rule.activity.setContentView(view)
        }
        rule.waitForIdle()
    }

    private fun day(iso: String) = rule.onNodeWithTag(OrreryCalendarView.DAY_TAG_PREFIX + iso)

    private fun todayButton() = rule.onNode(hasText("Today") and hasClickAction())

    /** Shows a range of three years around today, then pages to the same month a year earlier. */
    private fun showAwayFromToday(configure: OrreryCalendarView.() -> Unit = {}) {
        val today = currentYearMonth()
        show {
            setDateRange(LocalDate(today.year - 1, 1, 1), LocalDate(today.year + 1, 12, 31))
            configure()
        }
        // The view read the real clock: skip rather than fail if the month just rolled over.
        assumeTrue(currentYearMonth() == today)
        rule.runOnUiThread { view.scrollToMonth(today.year - 1, today.month.number) }
        rule.waitForIdle()
        assertEquals(today.year - 1, view.visibleYear)
    }

    @Test
    fun tapSelectsTheDayAndNotifies() {
        val changes = mutableListOf<Selection>()
        show { onSelectionChangedListener = OrreryCalendarView.OnSelectionChangedListener { _, s -> changes += s } }
        day("2026-07-08").performClick()
        rule.waitForIdle()
        assertEquals(Selection(single = LocalDate(2026, 7, 8)), view.selection)
        assertEquals(listOf(Selection(single = LocalDate(2026, 7, 8))), changes)
    }

    @Test
    fun twoTapsSelectARange() {
        show { selectionMode = OrrerySelectionMode.Range }
        day("2026-07-08").performClick()
        day("2026-07-12").performClick()
        rule.waitForIdle()
        assertEquals(LocalDate(2026, 7, 8)..LocalDate(2026, 7, 12), view.selection.range)
    }

    @Test
    fun weekModeSelectsTheWholeWeek() {
        show { selectionMode = OrrerySelectionMode.Week }
        day("2026-07-08").performClick()
        rule.waitForIdle()
        assertEquals(LocalDate(2026, 7, 6)..LocalDate(2026, 7, 12), view.selection.range)
    }

    @Test
    fun rejectedTapIsReported() {
        val rejections = mutableListOf<SelectionEvent>()
        show {
            selectionMode = OrrerySelectionMode.Range
            maxRangeDays = 3
            onSelectionRejectedListener = OrreryCalendarView.OnSelectionRejectedListener { _, e -> rejections += e }
        }
        day("2026-07-08").performClick()
        day("2026-07-20").performClick()
        rule.waitForIdle()
        assertTrue(rejections.toString(), rejections.any { it is SelectionEvent.RangeTooLong })
    }

    @Test
    fun programmaticSelectionIsShown() {
        show { }
        rule.runOnUiThread { view.selection = Selection(single = LocalDate(2026, 7, 15)) }
        rule.waitForIdle()
        day("2026-07-15").assertIsSelected()
    }

    @Test
    fun changingTheModeAfterLayoutKeepsWorking() {
        show { }
        day("2026-07-08").performClick()
        rule.runOnUiThread { view.selectionMode = OrrerySelectionMode.Multi }
        rule.waitForIdle()
        assertEquals(Selection.Empty, view.selection)
        day("2026-07-08").performClick()
        day("2026-07-10").performClick()
        rule.waitForIdle()
        assertEquals(setOf(LocalDate(2026, 7, 8), LocalDate(2026, 7, 10)), view.selection.multi)
    }

    @Test
    fun aTapBeforeTheModeChangeIsComposedIsDropped() {
        show { }
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { view.selectionMode = OrrerySelectionMode.Multi }
        // No frame yet: the single-mode composition still handles this tap. Its single
        // selection must not reach the view, which is in multi mode now. performClick would
        // advance the clock between down and up and so recompose first; the semantics
        // action fires the old cell's onClick without a frame.
        day("2026-07-08").performSemanticsAction(SemanticsActions.OnClick)
        rule.runOnIdle { assertEquals(Selection.Empty, view.selection) }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(Selection.Empty, view.selection)
        day("2026-07-08").performClick()
        rule.waitForIdle()
        assertEquals(setOf(LocalDate(2026, 7, 8)), view.selection.multi)
    }

    @Test
    fun changingTheDateRangeAfterLayoutMovesTheBounds() {
        show { }
        rule.runOnUiThread { view.setDateRange(LocalDate(2026, 7, 10), LocalDate(2026, 7, 31)) }
        rule.waitForIdle()
        day("2026-07-08").performClick()
        rule.waitForIdle()
        assertEquals(Selection.Empty, view.selection)
        day("2026-07-12").performClick()
        rule.waitForIdle()
        assertEquals(Selection(single = LocalDate(2026, 7, 12)), view.selection)

        rule.runOnUiThread { view.setDateRange(LocalDate(2026, 7, 1), LocalDate(2026, 7, 31)) }
        rule.waitForIdle()
        day("2026-07-08").performClick()
        rule.waitForIdle()
        assertEquals(Selection(single = LocalDate(2026, 7, 8)), view.selection)
    }

    @Test
    fun changingMaxRangeDaysAfterLayoutAppliesToTaps() {
        val rejections = mutableListOf<SelectionEvent>()
        show {
            selectionMode = OrrerySelectionMode.Range
            onSelectionRejectedListener = OrreryCalendarView.OnSelectionRejectedListener { _, e -> rejections += e }
        }
        rule.runOnUiThread { view.maxRangeDays = 3 }
        rule.waitForIdle()
        day("2026-07-08").performClick()
        day("2026-07-20").performClick()
        rule.waitForIdle()
        assertTrue(rejections.toString(), rejections.any { it is SelectionEvent.RangeTooLong })
        assertNull(view.selection.range)

        rule.runOnUiThread {
            view.maxRangeDays = null
            view.clearSelection()
        }
        rule.waitForIdle()
        day("2026-07-08").performClick()
        day("2026-07-20").performClick()
        rule.waitForIdle()
        assertEquals(LocalDate(2026, 7, 8)..LocalDate(2026, 7, 20), view.selection.range)
    }

    @Test
    fun changingMinRangeDaysAfterLayoutAppliesToTaps() {
        val rejections = mutableListOf<SelectionEvent>()
        show {
            selectionMode = OrrerySelectionMode.Range
            onSelectionRejectedListener = OrreryCalendarView.OnSelectionRejectedListener { _, e -> rejections += e }
        }
        rule.runOnUiThread { view.minRangeDays = 5 }
        rule.waitForIdle()
        day("2026-07-08").performClick()
        day("2026-07-10").performClick()
        rule.waitForIdle()
        assertTrue(rejections.toString(), rejections.any { it is SelectionEvent.RangeTooShort })
        assertNull(view.selection.range)
        // The start is kept, so a long enough end completes the range.
        day("2026-07-12").performClick()
        rule.waitForIdle()
        assertEquals(LocalDate(2026, 7, 8)..LocalDate(2026, 7, 12), view.selection.range)
    }

    @Test
    fun missingIdWarningIsLoggedOncePerView() {
        ShadowLog.clear()
        show { }
        rule.runOnUiThread {
            val parent = view.parent as ViewGroup
            parent.removeView(view)
            parent.addView(view)
        }
        rule.waitForIdle()
        val warnings = ShadowLog.getLogsForTag("OrreryCalendarView").filter { it.type == Log.WARN }
        assertEquals(warnings.toString(), 1, warnings.size)
    }

    @Test
    @Config(qualifiers = "en")
    fun todayButtonScrollsBackToTheCurrentMonth() {
        val today = currentYearMonth()
        show { setDateRange(LocalDate(today.year - 1, 1, 1), LocalDate(today.year + 1, 12, 31)) }
        assumeTrue(currentYearMonth() == today)
        // The view opens on the current month, where the button has nothing to do.
        todayButton().assertDoesNotExist()

        rule.runOnUiThread { view.scrollToMonth(today.year - 1, today.month.number) }
        rule.waitForIdle()
        todayButton().assertIsDisplayed()
        todayButton().performClick()
        rule.waitForIdle()
        assertEquals(today.year, view.visibleYear)
        assertEquals(today.month.number, view.visibleMonth)
        todayButton().assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en")
    fun todayButtonIsHiddenWhenTurnedOff() {
        showAwayFromToday { showTodayButton = false }
        todayButton().assertDoesNotExist()
        rule.runOnUiThread { view.showTodayButton = true }
        rule.waitForIdle()
        todayButton().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en")
    fun todayButtonIsHiddenWithoutTheHeader() {
        showAwayFromToday { showHeader = false }
        todayButton().assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en")
    fun todayButtonIsHiddenWhenTodayIsOutsideTheRange() {
        // A one-month range two years back, so today can never be inside it.
        val today = currentYearMonth()
        show { setDateRange(LocalDate(today.year - 2, 1, 1), LocalDate(today.year - 2, 1, 31)) }
        assumeTrue(currentYearMonth() == today)
        todayButton().assertDoesNotExist()
    }

    @Test
    fun scrollToMonthMovesAndNotifies() {
        val months = mutableListOf<Pair<Int, Int>>()
        show {
            setDateRange(LocalDate(2026, 1, 1), LocalDate(2026, 12, 31))
            onMonthChangedListener = OrreryCalendarView.OnMonthChangedListener { _, y, m -> months += y to m }
        }
        rule.runOnUiThread { view.scrollToMonth(2026, 3) }
        rule.waitForIdle()
        assertEquals(2026, view.visibleYear)
        assertEquals(3, view.visibleMonth)
        assertEquals(2026 to 3, months.last())
    }
}
