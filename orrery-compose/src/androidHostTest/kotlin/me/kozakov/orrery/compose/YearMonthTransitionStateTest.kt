@file:OptIn(ExperimentalOrreryApi::class)

package me.kozakov.orrery.compose

import androidx.compose.animation.core.TweenSpec
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** State machine, retargeting, cancellation and saving of the year/month transition (#142). */
@RunWith(AndroidJUnit4::class)
class YearMonthTransitionStateTest {
    @get:Rule
    val rule = createComposeRule()

    private val july = YearMonth(2026, 7)
    private val march = YearMonth(2026, 3)

    private fun setUp(
        initialLevel: YearMonthLevel = YearMonthLevel.Year,
        policy: ReducedMotionPolicy = ReducedMotionPolicy.Never,
        onProgress: (Float) -> Unit = {},
    ): Pair<YearMonthTransitionState, CoroutineScope> {
        lateinit var state: YearMonthTransitionState
        lateinit var scope: CoroutineScope
        rule.setContent {
            state = rememberYearMonthTransitionState(initialLevel, march)
            state.BindTransitionMotion(policy)
            scope = rememberCoroutineScope()
            onProgress(state.progress)
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        return state to scope
    }

    private fun CoroutineScope.request(block: suspend () -> Unit): Job {
        lateinit var job: Job
        rule.runOnIdle { job = launch { block() } }
        return job
    }

    private fun finish() {
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
    }

    @Test
    fun startsSettledAtTheInitialLevel() {
        val year = YearMonthTransitionState(YearMonthLevel.Year, july)
        assertEquals(0f, year.progress)
        assertFalse(year.isAnimating)
        val month = YearMonthTransitionState(YearMonthLevel.Month, july)
        assertEquals(1f, month.progress)
        assertEquals(YearMonthLevel.Month, month.level)
        assertEquals(july, month.month)
    }

    @Test
    fun defaultSpecsOpenIn300AndCloseIn250Millis() {
        assertEquals(300, (YearMonthTransitionDefaults.openSpec as TweenSpec).durationMillis)
        assertEquals(250, (YearMonthTransitionDefaults.closeSpec as TweenSpec).durationMillis)
    }

    @Test
    fun openSwitchesLevelAtOnceAndAnimatesProgressToOne() {
        val (state, scope) = setUp()
        scope.request { state.openMonth(july) }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(YearMonthLevel.Month, state.level)
        assertEquals(july, state.month)
        assertTrue(state.isAnimating)
        rule.mainClock.advanceTimeBy(150)
        assertTrue("mid-open progress ${state.progress}", state.progress > 0f && state.progress < 1f)
        finish()
        assertEquals(1f, state.progress)
        assertFalse(state.isAnimating)
    }

    @Test
    fun closeSwitchesLevelAtOnceAndAnimatesProgressToZero() {
        val (state, scope) = setUp(initialLevel = YearMonthLevel.Month)
        scope.request { state.closeMonth() }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(YearMonthLevel.Year, state.level)
        assertEquals(march, state.month)
        rule.mainClock.advanceTimeBy(120)
        assertTrue("mid-close progress ${state.progress}", state.progress > 0f && state.progress < 1f)
        finish()
        assertEquals(0f, state.progress)
        assertFalse(state.isAnimating)
    }

    @Test
    fun closeWhileOpeningReversesFromTheCurrentProgress() {
        val (state, scope) = setUp()
        val open = scope.request { state.openMonth(july) }
        rule.mainClock.advanceTimeBy(150)
        val reached = state.progress
        assertTrue("mid-open progress $reached", reached > 0f && reached < 1f)

        scope.request { state.closeMonth() }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(YearMonthLevel.Year, state.level)
        assertTrue("open request still running", open.isCompleted)
        assertTrue("reversal jumped: $reached -> ${state.progress}", state.progress <= reached && state.progress > 0f)
        finish()
        assertEquals(0f, state.progress)
        assertEquals(YearMonthLevel.Year, state.level)
    }

    @Test
    fun openAnotherMonthWhileOpeningRetargetsWithoutRestarting() {
        val (state, scope) = setUp()
        scope.request { state.openMonth(july) }
        rule.mainClock.advanceTimeBy(150)
        val reached = state.progress

        scope.request { state.openMonth(march) }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(march, state.month)
        assertTrue("retarget restarted: $reached -> ${state.progress}", state.progress >= reached)
        finish()
        assertEquals(1f, state.progress)
        assertEquals(YearMonthLevel.Month, state.level)
    }

    @Test
    fun rapidRequestsAreNotQueued() {
        val (state, scope) = setUp()
        scope.request { state.openMonth(july) }
        rule.mainClock.advanceTimeByFrame()
        scope.request { state.openMonth(march) }
        rule.mainClock.advanceTimeByFrame()
        scope.request { state.closeMonth() }
        // One close (250 ms) plus frame slack; a queued open would still be running.
        rule.mainClock.advanceTimeBy(400)
        assertFalse(state.isAnimating)
        assertEquals(0f, state.progress)
        assertEquals(YearMonthLevel.Year, state.level)
        assertEquals(march, state.month)
        rule.mainClock.advanceTimeBy(400)
        assertEquals(0f, state.progress)
    }

    @Test
    fun cancellingTheCallerStopsAtTheCurrentProgressAndLaterRequestsStillWork() {
        val (state, scope) = setUp()
        val open = scope.request { state.openMonth(july) }
        rule.mainClock.advanceTimeBy(150)
        rule.runOnIdle { open.cancel() }
        rule.mainClock.advanceTimeByFrame()
        val stopped = state.progress
        assertTrue("stopped at $stopped", stopped > 0f && stopped < 1f)
        assertFalse(state.isAnimating)
        assertEquals(YearMonthLevel.Month, state.level)
        rule.mainClock.advanceTimeBy(300)
        assertEquals(stopped, state.progress)

        scope.request { state.closeMonth() }
        finish()
        assertEquals(0f, state.progress)
        assertEquals(YearMonthLevel.Year, state.level)
    }

    @Test
    fun closingASettledYearIsANoOp() {
        val (state, scope) = setUp()
        val close = scope.request { state.closeMonth() }
        rule.mainClock.advanceTimeByFrame()
        assertTrue(close.isCompleted)
        assertFalse(state.isAnimating)
        assertEquals(0f, state.progress)
    }

    @Test
    fun saverRoundTripRestoresASettledLevel() {
        val (state, scope) = setUp()
        val saverScope = SaverScope { true }
        val roundTrip = {
            with(YearMonthTransitionState.Saver) { restore(saverScope.save(state)!!)!! }
        }

        scope.request { state.openMonth(july) }
        rule.mainClock.advanceTimeBy(150)
        assertTrue(state.progress < 1f)
        val midOpen = roundTrip()
        assertEquals(YearMonthLevel.Month, midOpen.level)
        assertEquals(july, midOpen.month)
        assertEquals(1f, midOpen.progress)
        assertFalse(midOpen.isAnimating)

        scope.request { state.closeMonth() }
        rule.mainClock.advanceTimeBy(100)
        assertTrue(state.progress > 0f)
        val midClose = roundTrip()
        assertEquals(YearMonthLevel.Year, midClose.level)
        assertEquals(july, midClose.month)
        assertEquals(0f, midClose.progress)
        finish()
    }

    @Test
    fun rememberedStateSurvivesRecreation() {
        val tester = StateRestorationTester(rule)
        lateinit var state: YearMonthTransitionState
        lateinit var scope: CoroutineScope
        tester.setContent {
            state = rememberYearMonthTransitionState(initialMonth = march)
            scope = rememberCoroutineScope()
        }
        rule.runOnIdle { scope.launch { state.openMonth(july) } }
        rule.waitForIdle()
        tester.emulateSavedInstanceStateRestore()
        rule.runOnIdle {
            assertEquals(YearMonthLevel.Month, state.level)
            assertEquals(july, state.month)
            assertEquals(1f, state.progress)
        }
    }

    @Test
    fun reducedMotionOpensAndClosesInTheSameFrame() {
        val seen = mutableListOf<Float>()
        val (state, scope) = setUp(policy = ReducedMotionPolicy.Always, onProgress = { seen += it })
        // Nothing animates, so letting the clock run free would expose any intermediate frame.
        rule.mainClock.autoAdvance = true
        rule.runOnIdle {
            scope.launch(start = CoroutineStart.UNDISPATCHED) { state.openMonth(july) }
            assertEquals(1f, state.progress)
            assertEquals(YearMonthLevel.Month, state.level)
            assertFalse(state.isAnimating)
        }
        rule.waitForIdle()
        assertEquals(1f, seen.last())
        rule.runOnIdle {
            scope.launch(start = CoroutineStart.UNDISPATCHED) { state.closeMonth() }
            assertEquals(0f, state.progress)
            assertEquals(YearMonthLevel.Year, state.level)
        }
        rule.waitForIdle()
        assertEquals(0f, seen.last())
        assertTrue("intermediate frames: $seen", seen.all { it == 0f || it == 1f })
        assertTrue("month frame never composed: $seen", 1f in seen)
    }

    @Test
    fun switchingToReducedMotionCutsARunningTransitionShort() {
        var policy by mutableStateOf(ReducedMotionPolicy.Never)
        lateinit var state: YearMonthTransitionState
        lateinit var scope: CoroutineScope
        rule.setContent {
            state = rememberYearMonthTransitionState(initialMonth = march)
            state.BindTransitionMotion(policy)
            scope = rememberCoroutineScope()
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        val open = scope.request { state.openMonth(july) }
        rule.mainClock.advanceTimeBy(100)
        assertTrue("mid-open progress ${state.progress}", state.progress > 0f && state.progress < 1f)
        // No new request: the policy change alone must finish the running transition.
        policy = ReducedMotionPolicy.Always
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        rule.runOnIdle {
            assertEquals(1f, state.progress)
            assertEquals(YearMonthLevel.Month, state.level)
            assertFalse(state.isAnimating)
            assertTrue("open request still running", open.isCompleted)
        }
        rule.mainClock.advanceTimeBy(300)
        assertEquals(1f, state.progress)
    }
}
