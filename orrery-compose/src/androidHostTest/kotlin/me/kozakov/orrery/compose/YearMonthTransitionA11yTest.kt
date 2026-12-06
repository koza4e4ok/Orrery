package me.kozakov.orrery.compose

import androidx.activity.ComponentActivity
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

    private fun host(policy: ReducedMotionPolicy = ReducedMotionPolicy.Never) {
        rule.setContent {
            inputModeManager = LocalInputModeManager.current
            state = rememberYearMonthTransitionState(initialMonth = July2026)
            scope = rememberCoroutineScope()
            TestTransitionHost(state, policy, Modifier.fillMaxSize())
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
