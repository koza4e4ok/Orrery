@file:OptIn(ExperimentalOrreryApi::class)

package me.kozakov.orrery.compose

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.datetime.LocalDate
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.core.DateInputPattern
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Each image shows the outlined field above the filled one, at [content]'s field width. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class DateRangeFieldSnapshotTest {
    @get:Rule val rule = createComposeRule()

    private fun content(
        width: Dp = WIDE,
        start: LocalDate? = LocalDate(2026, 3, 14),
        end: LocalDate? = LocalDate(2026, 3, 20),
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
    ) {
        rule.setContent {
            MaterialTheme(
                colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                    Surface(Modifier.testTag(ROOT)) {
                        val state =
                            rememberOrreryDateRangeFieldState(
                                initialStartDate = start,
                                initialEndDate = end,
                                pattern = DateInputPattern.Us,
                            )
                        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            val today = LocalDate(2026, 3, 1)
                            OrreryOutlinedDateRangeField(state, Modifier.width(width), today = today)
                            OrreryDateRangeField(state, Modifier.width(width), today = today)
                        }
                    }
                }
            }
        }
        rule.onNodeWithTag(ROOT).captureRoboImage()
    }

    @Test
    fun sideBySideLight() = content()

    @Test
    @Config(qualifiers = "+night")
    fun sideBySideDark() = content()

    @Test
    fun sideBySideError() = content(start = LocalDate(2026, 3, 20), end = LocalDate(2026, 3, 14))

    @Test
    fun sideBySideRtl() = content(layoutDirection = LayoutDirection.Rtl)

    @Test
    @Config(qualifiers = "+uk")
    fun sideBySideUkrainianEmpty() = content(start = null, end = null)

    @Test
    fun stackedNarrow() = content(width = NARROW)

    @Test
    fun stackedNarrowError() = content(width = NARROW, start = LocalDate(2026, 3, 20), end = LocalDate(2026, 3, 14))

    @Test
    @Config(fontScale = 2f)
    fun stackedNarrowLargeFont() = content(width = NARROW)

    @Test
    @Config(fontScale = 2f)
    fun stackedNarrowLargeFontError() =
        content(width = NARROW, start = LocalDate(2026, 3, 20), end = LocalDate(2026, 3, 14))

    @Test
    fun stackedNarrowRtl() = content(width = NARROW, layoutDirection = LayoutDirection.Rtl)

    private companion object {
        const val ROOT = "root"

        /** The narrowest width that puts the ends side by side. */
        val WIDE = 360.dp

        /** A 320 dp screen with 8 dp margins. */
        val NARROW = 304.dp
    }
}
