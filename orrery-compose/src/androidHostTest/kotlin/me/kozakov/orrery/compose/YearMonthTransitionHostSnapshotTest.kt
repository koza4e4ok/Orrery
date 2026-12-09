package me.kozakov.orrery.compose

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Mid-frames of the year-to-month zoom into a month (July 2026 by default), under a linear 1 s spec. */
@OptIn(ExperimentalOrreryApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class YearMonthTransitionHostSnapshotTest {
    @get:Rule val rule = createComposeRule()

    private lateinit var state: YearMonthTransitionState
    private lateinit var scope: CoroutineScope

    private fun frame(
        atMillis: Long,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        month: YearMonth = July2026,
    ) {
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                MaterialTheme(colorScheme = lightColorScheme()) {
                    Surface {
                        scope = rememberCoroutineScope()
                        state = rememberYearMonthTransitionState(initialMonth = month)
                        TestTransitionHost(state)
                    }
                }
            }
        }
        rule.mainClock.autoAdvance = false
        scope.launch { state.openMonth(month) }
        rule.mainClock.advanceTimeBy(atMillis)
        rule.onRoot().captureRoboImage()
    }

    @Test
    fun quarter() = frame(atMillis = 250)

    @Test
    fun half() = frame(atMillis = 500)

    @Test
    fun threeQuarters() = frame(atMillis = 750)

    @Test
    fun halfRtl() = frame(atMillis = 500, layoutDirection = LayoutDirection.Rtl)

    // Two columns at 2x font push July below the fold; March stays on screen.
    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.Pixel5, fontScale = 2f)
    fun halfFontScale2() = frame(atMillis = 500, month = March2026)
}
