package me.kozakov.orrery.views

import android.content.Context
import android.content.pm.ApplicationInfo.FLAG_SUPPORTS_RTL
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.datetime.LocalDate
import me.kozakov.orrery.core.Selection
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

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

    private fun capture(
        vararg attrs: Pair<Int, String>,
        rtlSupport: Boolean = false,
    ) {
        rule.runOnUiThread {
            // Apps opt in with android:supportsRtl; the test manifest has no such flag, and the
            // activity's own views resolved LTR before it was set, so the view does not inherit.
            if (rtlSupport) rule.activity.applicationInfo.apply { flags = flags or FLAG_SUPPORTS_RTL }
            val context = ContextThemeWrapper(rule.activity, android.R.style.Theme_DeviceDefault_DayNight)
            val builder = Robolectric.buildAttributeSet()
            (BASE_ATTRS + attrs).forEach { (id, value) -> builder.addAttribute(id, value) }
            val view = OrreryCalendarView(context, builder.build())
            view.setBackgroundColor(context.backgroundColor())
            if (rtlSupport) view.layoutDirection = View.LAYOUT_DIRECTION_LOCALE
            view.selection = Selection(rangeStart = LocalDate(2026, 7, 8), rangeEnd = LocalDate(2026, 7, 14))
            view.marks =
                listOf(
                    DayMark(LocalDate(2026, 7, 3), RED, "Pay day"),
                    DayMark(LocalDate(2026, 7, 22), BLUE),
                    DayMark(LocalDate(2026, 7, 22), RED),
                )
            rule.activity.setContentView(view)
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage()
    }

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

    @Test
    @Config(qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    fun narrowFontScale20() = capture()

    @Test
    @Config(qualifiers = "+ar-rEG-ldrtl")
    fun rtl() = capture(rtlSupport = true)

    private fun Context.backgroundColor(): Int {
        val value = TypedValue()
        theme.resolveAttribute(android.R.attr.colorBackground, value, true)
        return value.data
    }

    private companion object {
        const val RED = 0xFFC62828.toInt()
        const val BLUE = 0xFF1565C0.toInt()

        val BASE_ATTRS =
            listOf(
                R.attr.orrerySelectionMode to "range",
                R.attr.orreryFirstDayOfWeek to "monday",
                R.attr.orreryMinDate to "2026-07-01",
                R.attr.orreryMaxDate to "2026-07-31",
            )
    }
}
