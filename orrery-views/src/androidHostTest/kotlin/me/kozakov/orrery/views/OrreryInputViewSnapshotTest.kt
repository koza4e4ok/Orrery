@file:OptIn(ExperimentalOrreryApi::class)

package me.kozakov.orrery.views

import android.content.Context
import android.content.pm.ApplicationInfo.FLAG_SUPPORTS_RTL
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import me.kozakov.orrery.views.testtheme.R as TestR

/**
 * Golden images of an outlined date field above a filled month field, built from XML attributes
 * as a layout inflates them, in a DayNight theme (#198). Fixed values, so the clock never shows.
 * Pinned to en-US (MM/dd/yyyy, English labels) except where a test sets its own locale.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rUS-" + RobolectricDeviceQualifiers.Pixel5)
class OrreryInputViewSnapshotTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun capture(
        rtlSupport: Boolean = false,
        themeOverlay: Int? = null,
        date: LocalDate = DATE,
        month: YearMonth = MONTH,
        focusDate: Boolean = false,
    ) {
        // Two ComposeViews means two Compose roots; capture the hosting layout instead.
        show(rtlSupport, themeOverlay, date, month, focusDate).captureRoboImage()
    }

    /** Shows the two fields and returns the layout that hosts them. */
    private fun show(
        rtlSupport: Boolean = false,
        themeOverlay: Int? = null,
        date: LocalDate = DATE,
        month: YearMonth = MONTH,
        focusDate: Boolean = false,
    ): View {
        lateinit var root: View
        rule.runOnUiThread {
            if (rtlSupport) rule.activity.applicationInfo.apply { flags = flags or FLAG_SUPPORTS_RTL }
            val dayNight = ContextThemeWrapper(rule.activity, android.R.style.Theme_DeviceDefault_DayNight)
            val context = themeOverlay?.let { ContextThemeWrapper(dayNight, it) } ?: dayNight
            val dateAttrs =
                Robolectric
                    .buildAttributeSet()
                    .addAttribute(R.attr.orreryLabel, "Departure")
                    .addAttribute(R.attr.orreryMinDate, "2026-01-01")
                    .addAttribute(R.attr.orreryMaxDate, "2026-12-31")
                    .build()
            val monthAttrs =
                Robolectric
                    .buildAttributeSet()
                    .addAttribute(R.attr.orreryPattern, "MM/yy")
                    .addAttribute(R.attr.orreryFieldStyle, "filled")
                    .addAttribute(R.attr.orreryMinMonth, "2026-01")
                    .build()
            val dateView = OrreryDateInputView(context, dateAttrs).apply { id = 1 }
            dateView.date = date
            val monthView = OrreryMonthInputView(context, monthAttrs).apply { id = 2 }
            monthView.month = month
            val layout = LinearLayout(context)
            layout.orientation = LinearLayout.VERTICAL
            layout.setBackgroundColor(context.backgroundColor())
            if (rtlSupport) layout.layoutDirection = View.LAYOUT_DIRECTION_LOCALE
            layout.addView(dateView)
            layout.addView(monthView)
            rule.activity.setContentView(layout)
            root = layout
        }
        rule.waitForIdle()
        if (focusDate) focusDateField()
        return root
    }

    /**
     * Focuses the date field and lets the focused outline and label finish their colour
     * animation (Material 3: 150 ms) while the cursor is still in its first visible phase.
     */
    private fun focusDateField() {
        // A frozen clock keeps the blinking cursor in the same phase on every run.
        rule.mainClock.autoAdvance = false
        rule.onAllNodes(hasSetTextAction())[0].performClick()
        rule.mainClock.advanceTimeBy(FOCUS_SETTLE_MS)
    }

    @Test
    fun light() = capture()

    @Test
    @Config(qualifiers = "+night")
    fun dark() = capture()

    /** Out-of-range values show the field errors. */
    @Test
    fun error() = capture(date = LocalDate(2027, 2, 1), month = YearMonth(2025, 12))

    @Test
    @Config(qualifiers = "+ar-rEG-ldrtl")
    fun rtl() = capture(rtlSupport = true)

    @Test
    @Config(fontScale = 2.0f)
    fun fontScale20() = capture()

    /**
     * An app ThemeOverlay setting colorPrimary (found by name) colours the focused field's
     * accents: the outline, the floating label and the cursor.
     */
    @Test
    fun themeOverlay() = capture(themeOverlay = TestR.style.ThemeOverlay_OrreryTest_TealPrimary, focusDate = true)

    /** Checks [themeOverlay] in pixels: the focused outline and label are teal, not only the cursor. */
    @Test
    fun themeOverlayPrimaryColoursTheFocusedOutlineAndLabel() {
        show(themeOverlay = TestR.style.ThemeOverlay_OrreryTest_TealPrimary, focusDate = true)
        val teal = tealPixelsOfTheDateField()
        assertTrue("only $teal teal pixels on the focused field", teal > MIN_ACCENT_PIXELS)
    }

    @Test
    fun withoutOverlayTheFocusedFieldIsNotTeal() {
        show(focusDate = true)
        assertEquals(0, tealPixelsOfTheDateField())
    }

    private fun tealPixelsOfTheDateField(): Int {
        val pixels = rule.onAllNodes(hasSetTextAction())[0].captureToImage().toPixelMap()
        var count = 0
        for (x in 0 until pixels.width) {
            for (y in 0 until pixels.height) {
                if (pixels[x, y].isCloseTo(TEAL)) count++
            }
        }
        return count
    }

    private fun Color.isCloseTo(other: Color): Boolean =
        abs(red - other.red) < CHANNEL_TOLERANCE &&
            abs(green - other.green) < CHANNEL_TOLERANCE &&
            abs(blue - other.blue) < CHANNEL_TOLERANCE

    private fun Context.backgroundColor(): Int {
        val value = TypedValue()
        theme.resolveAttribute(android.R.attr.colorBackground, value, true)
        return value.data
    }

    private companion object {
        val DATE = LocalDate(2026, 7, 8)
        val MONTH = YearMonth(2027, 3)

        // Past Material 3's 150 ms focus colour animation, inside the cursor's first 500 ms on-phase.
        const val FOCUS_SETTLE_MS = 200L

        // test-theme's @color/orrery_test_teal.
        val TEAL = Color(0xFF00796B)

        // About one step of an 8-bit channel.
        const val CHANNEL_TOLERANCE = 0.01f

        // At 440 dpi the 2 dp cursor alone is a few hundred pixels; the focused 2 dp outline
        // around the whole field is several thousand.
        const val MIN_ACCENT_PIXELS = 2_000
    }
}
