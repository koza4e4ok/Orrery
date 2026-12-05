package me.kozakov.orrery.compose

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalOrreryApi::class)
@RunWith(AndroidJUnit4::class)
class YearMonthTransitionHostTest {
    @get:Rule val rule = createComposeRule()

    private lateinit var state: YearMonthTransitionState
    private lateinit var scope: CoroutineScope

    private fun host(
        policy: ReducedMotionPolicy = ReducedMotionPolicy.Never,
        onYearCell: () -> Unit = {},
        onMonthLayer: () -> Unit = {},
    ) {
        rule.setContent {
            state = rememberYearMonthTransitionState(initialMonth = July2026)
            scope = rememberCoroutineScope()
            TestTransitionHost(state, policy, onYearCell, onMonthLayer)
        }
    }

    @Test
    fun tapZoomsIntoTheMonthAndBack() {
        host()
        rule.onNodeWithTag("m-2026-03", useUnmergedTree = true).performClick()
        rule.waitForIdle()
        assertEquals(YearMonthLevel.Month, state.level)
        assertEquals(1f, state.progress)
        rule.onNodeWithTag("month-2026-03").assertIsDisplayed()
        // The year layer stays composed but unplaced under the settled month.
        rule.onNodeWithTag("m-2026-03", useUnmergedTree = true).assertIsNotDisplayed()

        scope.launch { state.closeMonth() }
        rule.waitForIdle()
        assertEquals(0f, state.progress)
        rule.onNodeWithTag("month-2026-03").assertDoesNotExist()
        rule.onNodeWithTag("m-2026-03", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun neitherLayerRecomposesWhileProgressChanges() {
        var yearCells = 0
        var monthLayers = 0
        host(onYearCell = { yearCells++ }, onMonthLayer = { monthLayers++ })
        rule.mainClock.autoAdvance = false
        scope.launch { state.openMonth(March2026) }
        // Starts the transition: the month layer enters once.
        rule.mainClock.advanceTimeBy(100)
        val start = state.progress
        val yearAtStart = yearCells
        val monthAtStart = monthLayers
        repeat(30) { rule.mainClock.advanceTimeByFrame() }
        assertTrue("progress moved: $start -> ${state.progress}", state.progress > start && state.progress < 1f)
        assertEquals(yearAtStart, yearCells)
        assertEquals(monthAtStart, monthLayers)
    }

    @Test
    fun reducedMotionHasNoIntermediateFrames() {
        val frames = mutableListOf<Float>()
        rule.setContent {
            state = rememberYearMonthTransitionState(initialMonth = July2026)
            scope = rememberCoroutineScope()
            TestTransitionHost(state, ReducedMotionPolicy.Always)
            SideEffect { frames += state.progress }
        }
        rule.mainClock.autoAdvance = false
        scope.launch { state.openMonth(March2026) }
        repeat(10) {
            rule.mainClock.advanceTimeByFrame()
            frames += state.progress
        }
        assertTrue("frames: $frames", frames.all { it == 0f || it == 1f })
        assertEquals(1f, state.progress)
        rule.mainClock.autoAdvance = true
        rule.onNodeWithTag("month-2026-03").assertIsDisplayed()
        rule.onNodeWithTag("m-2026-03", useUnmergedTree = true).assertIsNotDisplayed()
    }

    @Test
    fun closeMidOpenReversesFromWhereItIs() {
        host()
        rule.mainClock.autoAdvance = false
        scope.launch { state.openMonth(March2026) }
        rule.mainClock.advanceTimeBy(500)
        val reversedAt = state.progress
        assertTrue("mid-open: $reversedAt", reversedAt > 0.3f && reversedAt < 0.7f)

        scope.launch { state.closeMonth() }
        rule.mainClock.advanceTimeBy(100)
        assertEquals(YearMonthLevel.Year, state.level)
        assertTrue("closing from $reversedAt: ${state.progress}", state.progress < reversedAt && state.progress > 0f)
        // Both layers are on screen mid-transition.
        rule.onNodeWithTag("month-2026-03").assertExists()
        rule.onNodeWithTag("m-2026-03", useUnmergedTree = true).assertExists()

        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(0f, state.progress)
        rule.onNodeWithTag("month-2026-03").assertDoesNotExist()
        rule.onNodeWithTag("m-2026-03", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun retargetMidCloseOpensAnotherMonth() {
        host()
        rule.onNodeWithTag("m-2026-03", useUnmergedTree = true).performClick()
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        scope.launch { state.closeMonth() }
        rule.mainClock.advanceTimeBy(500)
        assertTrue("mid-close: ${state.progress}", state.progress > 0f && state.progress < 1f)

        scope.launch { state.openMonth(YearMonthTransitionHostTestMonth) }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(YearMonthLevel.Month, state.level)
        assertEquals(1f, state.progress)
        rule.onNodeWithTag("month-$YearMonthTransitionHostTestMonth").assertIsDisplayed()
        rule.onNodeWithTag("month-2026-03").assertDoesNotExist()
    }
}

// In the first row of the year page, so on screen at the default test size.
private val March2026 = YearMonth(2026, 3)

private val YearMonthTransitionHostTestMonth = YearMonth(2026, 11)
