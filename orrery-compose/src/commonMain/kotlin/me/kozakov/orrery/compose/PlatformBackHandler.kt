package me.kozakov.orrery.compose

import androidx.compose.runtime.Composable

/**
 * Calls [onBack] on the platform's system back while [enabled], instead of letting the back
 * reach the app. Android only (the activity's OnBackPressedDispatcher); a no-op elsewhere:
 * desktop and web have no system back, and iOS has no system back for in-screen navigation.
 * Callers handle the Escape key themselves.
 */
@Composable
internal expect fun PlatformBackHandler(
    enabled: Boolean,
    onBack: () -> Unit,
)
