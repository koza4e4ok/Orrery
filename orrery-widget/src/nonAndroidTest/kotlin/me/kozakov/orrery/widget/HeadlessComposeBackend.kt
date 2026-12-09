@file:OptIn(InternalComposeUiApi::class)

package me.kozakov.orrery.widget

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.createFontFamilyResolver

/**
 * Since Compose Multiplatform 1.13 the Skiko text and graphics backend is registered only when a
 * window, view controller or ImageComposeScene starts. These tests draw headless without any of
 * them, so they register it first; registering the same backend again is a no-op.
 */
internal fun registerHeadlessComposeBackend() {
    registerSkikoComposeImplementation()
}

/** A font resolver for headless drawing, after [registerHeadlessComposeBackend]. */
internal fun headlessFontFamilyResolver(): FontFamily.Resolver {
    registerHeadlessComposeBackend()
    return createFontFamilyResolver()
}
