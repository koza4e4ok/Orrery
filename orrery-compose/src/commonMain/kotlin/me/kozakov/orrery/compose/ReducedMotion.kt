package me.kozakov.orrery.compose

import androidx.compose.runtime.Composable
import me.kozakov.orrery.ExperimentalOrreryApi

/**
 * Whether an Orrery transition honours the platform's reduce-motion setting. With
 * reduced motion, a transition jumps straight to its end state with no frames in
 * between (no zoom and no cross-fade).
 *
 * Desktop has no system setting to follow, so pass your app's own setting there:
 *
 * ```
 * YearMonthTransitionHost(
 *     reducedMotionPolicy = if (reduceMotion) ReducedMotionPolicy.Always else ReducedMotionPolicy.FollowSystem,
 * ) { month, onBack -> MyMonthLayer(month, onBack) }
 * ```
 */
@ExperimentalOrreryApi
public enum class ReducedMotionPolicy {
    /**
     * Follows the platform setting: "Remove animations" (animator duration scale 0) on
     * Android, Reduce Motion on iOS and `prefers-reduced-motion: reduce` in the browser.
     * Desktop has no portable setting, so motion is never reduced there; pass [Always]
     * to honour an app-level setting instead.
     */
    FollowSystem,

    /** Always reduces motion, whatever the platform setting. */
    Always,

    /** Never reduces motion, whatever the platform setting. */
    Never,
}

/** Resolves this policy; with [ReducedMotionPolicy.FollowSystem] it recomposes when the setting changes. */
@OptIn(ExperimentalOrreryApi::class)
@Composable
internal fun ReducedMotionPolicy.isReducedMotion(): Boolean =
    when (this) {
        ReducedMotionPolicy.FollowSystem -> systemReducedMotion()
        ReducedMotionPolicy.Always -> true
        ReducedMotionPolicy.Never -> false
    }

/**
 * The platform's reduce-motion setting. Snapshot-observable where the platform reports
 * changes (Android, iOS, browser); always false on desktop.
 */
@Composable
internal expect fun systemReducedMotion(): Boolean
