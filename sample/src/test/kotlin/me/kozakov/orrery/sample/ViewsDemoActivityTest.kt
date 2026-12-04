package me.kozakov.orrery.sample

import android.widget.RadioButton
import android.widget.TextView
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.datetime.LocalDate
import me.kozakov.orrery.core.Selection
import me.kozakov.orrery.views.OrreryCalendarView
import me.kozakov.orrery.views.OrrerySelectionMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The test tag of each day cell: OrreryCalendarView's internal `DAY_TAG_PREFIX`, followed by the ISO date. */
private const val DAY_TAG_PREFIX = "orrery-day-"

/** The Views (XML) screen: the inflated calendar shows, and its three listeners update the status line. */
@RunWith(AndroidJUnit4::class)
class ViewsDemoActivityTest {
    @get:Rule
    val rule = createAndroidComposeRule<ViewsDemoActivity>()

    private val calendar get() = rule.activity.findViewById<OrreryCalendarView>(R.id.calendar)

    private val status get() =
        rule.activity
            .findViewById<TextView>(R.id.status)
            .text
            .toString()

    private fun day(iso: String) = rule.onNodeWithTag(DAY_TAG_PREFIX + iso)

    /** Pages to July 2026, inside the layout's 2026-01-01..2027-12-31 bounds, whatever today is. */
    private fun showJuly2026() {
        rule.runOnUiThread { calendar.scrollToMonth(2026, 7) }
        rule.waitForIdle()
        assertEquals(2026, calendar.visibleYear)
        assertEquals(7, calendar.visibleMonth)
    }

    @Test
    fun xmlAttributesAreApplied() {
        assertEquals(OrrerySelectionMode.Range, calendar.selectionMode)
        assertEquals(LocalDate(2026, 1, 1), calendar.minDate)
        assertEquals(LocalDate(2027, 12, 31), calendar.maxDate)
        assertEquals(2, calendar.minRangeDays)
        assertEquals(14, calendar.maxRangeDays)
    }

    @Test
    fun monthChangeUpdatesTheStatus() {
        showJuly2026()
        assertEquals("Showing 2026-07", status)
    }

    @Test
    fun selectionChangesUpdateTheStatus() {
        showJuly2026()
        day("2026-07-08").performClick()
        rule.waitForIdle()
        assertEquals("Range from 2026-07-08, tap the last day", status)
        day("2026-07-12").performClick()
        rule.waitForIdle()
        assertEquals("Range 2026-07-08 to 2026-07-12", status)
        assertEquals(LocalDate(2026, 7, 8)..LocalDate(2026, 7, 12), calendar.selection.range)
    }

    @Test
    fun rejectedRangeUpdatesTheStatus() {
        showJuly2026()
        day("2026-07-08").performClick()
        rule.waitForIdle()
        // A one-day range is shorter than orreryMinRangeDays="2": rejected, the start stays.
        day("2026-07-08").performClick()
        rule.waitForIdle()
        assertEquals("Rejected 2026-07-08: shorter than 2 days", status)
        assertEquals(LocalDate(2026, 7, 8), calendar.selection.rangeStart)
    }

    @Test
    fun tooLongRangeRestartsAtTheTappedDay() {
        val rejected = mutableListOf<String>()
        rule.runOnUiThread {
            val shown = calendar.onSelectionRejectedListener
            calendar.onSelectionRejectedListener =
                OrreryCalendarView.OnSelectionRejectedListener { view, event ->
                    rejected += event.toString()
                    shown?.onSelectionRejected(view, event)
                }
        }
        showJuly2026()
        day("2026-07-01").performClick()
        rule.waitForIdle()
        day("2026-07-20").performClick()
        rule.waitForIdle()
        // Unlike CalendarView, a range longer than orreryMaxRangeDays restarts at the tapped day:
        // the rejection is reported first, then the new start.
        assertEquals(1, rejected.size)
        assertEquals("Range from 2026-07-20, tap the last day", status)
    }

    @Test
    fun modeSwitcherChangesTheSelectionMode() {
        rule.runOnUiThread { rule.activity.findViewById<RadioButton>(R.id.mode_single).isChecked = true }
        rule.waitForIdle()
        assertEquals(OrrerySelectionMode.Single, calendar.selectionMode)
        showJuly2026()
        day("2026-07-08").performClick()
        rule.waitForIdle()
        assertEquals(Selection(single = LocalDate(2026, 7, 8)), calendar.selection)
        assertEquals("Selected 2026-07-08", status)
    }
}
