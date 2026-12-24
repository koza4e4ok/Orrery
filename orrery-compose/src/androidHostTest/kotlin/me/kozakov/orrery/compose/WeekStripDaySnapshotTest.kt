package me.kozakov.orrery.compose

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import me.kozakov.orrery.core.Selection
import me.kozakov.orrery.core.SelectionMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Golden images of a week strip: Monday selected, Wednesday today, Sunday unavailable. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class WeekStripDaySnapshotTest {
    @get:Rule val rule = createComposeRule()

    private lateinit var inputModeManager: InputModeManager

    private val monday = LocalDate(2026, 11, 23)
    private val progress =
        mapOf(
            monday to 0.2f,
            LocalDate(2026, 11, 24) to 1f,
            LocalDate(2026, 11, 25) to 0.65f,
            LocalDate(2026, 11, 26) to 0f,
            LocalDate(2026, 11, 29) to 0.5f,
        )

    private fun showStrip(
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        fontScale: Float = 1f,
        colors: @Composable () -> WeekStripDayColors = { CalendarDefaults.weekStripDayColors() },
    ) {
        rule.setContent {
            MaterialTheme(
                colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
            ) {
                inputModeManager = LocalInputModeManager.current
                CompositionLocalProvider(
                    LocalLayoutDirection provides layoutDirection,
                    LocalDensity provides Density(LocalDensity.current.density, fontScale),
                ) {
                    Surface { Strip(colors()) }
                }
            }
        }
    }

    @Suppress("TestFunctionName")
    @Composable
    private fun Strip(colors: WeekStripDayColors) {
        val selection =
            rememberCalendarSelectionState(
                mode = SelectionMode.Single(),
                initialSelection = Selection(single = monday),
            )
        WeekCalendar(
            state = rememberWeekCalendarState(firstVisibleDate = monday, firstDayOfWeek = DayOfWeek.MONDAY),
            weekHeader = null,
            dayContent = { day ->
                WeekStripDay(
                    day = day,
                    modifier = Modifier.testTag("day-${day.date}"),
                    selectionState = selection,
                    today = LocalDate(2026, 11, 25),
                    colors = colors,
                    enabled = day.date.dayOfWeek != DayOfWeek.SUNDAY,
                    animateSelection = false,
                    progress = { date -> progress[date] },
                )
            },
        )
    }

    @Test
    fun light() {
        showStrip()
        rule.onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = "+night")
    fun dark() {
        showStrip()
        rule.onRoot().captureRoboImage()
    }

    @Test
    fun rtl() {
        showStrip(layoutDirection = LayoutDirection.Rtl)
        rule.onRoot().captureRoboImage()
    }

    @Test
    fun largeFont() {
        showStrip(fontScale = 2f)
        rule.onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = "+uk")
    fun ukrainian() {
        showStrip()
        rule.onRoot().captureRoboImage()
    }

    @Test
    fun customColors() {
        showStrip {
            CalendarDefaults.weekStripDayColors(
                selectedContainerColor = Color.White,
                selectedBorderColor = Color(0xFF1F3557),
                progressColor = Color(0xFFC8681E),
                trackColor = Color(0xFFE8E9EE),
            )
        }
        rule.onRoot().captureRoboImage()
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun focused() {
        showStrip()
        rule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        rule.onNodeWithTag("day-2026-11-24").requestFocus()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage()
    }
}
