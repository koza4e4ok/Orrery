package me.kozakov.orrery.compose

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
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
import org.junit.Assert.assertNotEquals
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

    // The host's width as a fraction of the window; lets a test resize the host.
    private var widthFraction by mutableFloatStateOf(1f)

    private fun host(
        policy: ReducedMotionPolicy = ReducedMotionPolicy.Never,
        onYearCell: () -> Unit = {},
        onMonthLayer: () -> Unit = {},
    ) {
        rule.setContent {
            state = rememberYearMonthTransitionState(initialMonth = July2026)
            scope = rememberCoroutineScope()
            TestTransitionHost(
                state,
                reducedMotionPolicy = policy,
                modifier = Modifier.fillMaxWidth(widthFraction).fillMaxHeight().testTag(HOST),
                onYearCell = onYearCell,
                onMonthLayer = onMonthLayer,
            )
        }
    }

    private fun bounds(tag: String): Rect =
        rule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    /** How often any composition recomposed and applied changes, the host's own body included. */
    private fun recompositions(): Long = Recomposer.runningRecomposers.value.sumOf { it.changeCount }

    /**
     * Asserts the month layer of [month] sits where a zoom from [source] (host-relative, as
     * the cell lies at rest) puts it at the current progress: its top-left moves linearly
     * from the source's to the host's.
     */
    private fun assertMonthLayerZoomsFrom(
        source: Rect,
        month: YearMonth,
    ) {
        val progress = state.progress
        assertTrue("mid-transition: $progress", progress > 0.05f && progress < 0.95f)
        val host = bounds(HOST)
        val layer = bounds("month-$month")
        val tolerance = 4f
        val expectedLeft = host.left + source.left * (1f - progress)
        val expectedTop = host.top + source.top * (1f - progress)
        assertEquals("left at $progress from $source", expectedLeft, layer.left, tolerance)
        assertEquals("top at $progress from $source", expectedTop, layer.top, tolerance)
    }

    /** [tag]'s bounds relative to the host, with the year layer at rest. */
    private fun restingBounds(tag: String): Rect = bounds(tag).translate(-bounds(HOST).topLeft)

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
        // The slot counters cannot see the host body itself: it would skip both slots. No
        // recomposition anywhere covers it.
        val recompositionsAtStart = recompositions()
        repeat(30) { rule.mainClock.advanceTimeByFrame() }
        assertTrue("progress moved: $start -> ${state.progress}", state.progress > start && state.progress < 1f)
        assertEquals(yearAtStart, yearCells)
        assertEquals(monthAtStart, monthLayers)
        assertEquals("recompositions mid-transition", recompositionsAtStart, recompositions())
    }

    @Test
    fun uncomposedMonthZoomsFromTheCentre() {
        host()
        rule.mainClock.autoAdvance = false
        // Outside the year range, so it has no cell.
        val month = YearMonth(2027, 5)
        scope.launch { state.openMonth(month) }
        rule.mainClock.advanceTimeBy(500)
        val host = bounds(HOST)
        val inset = 0.2f
        assertMonthLayerZoomsFrom(
            Rect(host.width * inset, host.height * inset, host.width * (1 - inset), host.height * (1 - inset)),
            month,
        )
    }

    @Test
    fun closeAfterAResizeZoomsIntoTheCellWhereItIsNow() {
        host()
        val before = restingBounds("cell-$March2026")
        rule.onNodeWithTag("m-$March2026", useUnmergedTree = true).performClick()
        rule.waitForIdle()
        assertEquals(1f, state.progress)

        widthFraction = 0.6f
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        scope.launch { state.closeMonth() }
        rule.mainClock.advanceTimeBy(800)
        val progress = state.progress
        val layer = bounds("month-$March2026")
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        val after = restingBounds("cell-$March2026")
        assertNotEquals("the resize moves the cell", before.left, after.left, 20f)

        // Back at the mid-close frame's numbers: the layer must line up with the moved cell.
        val host = bounds(HOST)
        assertEquals("left at $progress", host.left + after.left * (1f - progress), layer.left, 4f)
        assertEquals("top at $progress", host.top + after.top * (1f - progress), layer.top, 4f)
    }

    @Test
    fun closeIntoAnotherMonthZoomsIntoItsCell() {
        host()
        val january = YearMonth(2026, 1)
        val target = restingBounds("cell-$january")
        assertNotEquals("another cell", restingBounds("cell-$March2026").left, target.left, 20f)
        rule.onNodeWithTag("m-$March2026", useUnmergedTree = true).performClick()
        rule.waitForIdle()

        rule.mainClock.autoAdvance = false
        scope.launch { state.closeMonth(january) }
        rule.mainClock.advanceTimeBy(800)
        assertEquals(january, state.month)
        assertEquals(YearMonthLevel.Year, state.level)
        assertMonthLayerZoomsFrom(target, january)

        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(0f, state.progress)
        assertEquals(january, state.month)
    }

    @Test
    fun reducedMotionHasNoIntermediateFrames() {
        val frames = mutableListOf<Float>()
        rule.setContent {
            state = rememberYearMonthTransitionState(initialMonth = July2026)
            scope = rememberCoroutineScope()
            TestTransitionHost(state, reducedMotionPolicy = ReducedMotionPolicy.Always)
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

private const val HOST = "host"

private val YearMonthTransitionHostTestMonth = YearMonth(2026, 11)
