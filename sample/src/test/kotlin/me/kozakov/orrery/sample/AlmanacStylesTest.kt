package me.kozakov.orrery.sample

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.datetime.LocalDate
import me.kozakov.orrery.compose.rememberCalendarSelectionState
import me.kozakov.orrery.core.CalendarDay
import me.kozakov.orrery.core.DayInfo
import me.kozakov.orrery.core.DayPosition
import me.kozakov.orrery.core.DisabledDates
import me.kozakov.orrery.core.Selection
import me.kozakov.orrery.core.SelectionMode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.max
import kotlin.math.min

@RunWith(AndroidJUnit4::class)
class AlmanacStylesTest {
    @get:Rule
    val rule = createComposeRule()

    private fun contrastRatio(
        foreground: Color,
        background: Color,
    ): Double {
        val l1 = foreground.luminance().toDouble()
        val l2 = background.luminance().toDouble()
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    @Test
    fun galaxyPalettesMeetWcagContrastThresholds() {
        val light = galaxyPaletteFor(darkTheme = false)
        val dark = galaxyPaletteFor(darkTheme = true)

        assertTrue(
            "Light Galaxy text contrast must be >= 4.5:1",
            contrastRatio(light.onSurface, light.surface) >= 4.5,
        )
        assertTrue(
            "Light Galaxy selected pill text contrast must be >= 4.5:1",
            contrastRatio(light.selectedContent, light.selectedContainer) >= 4.5,
        )
        light.planetColors.forEachIndexed { index, planet ->
            assertTrue(
                "Light Galaxy planet $index contrast must be >= 3.0:1",
                contrastRatio(planet, light.surface) >= 3.0,
            )
        }

        assertTrue(
            "Dark Galaxy text contrast must be >= 4.5:1",
            contrastRatio(dark.onSurface, dark.surface) >= 4.5,
        )
        assertTrue(
            "Dark Galaxy selected pill text contrast must be >= 4.5:1",
            contrastRatio(dark.selectedContent, dark.selectedContainer) >= 4.5,
        )
        dark.planetColors.forEachIndexed { index, planet ->
            assertTrue(
                "Dark Galaxy planet $index contrast must be >= 3.0:1",
                contrastRatio(planet, dark.surface) >= 3.0,
            )
        }
    }

    @Test
    fun almanacSwitchesBetweenGalaxyAndFullScreenAndCollapsesGalaxy() {
        rule.setContent {
            MaterialTheme {
                Surface {
                    AlmanacScreen()
                }
            }
        }

        rule.onNodeWithTag("theme_preset_galaxy").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("almanac_calendar").assertIsDisplayed()

        // Collapse Galaxy month view into week view and expand back.
        rule.onNodeWithTag("almanac_expand_collapse_chip").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("almanac_calendar").assertIsDisplayed()
        rule.onNodeWithTag("almanac_expand_collapse_chip").performClick()
        rule.waitForIdle()

        // Switch to Full-screen colourful style.
        rule.onNodeWithTag("theme_preset_fullscreen").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("almanac_fullscreen_calendar").assertIsDisplayed()
    }

    @Test
    fun galaxyDayCellExposesTalkBackSemantics() {
        val date = LocalDate(2026, 3, 18)
        val today = LocalDate(2026, 3, 15)
        val palette = galaxyPaletteFor(darkTheme = false)
        rule.setContent {
            MaterialTheme {
                Surface(color = palette.surface) {
                    val selection =
                        rememberCalendarSelectionState(
                            mode = SelectionMode.Single(),
                            initialSelection = Selection(single = date),
                        )
                    GalaxyDayCell(
                        day = CalendarDay(date, DayPosition.MonthDate),
                        today = today,
                        selection = selection,
                        info = DayInfo(label = "Spring Equinox", isHoliday = true),
                        palette = palette,
                        planets = palette.planetColors,
                        decorators = emptyList(),
                    )
                }
            }
        }

        val node = rule.onNode(hasContentDescription("Spring Equinox", substring = true))
        node.assertIsDisplayed()
        node.assertIsSelected()
        node.assertIsEnabled()
        node.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        node.assert(hasContentDescription("3 markers", substring = true))
    }

    @Test
    fun fullScreenDayCellExposesTalkBackSemanticsAndDisabledState() {
        val selectedDate = LocalDate(2026, 3, 18)
        val disabledDate = LocalDate(2026, 3, 20)
        val today = LocalDate(2026, 3, 15)
        rule.setContent {
            MaterialTheme {
                Surface {
                    val selection =
                        rememberCalendarSelectionState(
                            mode = SelectionMode.Single(),
                            initialSelection = Selection(single = selectedDate),
                            disabled = DisabledDates { dates(disabledDate) },
                        )
                    Box(Modifier.size(64.dp, 88.dp)) {
                        FullScreenColorfulDayCell(
                            day = CalendarDay(selectedDate, DayPosition.MonthDate),
                            today = today,
                            selection = selection,
                            info = DayInfo(label = "Vernal", isHoliday = true),
                            schemeColors = listOf(Color(0xFF2E7D32), Color(0xFFE65100)),
                        )
                    }
                    Box(Modifier.size(64.dp, 88.dp)) {
                        FullScreenColorfulDayCell(
                            day = CalendarDay(disabledDate, DayPosition.MonthDate),
                            today = today,
                            selection = selection,
                            info = DayInfo(label = "Blocked"),
                            schemeColors = listOf(Color(0xFF1565C0)),
                        )
                    }
                }
            }
        }

        val selectedNode = rule.onNode(hasContentDescription("Vernal", substring = true))
        selectedNode.assertIsDisplayed()
        selectedNode.assertIsSelected()
        selectedNode.assertIsEnabled()
        selectedNode.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        selectedNode.assert(hasContentDescription("2 markers", substring = true))
        selectedNode.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Selected, Holiday"))

        val disabledNode = rule.onNode(hasContentDescription("Blocked", substring = true))
        disabledNode.assertIsNotEnabled()
        disabledNode.assert(hasContentDescription("1 marker", substring = true))
        disabledNode.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Unavailable"))
    }
}
