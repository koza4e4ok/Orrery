package me.kozakov.orrery.views

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OrreryCalendarViewMarksTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var view: OrreryCalendarView

    private fun show(configure: OrreryCalendarView.() -> Unit) {
        rule.runOnUiThread {
            view = OrreryCalendarView(rule.activity)
            view.setDateRange(LocalDate(2026, 7, 1), LocalDate(2026, 7, 31))
            view.configure()
            rule.activity.setContentView(view)
        }
        rule.waitForIdle()
    }

    private fun day(iso: String) = rule.onNodeWithTag(OrreryCalendarView.DAY_TAG_PREFIX + iso)

    private fun description(iso: String): String =
        day(iso)
            .fetchSemanticsNode()
            .config
            .getOrElse(SemanticsProperties.ContentDescription) { emptyList() }
            .joinToString()

    @Test
    fun labelIsShownAndAnnounced() {
        show { marks = listOf(DayMark(LocalDate(2026, 7, 10), RED, "Pay day")) }
        rule.onNodeWithText("Pay day", useUnmergedTree = true).assertExists()
        day("2026-07-10").assert(hasContentDescription("Pay day", substring = true))
    }

    @Test
    fun marksAddToTheAnnouncement() {
        show { }
        val plain = description("2026-07-10")
        rule.runOnUiThread { view.marks = listOf(DayMark(LocalDate(2026, 7, 10), RED)) }
        rule.waitForIdle()
        assertNotEquals(plain, description("2026-07-10"))
    }

    @Test
    fun compactHidesTheLabel() {
        show {
            density = OrreryDensity.Compact
            marks = listOf(DayMark(LocalDate(2026, 7, 10), RED, "Pay day"))
        }
        rule.onNodeWithText("Pay day", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun clearMarksRemovesThem() {
        show { marks = listOf(DayMark(LocalDate(2026, 7, 10), RED, "Pay day")) }
        rule.runOnUiThread { view.clearMarks() }
        rule.waitForIdle()
        rule.onNodeWithText("Pay day", useUnmergedTree = true).assertDoesNotExist()
        assertEquals(emptyList<DayMark>(), view.marks)
    }

    @Test
    fun marksAreCopied() {
        val list = mutableListOf(DayMark(LocalDate(2026, 7, 10), RED))
        show { marks = list }
        list.clear()
        assertEquals(1, view.marks.size)
    }

    @Test
    fun marksCannotBeChangedThroughTheGetter() {
        show { marks = listOf(DayMark(LocalDate(2026, 7, 10), RED)) }
        @Suppress("UNCHECKED_CAST")
        val mutable = view.marks as MutableList<DayMark>
        assertThrows(UnsupportedOperationException::class.java) { mutable.clear() }
        assertEquals(1, view.marks.size)
    }

    @Test
    fun nullMarkIsRejected() {
        show { }
        // Possible from Java, whose List<DayMark> may hold null.
        @Suppress("UNCHECKED_CAST")
        val withNull = listOf(DayMark(LocalDate(2026, 7, 10), RED), null) as List<DayMark>
        val error = assertThrows(IllegalArgumentException::class.java) { view.marks = withNull }
        assertTrue(error.message, error.message.orEmpty().contains("marks[1] is null"))
        assertEquals(emptyList<DayMark>(), view.marks)
    }

    @Test
    fun javaConstructorRejectsAnInvalidDate() {
        assertThrows(IllegalArgumentException::class.java) { DayMark(2026, 2, 30, RED) }
        assertThrows(IllegalArgumentException::class.java) { DayMark(2026, 13, 1, RED) }
    }

    private companion object {
        const val RED = 0xFFC62828.toInt()
    }
}
