package me.kozakov.orrery.compose

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.OnBackPressedCallback
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

/**
 * The same as activity-compose's BackHandler, without a dependency on activity-compose:
 * androidx.activity already comes with Compose UI. The dispatcher is the one of the
 * activity the composition runs in; outside a ComponentActivity it does nothing.
 */
@Composable
internal actual fun PlatformBackHandler(
    enabled: Boolean,
    onBack: () -> Unit,
) {
    val currentOnBack by rememberUpdatedState(onBack)
    val callback =
        remember {
            object : OnBackPressedCallback(enabled) {
                override fun handleOnBackPressed() = currentOnBack()
            }
        }
    SideEffect { callback.isEnabled = enabled }
    val owner = LocalContext.current.backDispatcherOwner()
    DisposableEffect(owner, callback) {
        owner?.onBackPressedDispatcher?.addCallback(callback)
        onDispose { callback.remove() }
    }
}

private tailrec fun Context.backDispatcherOwner(): OnBackPressedDispatcherOwner? =
    when (this) {
        is OnBackPressedDispatcherOwner -> this
        is ContextWrapper -> baseContext.backDispatcherOwner()
        else -> null
    }
