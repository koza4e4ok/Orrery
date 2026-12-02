package me.kozakov.orrery.views

import android.os.SystemClock
import android.view.InputEvent
import android.view.KeyEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** D-pad and Tab move focus into the grid and out again: the view is no focus trap. */
@RunWith(AndroidJUnit4::class)
class OrreryCalendarViewFocusTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var above: Button
    private lateinit var below: Button
    private lateinit var view: OrreryCalendarView

    private fun show(configure: OrreryCalendarView.() -> Unit = {}) {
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
            view.scrollToMonth(2026, 7)
            listOf(above, below).forEach { it.isFocusableInTouchMode = true }
            activity.setContentView(
                LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(above)
                    addView(view)
                    addView(below)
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
            val viewRoot = viewRootDispatch(root)
            if (viewRoot != null) {
                viewRoot(down)
                viewRoot(up)
            } else {
                if (!root.dispatchKeyEvent(down)) navigate(root, keyCode, metaState)
                root.dispatchKeyEvent(up)
            }
        }
        rule.waitForIdle()
    }

    // ViewRootImpl is hidden API, reachable on the host JVM: it runs the platform's own focus
    // navigation for a key the views leave unhandled, as on a device.
    private fun viewRootDispatch(root: View): ((KeyEvent) -> Unit)? {
        val viewRoot = runCatching { View::class.java.getMethod("getViewRootImpl").invoke(root) }.getOrNull()
        val dispatch =
            viewRoot?.let { runCatching { it.javaClass.getMethod(DISPATCH, InputEvent::class.java) }.getOrNull() }
                ?: return null
        return { event -> dispatch.invoke(viewRoot, event) }
    }

    // Without ViewRootImpl: the focused view's focusSearch in the key's direction.
    private fun navigate(
        root: View,
        keyCode: Int,
        metaState: Int,
    ) {
        val direction =
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> View.FOCUS_UP
                KeyEvent.KEYCODE_DPAD_DOWN -> View.FOCUS_DOWN
                KeyEvent.KEYCODE_DPAD_LEFT -> View.FOCUS_LEFT
                KeyEvent.KEYCODE_DPAD_RIGHT -> View.FOCUS_RIGHT
                KeyEvent.KEYCODE_TAB ->
                    if (KeyEvent.metaStateHasModifiers(metaState, KeyEvent.META_SHIFT_ON)) {
                        View.FOCUS_BACKWARD
                    } else {
                        View.FOCUS_FORWARD
                    }
                else -> return
            }
        root.findFocus()?.focusSearch(direction)?.requestFocus(direction)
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

    private fun focusName(): String {
        val focused = rule.activity.currentFocus ?: return "none"
        if (focused !== view) return focused.javaClass.simpleName + (focused as? Button)?.text
        val day = (1..31).map { "2026-07-%02d".format(it) }.firstOrNull { iso -> isFocused(day(iso)) }
        return day ?: "view"
    }

    private fun isFocused(node: SemanticsNodeInteraction): Boolean =
        runCatching { node.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Focused) == true }
            .getOrDefault(false)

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
    fun tabLeavesTheGrid() {
        show()
        focusDay("2026-07-08")
        pressUntil(KeyEvent.KEYCODE_TAB, below)
    }

    @Test
    fun shiftTabLeavesTheGridBackwards() {
        show()
        focusDay("2026-07-08")
        pressUntil(KeyEvent.KEYCODE_TAB, above, KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON)
    }

    @Test
    fun tabEntersTheGrid() {
        show()
        rule.runOnUiThread { above.requestFocus() }
        rule.waitForIdle()
        press(KeyEvent.KEYCODE_TAB)
        rule.runOnIdle { assertTrue(view.hasFocus()) }
    }

    private companion object {
        // Every cell of six rows and a few more.
        const val MAX_PRESSES = 60
        const val DISPATCH = "dispatchInputEvent"
    }
}
