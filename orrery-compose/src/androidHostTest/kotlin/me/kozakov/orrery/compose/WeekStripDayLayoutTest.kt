package me.kozakov.orrery.compose

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import me.kozakov.orrery.core.SelectionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.hypot

/** Ring sizes, narrow columns, selection modes and keyboard movement of a [WeekStripDay] strip. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = NARROW_WINDOW_QUALIFIERS)
class WeekStripDayLayoutTest {
    @get:Rule val rule = createComposeRule()

    private lateinit var inputModeManager: InputModeManager

    /** The week of November 30 to December 6 has one- and two-digit days. */
    private val monday = LocalDate(2026, 11, 30)
    private val week = List(7) { monday.plus(DatePeriod(days = it)) }

    private fun showStrip(
        fontScale: Float = 1f,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        mode: SelectionMode = SelectionMode.Single(),
    ) {
        rule.setContent {
            inputModeManager = LocalInputModeManager.current
            CompositionLocalProvider(
                LocalLayoutDirection provides layoutDirection,
                LocalDensity provides Density(LocalDensity.current.density, fontScale),
            ) {
                MaterialTheme {
                    val selection = rememberCalendarSelectionState(mode = mode)
                    WeekCalendar(
                        state = rememberWeekCalendarState(firstVisibleDate = monday, firstDayOfWeek = DayOfWeek.MONDAY),
                        // The margins of a card.
                        modifier = Modifier.padding(horizontal = 16.dp),
                        weekHeader = null,
                    ) { day ->
                        WeekStripDay(
                            day = day,
                            progress = { 0.5f },
                            modifier = Modifier.testTag("day-${day.date}"),
                            selectionState = selection,
                            today = LocalDate(2026, 1, 1),
                            animateSelection = false,
                            hapticsEnabled = false,
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    private fun cell(date: LocalDate) = rule.onNodeWithTag("day-$date")

    private fun number(date: LocalDate): SemanticsNode =
        rule.onNodeWithText(date.day.toString(), useUnmergedTree = true).fetchSemanticsNode()

    private fun ringSize(date: LocalDate): Int = checkNotNull(number(date).layoutInfo.parentInfo).width

    private fun numberScale(date: LocalDate): Float = number(date).run { boundsInRoot.width / layoutInfo.width }

    private fun assertRingsMatchAndFit() {
        // Columns differ by at most the pixel left over when the row is divided by seven.
        val sizes = week.map(::ringSize)
        assertTrue("Rings differ: $sizes", sizes.max() - sizes.min() <= 1)
        week.forEach { date ->
            val bounds = number(date).boundsInRoot
            val cellBounds = cell(date).fetchSemanticsNode().boundsInRoot
            assertTrue("Ring of $date is wider than its cell", ringSize(date) <= cellBounds.width)
            // The thinnest strokes are half of the default 4 dp.
            val inner = ringSize(date) - with(rule.density) { 4.dp.toPx() }
            val diagonal = hypot(bounds.width, bounds.height / 2f)
            assertTrue("Number of $date ($diagonal px) overlaps its ring ($inner px)", diagonal <= inner + 0.5f)
        }
    }

    @Test
    fun narrowColumnsKeepFullSizeDigitsAtTheDefaultFontSize() {
        showStrip()
        assertRingsMatchAndFit()
        week.forEach { assertEquals(1f, numberScale(it), 0.01f) }
    }

    @Test
    fun narrowColumnsShrinkDigitsAlikeAtALargeFontSize() {
        showStrip(fontScale = 2f)
        assertRingsMatchAndFit()
        val scales = week.map(::numberScale)
        assertEquals(scales.min(), scales.max(), 0.03f)
        assertTrue("Digits shrink too much: $scales", scales.min() * 2f >= 1.3f)
    }

    @Test
    @Config(qualifiers = "w411dp-h800dp-xhdpi")
    fun ringsMatchInAWideWindow() {
        showStrip(fontScale = 1.5f)
        assertRingsMatchAndFit()
    }

    private fun placedLabels(name: String): Int =
        rule
            .onAllNodesWithText(name, useUnmergedTree = true)
            .fetchSemanticsNodes()
            .count { it.layoutInfo.isPlaced }

    @Test
    fun shortWeekdayNamesShowWhenTheyFit() {
        showStrip()
        assertEquals(1, placedLabels("Mon"))
        assertEquals(0, placedLabels("M"))
    }

    @Test
    fun theWholeWeekShowsOneLetterNamesWhenAShortNameDoesNotFit() {
        showStrip(fontScale = 2f)
        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { assertEquals(it, 0, placedLabels(it)) }
        mapOf("M" to 1, "T" to 2, "W" to 1, "F" to 1, "S" to 2).forEach { (name, count) ->
            assertEquals(name, count, placedLabels(name))
        }
    }

    private fun SemanticsNodeInteraction.assertStateContains(state: String) {
        val actual = fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription).orEmpty()
        assertTrue("Expected '$state' in '$actual'", state in actual)
    }

    @Test
    fun rangeSelectsItsEndpointsAndTheDaysBetween() {
        showStrip(mode = SelectionMode.Range())
        cell(week[1]).performClick()
        cell(week[4]).performClick()
        listOf("Range start", "In range", "In range", "Range end").forEachIndexed { index, state ->
            cell(week[index + 1]).assertStateContains(state)
        }
        cell(week[0]).assertIsNotSelected()
        cell(week[5]).assertIsNotSelected()
    }

    @Test
    fun multipleSelectionTogglesSingleDays() {
        showStrip(mode = SelectionMode.Multi())
        cell(week[0]).performClick()
        cell(week[2]).performClick()
        cell(week[3]).performClick()
        cell(week[2]).performClick()
        listOf(0, 3).forEach { cell(week[it]).assertIsSelected() }
        listOf(1, 2, 4, 5, 6).forEach { cell(week[it]).assertIsNotSelected() }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    private fun pressOn(
        date: LocalDate,
        key: Key,
    ) {
        rule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        cell(date).requestFocus()
        cell(date).performKeyInput { pressKey(key) }
        rule.waitForIdle()
    }

    @Test
    fun arrowKeysMoveBetweenCells() {
        showStrip()
        pressOn(week[2], Key.DirectionRight)
        cell(week[3]).assertIsFocused()
        pressOn(week[2], Key.DirectionLeft)
        cell(week[1]).assertIsFocused()
    }

    @Test
    fun arrowKeysFollowTheScreenInRtl() {
        showStrip(layoutDirection = LayoutDirection.Rtl)
        pressOn(week[2], Key.DirectionRight)
        cell(week[1]).assertIsFocused()
        pressOn(week[2], Key.DirectionLeft)
        cell(week[3]).assertIsFocused()
    }

    @Test
    fun defaultTrackStandsOutOnEverySurface() {
        val tracks = mutableMapOf<ColorScheme, WeekStripDayColors>()
        val schemes = listOf(lightColorScheme(), darkColorScheme())
        rule.setContent {
            schemes.forEach { scheme ->
                MaterialTheme(colorScheme = scheme) { tracks[scheme] = CalendarDefaults.weekStripDayColors() }
            }
        }
        rule.waitForIdle()
        schemes.forEach { scheme ->
            val colors = tracks.getValue(scheme)
            with(scheme) {
                listOf(
                    surface,
                    surfaceContainerLowest,
                    surfaceContainerLow,
                    surfaceContainer,
                    surfaceContainerHigh,
                    surfaceContainerHighest,
                    colors.selectedContainerColor,
                )
            }.forEach { background ->
                val contrast = contrast(colors.trackColor.compositeOver(background), background)
                assertTrue("Track contrast is $contrast on $background", contrast >= 1.5f)
            }
        }
    }

    private fun contrast(
        a: Color,
        b: Color,
    ): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }
}
