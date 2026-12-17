@file:OptIn(ExperimentalOrreryApi::class, ExperimentalTestApi::class)

package me.kozakov.orrery.compose

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.core.DateInputPattern
import me.kozakov.orrery.core.MonthInputPattern
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class DateFieldSnapshotTest {
    @get:Rule val rule = createComposeRule()

    private fun content(
        date: LocalDate? = LocalDate(2026, 3, 14),
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
    ) {
        rule.setContent {
            MaterialTheme(
                colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                    Surface(Modifier.testTag(ROOT)) {
                        Column(Modifier.padding(16.dp)) {
                            OrreryOutlinedDateField(
                                state = rememberOrreryDateFieldState(initialDate = date, pattern = DateInputPattern.Us),
                                modifier = Modifier.testTag(DATE),
                                today = LocalDate(2026, 3, 1),
                            )
                            OrreryMonthField(
                                state =
                                    rememberOrreryMonthFieldState(
                                        initialMonth = YearMonth(2026, 3),
                                        pattern = MonthInputPattern.MmYyyy,
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }

    private fun capture() = rule.onNodeWithTag(ROOT).captureRoboImage()

    @Test
    fun dateFieldsLight() {
        content()
        capture()
    }

    @Test
    @Config(qualifiers = "+night")
    fun dateFieldsDark() {
        content()
        capture()
    }

    @Test
    fun dateFieldError() {
        content(date = null)
        rule.onNodeWithTag(DATE).performTextReplacement("0231")
        rule.onNodeWithTag(DATE).performKeyInput { pressKey(Key.Enter) }
        capture()
    }

    @Test
    fun dateFieldsRtl() {
        content(layoutDirection = LayoutDirection.Rtl)
        capture()
    }

    @Test
    @Config(fontScale = 2f)
    fun dateFieldsLargeFont() {
        content()
        capture()
    }

    private companion object {
        const val ROOT = "root"
        const val DATE = "date"
    }
}
