package me.kozakov.orrery.compose

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.datetime.YearMonth
import kotlinx.datetime.number
import me.kozakov.orrery.ExperimentalOrreryApi

/** The two levels of a year/month zoom transition. */
@ExperimentalOrreryApi
public enum class YearMonthLevel {
    /** The year overview. */
    Year,

    /** A single month. */
    Month,
}

/**
 * State of a two-level year/month navigation and of the zoom transition between the
 * levels. Create it with [rememberYearMonthTransitionState].
 *
 * [level] and [month] switch as soon as [openMonth] or [closeMonth] is called; [progress]
 * then animates towards the new level. A new request while a transition runs cancels it
 * and continues from the current [progress]; requests are never queued.
 */
@ExperimentalOrreryApi
@Stable
public class YearMonthTransitionState internal constructor(
    initialLevel: YearMonthLevel,
    initialMonth: YearMonth,
) {
    private val animatable = Animatable(initialLevel.settledProgress)

    /** The level being shown or zoomed into. Switches immediately on a request. Snapshot-observable. */
    public var level: YearMonthLevel by mutableStateOf(initialLevel)
        private set

    /**
     * The month shown, or being zoomed into or out of. Snapshot-observable.
     *
     * Set by [openMonth], and by [closeMonth] only when it is given a month: otherwise it
     * stays pinned to the opened month, even if the month view has paged to another one.
     */
    public var month: YearMonth by mutableStateOf(initialMonth)
        private set

    /** 0f is fully the year view, 1f fully the month view; animates. Snapshot-observable. */
    public val progress: Float
        get() = animatable.value

    /** Whether [progress] is animating. Snapshot-observable. */
    public val isAnimating: Boolean
        get() = animatable.isRunning

    /** Jumps to the target with no intermediate frames; set from a [ReducedMotionPolicy]. */
    internal var reduceMotion: Boolean = false
    internal var openSpec: AnimationSpec<Float> = YearMonthTransitionDefaults.openSpec
    internal var closeSpec: AnimationSpec<Float> = YearMonthTransitionDefaults.closeSpec

    /**
     * Zooms from the year view into [month]. Returns when the transition settles. If a later
     * [openMonth] or [closeMonth] interrupts it, or the calling coroutine is cancelled, this
     * throws a CancellationException and [progress] stays where the transition stopped.
     */
    public suspend fun openMonth(month: YearMonth) {
        this.month = month
        level = YearMonthLevel.Month
        settleAt(YearMonthLevel.Month.settledProgress, openSpec)
    }

    /**
     * Zooms back to the year view, into [month]'s cell. Returns and throws like [openMonth].
     *
     * @param month the month to close into, which becomes [YearMonthTransitionState.month];
     *   by default the month last opened. Pass the month the month view has paged to, so the
     *   zoom ends on that month's cell.
     */
    public suspend fun closeMonth(month: YearMonth = this.month) {
        this.month = month
        level = YearMonthLevel.Year
        settleAt(YearMonthLevel.Year.settledProgress, closeSpec)
    }

    private suspend fun settleAt(
        target: Float,
        spec: AnimationSpec<Float>,
    ) {
        when {
            reduceMotion -> animatable.snapTo(target)
            animatable.value == target && !animatable.isRunning -> Unit
            else -> animatable.animateTo(target, spec)
        }
    }

    /**
     * Jumps [progress] to the settled value of [level], cancelling a running transition (its
     * caller gets a CancellationException). Used when reduced motion turns on mid-transition.
     */
    internal suspend fun snapToLevel() {
        val target = level.settledProgress
        if (animatable.isRunning || animatable.value != target) animatable.snapTo(target)
    }

    /** Holds [Saver]. */
    @ExperimentalOrreryApi
    public companion object {
        /**
         * Saves [level] and [month] for `rememberSaveable`. A state saved mid-transition is
         * restored settled at its [level]; [progress] is never restored in between.
         */
        public val Saver: Saver<YearMonthTransitionState, Any> =
            listSaver(
                save = { listOf(it.level.name, it.month.year, it.month.month.number) },
                restore = {
                    YearMonthTransitionState(
                        initialLevel = YearMonthLevel.valueOf(it[0] as String),
                        initialMonth = YearMonth(it[1] as Int, it[2] as Int),
                    )
                },
            )
    }
}

/** Default animation specs of the year/month zoom transition. */
@ExperimentalOrreryApi
public object YearMonthTransitionDefaults {
    /** Zoom from the year view into a month: 300 ms, [FastOutSlowInEasing]. */
    public val openSpec: AnimationSpec<Float> = tween(durationMillis = 300, easing = FastOutSlowInEasing)

    /** Zoom from a month back to the year view: 250 ms, [FastOutSlowInEasing]. */
    public val closeSpec: AnimationSpec<Float> = tween(durationMillis = 250, easing = FastOutSlowInEasing)
}

/**
 * Remembers a saveable [YearMonthTransitionState] settled at [initialLevel] and showing
 * [initialMonth] (the current month by default).
 *
 * Hoist it to open or close a month from outside [YearMonthTransitionHost]:
 *
 * ```
 * val zoom = rememberYearMonthTransitionState()
 * val scope = rememberCoroutineScope()
 * TextButton(onClick = { scope.launch { zoom.openMonth(currentYearMonth()) } }) { Text("This month") }
 * YearMonthTransitionHost(state = zoom) { month, onBack -> MyMonthLayer(month, onBack) }
 * ```
 */
@ExperimentalOrreryApi
@Composable
public fun rememberYearMonthTransitionState(
    initialLevel: YearMonthLevel = YearMonthLevel.Year,
    initialMonth: YearMonth = currentYearMonth(),
): YearMonthTransitionState =
    rememberSaveable(saver = YearMonthTransitionState.Saver) {
        YearMonthTransitionState(initialLevel, initialMonth)
    }

/**
 * Applies [policy] and the animation specs to this state's later requests. When reduced
 * motion turns on while a transition runs, the transition jumps to its target at once.
 */
@OptIn(ExperimentalOrreryApi::class)
@Composable
internal fun YearMonthTransitionState.BindTransitionMotion(
    policy: ReducedMotionPolicy,
    openSpec: AnimationSpec<Float> = YearMonthTransitionDefaults.openSpec,
    closeSpec: AnimationSpec<Float> = YearMonthTransitionDefaults.closeSpec,
) {
    val reduced = policy.isReducedMotion()
    SideEffect {
        reduceMotion = reduced
        this.openSpec = openSpec
        this.closeSpec = closeSpec
    }
    LaunchedEffect(this, reduced) {
        if (reduced) snapToLevel()
    }
}

@OptIn(ExperimentalOrreryApi::class)
private val YearMonthLevel.settledProgress: Float
    get() = if (this == YearMonthLevel.Month) 1f else 0f
