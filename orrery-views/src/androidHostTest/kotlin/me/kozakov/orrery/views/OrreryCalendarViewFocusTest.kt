package me.kozakov.orrery.views

import android.os.SystemClock
import android.view.InputEvent
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.datetime.LocalDate
import me.kozakov.orrery.core.Selection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * D-pad moves focus into the grid and out again, Tab into it, and the forward and backward
 * focus order leads out of it: the view is no focus trap. With the header shown, Up from the
 * first row reaches its buttons, and the calendar's own keys (edge paging, PageUp/PageDown,
 * Shift+arrows) still work.
 *
 * Keys go through ViewRootImpl, as on a device. The Tab key itself is only checked entering the
 * grid: moving out with it is on the device checklist of #141 (see [tabOrderLeadsOutOfTheView]).
 */
@RunWith(AndroidJUnit4::class)
class OrreryCalendarViewFocusTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var above: Button
    private lateinit var below: Button
    private lateinit var view: OrreryCalendarView

    private fun show(
        withBelow: Boolean = true,
        month: Int = 7,
        configure: OrreryCalendarView.() -> Unit = {},
    ) {
        rule.runOnUiThread {
            val activity = rule.activity
            above = Button(activity).apply { text = "Above" }
            below = Button(activity).apply { text = "Below" }
            view = OrreryCalendarView(activity)
            view.firstDayOfWeek = OrreryFirstDayOfWeek.Monday
            // A whole year, so the grid could page on at both edges of July.
            view.setDateRange(LocalDate(2026, 1, 1), LocalDate(2026, 12, 31))
            view.showHeader = false
            view.configure()
            view.scrollToMonth(2026, month)
            listOf(above, below).forEach { it.isFocusableInTouchMode = true }
            activity.setContentView(
                LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(above)
                    addView(view)
                    if (withBelow) addView(below)
                },
            )
        }
        rule.waitForIdle()
    }

    private fun day(iso: String) = rule.onNodeWithTag(OrreryCalendarView.DAY_TAG_PREFIX + iso)

    private fun focusDay(iso: String) {
        day(iso).requestFocus()
        rule.waitForIdle()
        day(iso).assertIsFocused()
    }

    private fun press(
        keyCode: Int,
        metaState: Int = 0,
    ) {
        rule.runOnUiThread {
            val root = rule.activity.window.decorView
            val time = SystemClock.uptimeMillis()
            val down = KeyEvent(time, time, KeyEvent.ACTION_DOWN, keyCode, 0, metaState)
            val up = KeyEvent(time, time, KeyEvent.ACTION_UP, keyCode, 0, metaState)
            val dispatch = viewRootDispatch(root)
            dispatch(down)
            dispatch(up)
        }
        rule.waitForIdle()
    }

    // ViewRootImpl is hidden API, reachable on the host JVM: it runs the platform's own focus
    // navigation for a key the views leave unhandled, as on a device. Without it these tests
    // would prove nothing, so a missing method fails the test instead of falling back.
    private fun viewRootDispatch(root: View): (KeyEvent) -> Unit {
        val viewRoot =
            checkNotNull(View::class.java.getMethod("getViewRootImpl").invoke(root)) {
                "the decor view has no ViewRootImpl: the activity window is not attached"
            }
        val dispatch = viewRoot.javaClass.getMethod(DISPATCH, InputEvent::class.java)
        return { event -> dispatch.invoke(viewRoot, event) }
    }

    private fun pressUntil(
        keyCode: Int,
        target: View,
        metaState: Int = 0,
    ) {
        val trail = mutableListOf<String>()
        repeat(MAX_PRESSES) {
            if (target.isFocused) return
            press(keyCode, metaState)
            trail += focusName()
        }
        assertTrue("focus never reached $target: $trail", target.isFocused)
    }

    /** What has focus, for failure messages: a button's text, a day's date or the view. */
    private fun focusName(): String {
        val focused = rule.activity.currentFocus ?: return "nothing focused"
        if (focused is Button) return "button \"${focused.text}\""
        if (!view.hasFocus()) return focused.javaClass.simpleName
        val focusedNode = runCatching { rule.onNode(isFocused()).fetchSemanticsNode() }.getOrNull()
        val tag = focusedNode?.config?.getOrNull(SemanticsProperties.TestTag)
        val description = focusedNode?.config?.getOrNull(SemanticsProperties.ContentDescription)
        return when {
            tag != null -> tag.removePrefix(OrreryCalendarView.DAY_TAG_PREFIX)
            description != null -> "view: " + description.joinToString()
            else -> "view, no focused node"
        }
    }

    /** The focusable view inside [view] that hosts its composition (Compose's AndroidComposeView). */
    private fun composeHost(): View {
        fun find(v: View): View? =
            when {
                v.javaClass.simpleName == "AndroidComposeView" -> v
                v is ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it)) }
                else -> null
            }
        return checkNotNull(find(view)) { "no AndroidComposeView in the calendar view" }
    }

    /** The focused node is in the calendar but not one of its days, e.g. a header button. */
    private fun assertHeaderFocused() {
        val node = rule.onNode(isFocused()).fetchSemanticsNode()
        val tag = node.config.getOrNull(SemanticsProperties.TestTag)
        assertFalse("a day has focus: $tag", tag?.startsWith(OrreryCalendarView.DAY_TAG_PREFIX) == true)
        rule.runOnIdle { assertTrue(view.hasFocus()) }
    }

    @Test
    fun dpadDownEntersTheGrid() {
        show()
        rule.runOnUiThread { above.requestFocus() }
        rule.waitForIdle()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        rule.runOnIdle { assertTrue(view.hasFocus()) }
    }

    @Test
    fun dpadDownLeavesTheLastRow() {
        show()
        focusDay("2026-07-30")
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        rule.runOnIdle {
            assertTrue(below.isFocused)
            assertEquals(7, view.visibleMonth)
        }
    }

    @Test
    fun dpadUpLeavesTheFirstRow() {
        show()
        focusDay("2026-07-02")
        press(KeyEvent.KEYCODE_DPAD_UP)
        rule.runOnIdle {
            assertTrue(above.isFocused)
            assertEquals(7, view.visibleMonth)
        }
    }

    @Test
    fun dpadDownInsideTheGridMovesAWeek() {
        show()
        focusDay("2026-07-08")
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        day("2026-07-15").assertIsFocused()
    }

    @Test
    fun dpadDownWalksThroughTheGridAndOut() {
        show()
        rule.runOnUiThread { above.requestFocus() }
        rule.waitForIdle()
        pressUntil(KeyEvent.KEYCODE_DPAD_DOWN, below)
    }

    @Test
    fun tabEntersTheGrid() {
        show()
        rule.runOnUiThread { above.requestFocus() }
        rule.waitForIdle()
        press(KeyEvent.KEYCODE_TAB)
        rule.runOnIdle { assertTrue(view.hasFocus()) }
    }

    /**
     * The forward focus order from the calendar's last focusable day leads to the view after it,
     * the backward order from its first day to the view before it: the platform's focus search
     * from inside the view does not stay in it. This is what Tab and Shift+Tab use once Compose
     * has no next day to move to. The search starts at the view hosting the composition: under
     * Robolectric a day focused through semantics leaves the window without a focused view, and
     * the Tab key itself left focus nowhere, so pressing Tab out of the grid is checked on a
     * device instead (PR #177, "Device checklist").
     */
    @Test
    fun tabOrderLeadsOutOfTheView() {
        show()
        focusDay("2026-07-31")
        rule.runOnUiThread {
            val next = composeHost().focusSearch(View.FOCUS_FORWARD)
            assertSame(below, next)
            assertTrue(below.requestFocus(View.FOCUS_FORWARD))
        }
        rule.runOnIdle { assertTrue(below.isFocused) }
    }

    @Test
    fun backwardFocusOrderLeadsOutOfTheView() {
        show()
        focusDay("2026-07-01")
        rule.runOnUiThread {
            val previous = composeHost().focusSearch(View.FOCUS_BACKWARD)
            assertSame(above, previous)
            assertTrue(above.requestFocus(View.FOCUS_BACKWARD))
        }
        rule.runOnIdle { assertTrue(above.isFocused) }
    }

    @Test
    fun dpadUpFromTheFirstRowReachesTheHeader() {
        show { showHeader = true }
        focusDay("2026-07-01")
        press(KeyEvent.KEYCODE_DPAD_UP)
        assertHeaderFocused()
        rule.runOnIdle { assertEquals(7, view.visibleMonth) }
    }

    @Test
    fun dpadUpWalksThroughTheHeaderAndOut() {
        show { showHeader = true }
        focusDay("2026-07-15")
        pressUntil(KeyEvent.KEYCODE_DPAD_UP, above)
        rule.runOnIdle { assertEquals(7, view.visibleMonth) }
    }

    @Test
    fun dpadLeftAtTheStartOfARowMovesToThePreviousRow() {
        show { showHeader = true }
        // Monday, the first column.
        focusDay("2026-07-13")
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        day("2026-07-12").assertIsFocused()
    }

    @Test
    fun dpadRightAtTheEndOfARowMovesToTheNextRow() {
        show { showHeader = true }
        // Sunday, the last column.
        focusDay("2026-07-19")
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        day("2026-07-20").assertIsFocused()
    }

    @Test
    fun dpadLeftAndRightPageAtTheEdgesOfTheGrid() {
        // June 1 2026 is a Monday, the first cell of June's grid; May 31 a Sunday, the last of May's.
        show(month = 6) { showHeader = true }
        focusDay("2026-06-01")
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        day("2026-05-31").assertIsFocused()
        rule.runOnIdle { assertEquals(5, view.visibleMonth) }
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        day("2026-06-01").assertIsFocused()
        rule.runOnIdle { assertEquals(6, view.visibleMonth) }
    }

    @Test
    fun pageDownAndPageUpPageByMonth() {
        show { showHeader = true }
        focusDay("2026-07-08")
        press(KeyEvent.KEYCODE_PAGE_DOWN)
        day("2026-08-08").assertIsFocused()
        rule.runOnIdle { assertEquals(8, view.visibleMonth) }
        press(KeyEvent.KEYCODE_PAGE_UP)
        press(KeyEvent.KEYCODE_PAGE_UP)
        day("2026-06-08").assertIsFocused()
        rule.runOnIdle { assertEquals(6, view.visibleMonth) }
    }

    @Test
    fun shiftDownOnTheLastRowExtendsTheRangeIntoTheNextMonth() {
        show {
            showHeader = true
            selectionMode = OrrerySelectionMode.Range
        }
        focusDay("2026-07-30")
        press(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON)
        day("2026-08-06").assertIsFocused()
        rule.runOnIdle {
            val extended = Selection(rangeStart = LocalDate(2026, 7, 30), rangeEnd = LocalDate(2026, 8, 6))
            assertEquals(extended, view.selection)
            assertEquals(8, view.visibleMonth)
            assertFalse(below.isFocused)
        }
    }

    @Test
    fun dpadDownOnTheLastRowPagesWithNothingBelow() {
        show(withBelow = false) { showHeader = true }
        focusDay("2026-07-30")
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        day("2026-08-06").assertIsFocused()
        rule.runOnIdle { assertEquals(8, view.visibleMonth) }
    }

    @Test
    fun dpadUpAndDownMoveAWeekBetweenMarkedDays() {
        show {
            showHeader = true
            marks =
                listOf(
                    DayMark(LocalDate(2026, 7, 8), MARK_RED, "Pay day"),
                    DayMark(LocalDate(2026, 7, 15), MARK_RED),
                    DayMark(LocalDate(2026, 7, 22), MARK_RED, "Trip"),
                )
        }
        focusDay("2026-07-08")
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        day("2026-07-15").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        day("2026-07-22").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_UP)
        day("2026-07-08").assertIsFocused()
        rule.runOnIdle { assertEquals(7, view.visibleMonth) }
    }

    private companion object {
        // Every cell of six rows and a few more.
        const val MAX_PRESSES = 60
        const val DISPATCH = "dispatchInputEvent"
        const val MARK_RED = 0xFFC62828.toInt()
    }
}
