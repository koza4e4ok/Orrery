package me.kozakov.orrery.views

import android.content.Context
import android.content.pm.ApplicationInfo.FLAG_SUPPORTS_RTL
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.datetime.LocalDate
import me.kozakov.orrery.core.Selection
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
 * Golden images of the view built from XML attributes, as a layout inflates it, in a DayNight
 * theme. July 2026 only, so the real clock never shows a today indicator or the Today button.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class OrreryCalendarViewSnapshotTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun show(
        vararg attrs: Pair<Int, String>,
        rtlSupport: Boolean = false,
        mode: String = "range",
        selection: Selection = RANGE,
        marks: List<DayMark> = MARKS,
        themeOverlay: Int? = null,
    ) {
        rule.runOnUiThread {
            // Apps opt in with android:supportsRtl; the test manifest has no such flag, and the
            // activity's own views resolved LTR before it was set, so the view does not inherit.
            if (rtlSupport) rule.activity.applicationInfo.apply { flags = flags or FLAG_SUPPORTS_RTL }
            val dayNight = ContextThemeWrapper(rule.activity, android.R.style.Theme_DeviceDefault_DayNight)
            val context = themeOverlay?.let { ContextThemeWrapper(dayNight, it) } ?: dayNight
            val builder = Robolectric.buildAttributeSet()
            (BASE_ATTRS + (R.attr.orrerySelectionMode to mode) + attrs).forEach { (id, value) ->
                builder.addAttribute(id, value)
            }
            val view = OrreryCalendarView(context, builder.build())
            view.setBackgroundColor(context.backgroundColor())
            if (rtlSupport) view.layoutDirection = View.LAYOUT_DIRECTION_LOCALE
            view.selection = selection
            view.marks = marks
            rule.activity.setContentView(view)
        }
        rule.waitForIdle()
    }

    private fun capture(
        vararg attrs: Pair<Int, String>,
        rtlSupport: Boolean = false,
        mode: String = "range",
        selection: Selection = RANGE,
        marks: List<DayMark> = MARKS,
        themeOverlay: Int? = null,
    ) {
        show(
            *attrs,
            rtlSupport = rtlSupport,
            mode = mode,
            selection = selection,
            marks = marks,
            themeOverlay = themeOverlay,
        )
        rule.onRoot().captureRoboImage()
    }

    /** How many pixels of [day]'s cell have the colour [color], within rounding. */
    private fun pixelsOf(
        day: String,
        color: Color,
    ): Int {
        val pixels = rule.onNodeWithTag(OrreryCalendarView.DAY_TAG_PREFIX + day).captureToImage().toPixelMap()
        var count = 0
        for (x in 0 until pixels.width) {
            for (y in 0 until pixels.height) {
                if (pixels[x, y].isCloseTo(color)) count++
            }
        }
        return count
    }

    private fun Color.isCloseTo(other: Color): Boolean =
        abs(red - other.red) < CHANNEL_TOLERANCE &&
            abs(green - other.green) < CHANNEL_TOLERANCE &&
            abs(blue - other.blue) < CHANNEL_TOLERANCE

    @Test
    fun light() = capture()

    @Test
    @Config(qualifiers = "+night")
    fun dark() = capture()

    @Test
    fun compact() = capture(R.attr.orreryDensity to "compact")

    @Test
    fun borderedCard() = capture(R.attr.orreryStylePreset to "borderedCard")

    @Test
    @Config(fontScale = 2.0f)
    fun fontScale20() = capture()

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun narrow() = capture()

    /**
     * Known issue #178: at 320dp and 200% font the weekday names wrap and the "Pay day" label is
     * clipped to its first letter. The golden pins that rendering of orrery-compose's month grid
     * so its fix shows up as a diff here; re-record it then.
     */
    @Test
    @Config(qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    fun narrowFontScale20() = capture()

    @Test
    @Config(qualifiers = "+ar-rEG-ldrtl")
    fun rtl() = capture(rtlSupport = true)

    /** Marks on the range's start and inside it, drawn over the selection's fill. */
    @Test
    fun marksOnSelectedDays() =
        capture(
            marks =
                MARKS +
                    listOf(
                        DayMark(LocalDate(2026, 7, 8), RED, "Exam"),
                        DayMark(LocalDate(2026, 7, 10), BLUE),
                        DayMark(LocalDate(2026, 7, 14), BLUE, "Trip"),
                    ),
        )

    @Test
    fun singleSelection() =
        capture(
            mode = "single",
            selection = SINGLE,
            marks = MARKS + DayMark(LocalDate(2026, 7, 15), BLUE, "Exam"),
        )

    /** An app ThemeOverlay setting colorPrimary (found by name) colours the selection. */
    @Test
    fun themeOverlayPrimary() =
        capture(mode = "single", selection = SINGLE, themeOverlay = TestR.style.ThemeOverlay_OrreryTest_TealPrimary)

    @Test
    fun themeOverlayPrimaryFillsTheSelectedDay() {
        show(mode = "single", selection = SINGLE, themeOverlay = TestR.style.ThemeOverlay_OrreryTest_TealPrimary)
        val teal = pixelsOf("2026-07-15", TEAL)
        assertTrue("only $teal teal pixels on the selected day", teal > MIN_FILL_PIXELS)
        assertEquals(0, pixelsOf("2026-07-16", TEAL))
    }

    @Test
    fun withoutOverlayTheSelectedDayIsNotTeal() {
        show(mode = "single", selection = SINGLE)
        assertEquals(0, pixelsOf("2026-07-15", TEAL))
    }

    private fun Context.backgroundColor(): Int {
        val value = TypedValue()
        theme.resolveAttribute(android.R.attr.colorBackground, value, true)
        return value.data
    }

    private companion object {
        const val RED = 0xFFC62828.toInt()
        const val BLUE = 0xFF1565C0.toInt()

        // test-theme's @color/orrery_test_teal.
        val TEAL = Color(0xFF00796B)

        // About one step of an 8-bit channel.
        const val CHANNEL_TOLERANCE = 0.01f

        // A selected day's fill covers far more than this of its cell.
        const val MIN_FILL_PIXELS = 200

        val RANGE = Selection(rangeStart = LocalDate(2026, 7, 8), rangeEnd = LocalDate(2026, 7, 14))
        val SINGLE = Selection(single = LocalDate(2026, 7, 15))

        val MARKS =
            listOf(
                DayMark(LocalDate(2026, 7, 3), RED, "Pay day"),
                DayMark(LocalDate(2026, 7, 22), BLUE),
                DayMark(LocalDate(2026, 7, 22), RED),
            )

        val BASE_ATTRS =
            listOf(
                R.attr.orreryFirstDayOfWeek to "monday",
                R.attr.orreryMinDate to "2026-07-01",
                R.attr.orreryMaxDate to "2026-07-31",
            )
    }
}
