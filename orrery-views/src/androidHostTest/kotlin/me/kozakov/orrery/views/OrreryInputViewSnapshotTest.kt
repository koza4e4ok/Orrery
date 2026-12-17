@file:OptIn(ExperimentalOrreryApi::class)

package me.kozakov.orrery.views

import android.content.Context
import android.content.pm.ApplicationInfo.FLAG_SUPPORTS_RTL
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import me.kozakov.orrery.views.testtheme.R as TestR

/**
 * Golden images of an outlined date field above a filled month field, built from XML attributes
 * as a layout inflates them, in a DayNight theme (#198). Fixed values, so the clock never shows.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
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
        if (focusDate) {
            // A frozen clock keeps the blinking cursor in the same phase on every run.
            rule.mainClock.autoAdvance = false
            rule.onAllNodes(hasSetTextAction())[0].performClick()
            rule.mainClock.advanceTimeBy(FRAME_MS)
        }
        // Two ComposeViews means two Compose roots; capture the hosting layout instead.
        root.captureRoboImage()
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
     * accents (the teal cursor).
     */
    @Test
    fun themeOverlay() = capture(themeOverlay = TestR.style.ThemeOverlay_OrreryTest_TealPrimary, focusDate = true)

    private fun Context.backgroundColor(): Int {
        val value = TypedValue()
        theme.resolveAttribute(android.R.attr.colorBackground, value, true)
        return value.data
    }

    private companion object {
        val DATE = LocalDate(2026, 7, 8)
        val MONTH = YearMonth(2027, 3)
        const val FRAME_MS = 16L
    }
}
