package me.kozakov.orrery.compose

import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Screen reader, keyboard focus and back of [YearMonthTransitionHost] (#142). */
@OptIn(ExperimentalOrreryApi::class)
@RunWith(AndroidJUnit4::class)
class YearMonthTransitionA11yTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var state: YearMonthTransitionState
    private lateinit var scope: CoroutineScope
    private lateinit var inputModeManager: InputModeManager
    private lateinit var yearState: YearCalendarState

    private fun host(
        policy: ReducedMotionPolicy = ReducedMotionPolicy.Never,
        years: IntRange = 2026..2026,
    ) {
        rule.setContent {
            inputModeManager = LocalInputModeManager.current
            state = rememberYearMonthTransitionState(initialMonth = July2026)
            scope = rememberCoroutineScope()
            yearState = rememberYearCalendarState(years.first, years.last, firstVisibleYear = 2026)
            TestTransitionHost(
                state,
                reducedMotionPolicy = policy,
                modifier = Modifier.fillMaxSize(),
                yearState = yearState,
            )
        }
    }

    private val hidden = SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility)
    private val inHiddenLayer = hasAnyAncestor(hidden)

    private fun paneTitle(title: String) = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)

    /** The focusable, clickable wrapper of [month]'s mini-month cell. */
    private fun cell(month: String): SemanticsNodeInteraction =
        rule.onNode(hasClickAction() and hasAnyDescendant(hasTestTag("m-$month")), useUnmergedTree = true)

    /** The month layer: the only node with a pane title while a month is open. */
    private fun monthLayer(): SemanticsNodeInteraction =
        rule.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle) and
                hasAnyDescendant(hasTestTag("month-2026-03")),
        )

    @OptIn(ExperimentalComposeUiApi::class)
    private fun keyboardMode() {
        rule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
    }

    private fun SemanticsNodeInteraction.press(key: Key) {
        performKeyInput { pressKey(key) }
        rule.waitForIdle()
    }

    @Test
    fun openingHidesTheYearAndTitlesTheMonth() {
        host()
        rule.onNodeWithTag("m-2026-03", useUnmergedTree = true).performClick()
        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(500)
        assertTrue("mid-open: ${state.progress}", state.progress > 0f && state.progress < 1f)
        // Mid-zoom both layers are on screen; only the month is visible to accessibility.
        rule.onNodeWithTag("m-2026-03", useUnmergedTree = true).assert(inHiddenLayer)
        rule.onNodeWithTag("month-2026-03", useUnmergedTree = true).assert(!inHiddenLayer)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        monthLayer().assert(paneTitle("Showing March 2026"))
    }

    @Test
    fun closingHidesTheMonthAndTitlesTheYear() {
        host()
        rule.onNodeWithTag("m-2026-03", useUnmergedTree = true).performClick()
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        scope.launch { state.closeMonth() }
        rule.mainClock.advanceTimeBy(500)
        assertTrue("mid-close: ${state.progress}", state.progress > 0f && state.progress < 1f)
        rule.onNodeWithTag("month-2026-03", useUnmergedTree = true).assert(inHiddenLayer)
        rule.onNodeWithTag("m-2026-03", useUnmergedTree = true).assert(!inHiddenLayer)
        rule
            .onNodeWithTag("m-2026-03", useUnmergedTree = true)
            .assert(hasAnyAncestor(paneTitle("Showing year 2026")))
        rule.mainClock.autoAdvance = true
    }

    @Test
    fun yearIsNotTitledBeforeAMonthWasOpened() {
        host()
        rule
            .onNodeWithTag("m-2026-03", useUnmergedTree = true)
            .assert(!hasAnyAncestor(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle)))
    }

    private fun keyboardRoundTrip() {
        keyboardMode()
        cell("2026-03").requestFocus()
        rule.waitForIdle()
        cell("2026-03").assertIsFocused().press(Key.Enter)
        assertEquals(YearMonthLevel.Month, state.level)
        monthLayer().assertIsFocused().press(Key.Escape)
        assertEquals(YearMonthLevel.Year, state.level)
        assertEquals(0f, state.progress)
        cell("2026-03").assertIsFocused()
    }

    @Test
    fun keyboardFocusFollowsTheZoomAndEscapeCloses() {
        host()
        keyboardRoundTrip()
    }

    @Test
    fun reducedMotionMovesFocusTheSameWay() {
        host(ReducedMotionPolicy.Always)
        keyboardRoundTrip()
        cell("2026-03").assert(!inHiddenLayer)
    }

    @Test
    fun escapeAtTheYearDoesNothing() {
        host()
        keyboardMode()
        cell("2026-03").requestFocus()
        rule.waitForIdle()
        cell("2026-03").press(Key.Escape)
        assertEquals(YearMonthLevel.Year, state.level)
        cell("2026-03").assertIsFocused()
    }

    /** Opens March 2026 from its focused cell with the keyboard. */
    private fun openMarchWithTheKeyboard() {
        keyboardMode()
        cell("2026-03").requestFocus()
        rule.waitForIdle()
        cell("2026-03").assertIsFocused().press(Key.Enter)
        assertEquals(YearMonthLevel.Month, state.level)
        monthLayer().assertIsFocused()
    }

    @Test
    fun closeIntoAnotherYearScrollsToItAndFocusesTheCell() {
        host(years = 2025..2027)
        openMarchWithTheKeyboard()
        // The month view paged on into the next year.
        val target = YearMonth(2027, 3)
        scope.launch { state.closeMonth(target) }
        rule.waitForIdle()
        assertEquals(YearMonthLevel.Year, state.level)
        assertEquals(2027, yearState.firstVisibleYear)
        cell("2027-03").assertIsFocused()
    }

    @Test
    fun closeAfterTheYearScrolledAwayFocusesTheCell() {
        host(years = 2025..2027)
        openMarchWithTheKeyboard()
        // The hidden year overview scrolls away from the open month's year.
        scope.launch { yearState.scrollToYear(2025) }
        rule.waitForIdle()
        assertEquals(2025, yearState.firstVisibleYear)
        monthLayer().press(Key.Escape)
        assertEquals(YearMonthLevel.Year, state.level)
        assertEquals(2026, yearState.firstVisibleYear)
        cell("2026-03").assertIsFocused()
    }

    @Test
    fun cellsLeavingTheCompositionDropTheirFocusRequesters() {
        val focus = YearMonthTransitionFocus()
        rule.setContent {
            yearState = rememberYearCalendarState(startYear = 2020, endYear = 2030, firstVisibleYear = 2020)
            scope = rememberCoroutineScope()
            YearCalendarPages(
                state = yearState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = true,
                columns = 3,
                onMonthClick = {},
                cellFocus = { focus.cell(it) },
                monthContent = { CalendarDefaults.MiniMonth(it) },
            )
        }
        rule.runOnIdle { assertTrue(focus.cellMonths.toString(), YearMonth(2020, 3) in focus.cellMonths) }
        for (year in 2021..2030) {
            rule.runOnIdle { scope.launch { yearState.scrollToYear(year) } }
            rule.waitForIdle()
        }
        rule.runOnIdle {
            val years = focus.cellMonths.map { it.year }.toSet()
            assertTrue("composed: $years", YearMonth(2030, 3) in focus.cellMonths)
            // Only the shown page and at most a neighbour or two are composed.
            assertTrue("composed: $years", years.all { it >= 2028 })
        }
    }

    @Test
    fun escapeHeldWhileTheMonthClosesAnotherWayClosesNothingLater() {
        host()
        openMarchWithTheKeyboard()
        monthLayer().performKeyInput { keyDown(Key.Escape) }
        rule.waitForIdle()
        // System back closes the month while Escape is still held.
        rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        assertEquals(YearMonthLevel.Year, state.level)
        cell("2026-03").assertIsFocused()
        // Reopened before the key-up: a stale press must not close it again.
        scope.launch { state.openMonth(March2026) }
        rule.waitForIdle()
        assertEquals(YearMonthLevel.Month, state.level)
        monthLayer().assertIsFocused().performKeyInput { keyUp(Key.Escape) }
        rule.waitForIdle()
        assertEquals(YearMonthLevel.Month, state.level)
        assertEquals(1f, state.progress)
    }

    @Test
    fun systemBackAtTheYearIsNotIntercepted() {
        var outerBacks = 0
        rule.runOnUiThread {
            rule.activity.onBackPressedDispatcher.addCallback(
                object : OnBackPressedCallback(true) {
                    override fun handleOnBackPressed() {
                        outerBacks++
                    }
                },
            )
        }
        host()
        val back = { rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() } }
        back()
        assertEquals("at the year before any month", 1, outerBacks)
        rule.onNodeWithTag("m-2026-03", useUnmergedTree = true).performClick()
        rule.waitForIdle()
        back()
        rule.waitForIdle()
        assertEquals(YearMonthLevel.Year, state.level)
        assertEquals("the host took the back of the open month", 1, outerBacks)
        back()
        rule.waitForIdle()
        assertEquals("back at the year after a close", 2, outerBacks)
        assertEquals(YearMonthLevel.Year, state.level)
    }

    @Test
    fun systemBackClosesAnOpenMonth() {
        host()
        rule.onNodeWithTag("m-2026-03", useUnmergedTree = true).performClick()
        rule.waitForIdle()
        assertEquals(YearMonthLevel.Month, state.level)
        rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        assertEquals(YearMonthLevel.Year, state.level)
        assertEquals(0f, state.progress)
        assertFalse(rule.activity.isFinishing)
    }
}
