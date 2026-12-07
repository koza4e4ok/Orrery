package me.kozakov.orrery.sample

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

/**
 * The iOS sample app's root (#185): the same Zoom screen as the Android sample's Zoom tab.
 * Swift calls it as `MainViewControllerKt.MainViewController()` from iosApp/iosApp/ContentView.swift.
 *
 * Named like the view controller Swift receives, as in the Compose Multiplatform templates.
 */
@Suppress("FunctionNaming", "ktlint:standard:function-naming")
fun MainViewController(): UIViewController =
    ComposeUIViewController {
        MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
            Surface { YearZoomScreen() }
        }
    }
