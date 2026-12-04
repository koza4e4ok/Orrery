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
        val listener = jsObserveReducedMotion { reduced = it }
        onDispose { jsStopObservingReducedMotion(listener) }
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

/** Adds a change listener and returns it, or null when matchMedia is unavailable. */
private fun jsObserveReducedMotion(onChange: (Boolean) -> Unit): JsAny? =
    js(
        """{
    if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') return null;
    const listener = (event) => onChange(event.matches);
    window.matchMedia('(prefers-reduced-motion: reduce)').addEventListener('change', listener);
    return listener;
}""",
    )

private fun jsStopObservingReducedMotion(listener: JsAny?): Unit =
    js(
        """{
    if (listener) window.matchMedia('(prefers-reduced-motion: reduce)').removeEventListener('change', listener);
}""",
    )
