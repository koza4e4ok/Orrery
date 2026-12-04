package me.kozakov.orrery.compose

import androidx.compose.runtime.Composable

/** The JVM has no portable reduce-motion setting; apps pass ReducedMotionPolicy.Always to honour their own. */
@Composable
internal actual fun systemReducedMotion(): Boolean = false
