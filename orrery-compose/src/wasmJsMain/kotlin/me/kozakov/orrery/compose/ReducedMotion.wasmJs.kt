// The js() bodies read their parameters by name, which detekt cannot see.
@file:Suppress("UnusedParameter")

package me.kozakov.orrery.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** The `prefers-reduced-motion: reduce` media query, observed through its change event. */
@Composable
internal actual fun systemReducedMotion(): Boolean {
    var reduced by remember { mutableStateOf(jsPrefersReducedMotion()) }
    DisposableEffect(Unit) {
        val unsubscribe = jsObserveReducedMotion { reduced = it }
        onDispose { jsStopObservingReducedMotion(unsubscribe) }
    }
    return reduced
}

private fun jsPrefersReducedMotion(): Boolean =
    js(
        """{
    if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') return false;
    return window.matchMedia('(prefers-reduced-motion: reduce)').matches;
}""",
    )

/**
 * Adds a change listener and returns a function that removes it, or null when matchMedia is
 * unavailable. matchMedia returns a new MediaQueryList on every call, so the listener must be
 * removed from the same list it was added to.
 */
private fun jsObserveReducedMotion(onChange: (Boolean) -> Unit): JsAny? =
    js(
        """{
    if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') return null;
    const mql = window.matchMedia('(prefers-reduced-motion: reduce)');
    const listener = (event) => onChange(event.matches);
    mql.addEventListener('change', listener);
    return () => mql.removeEventListener('change', listener);
}""",
    )

private fun jsStopObservingReducedMotion(unsubscribe: JsAny?): Unit =
    js(
        """{
    if (typeof unsubscribe === 'function') unsubscribe();
}""",
    )
