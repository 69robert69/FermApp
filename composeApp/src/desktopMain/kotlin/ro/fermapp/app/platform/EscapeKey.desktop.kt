package ro.fermapp.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState

/**
 * The Esc key, the desktop's back button. Screens register what Esc should do while they are
 * shown; the most recently registered handler that is enabled takes the key.
 */
internal object EscapeKey {
    private val handlers = mutableListOf<() -> Boolean>()

    fun add(handler: () -> Boolean) {
        handlers += handler
    }

    fun remove(handler: () -> Boolean) {
        handlers -= handler
    }

    /** True when a handler used the key. */
    fun dispatch(): Boolean = handlers.asReversed().any { it() }
}

/** Runs [action] on Esc while [enabled] and while this composable is shown. */
@Composable
internal fun OnEscape(enabled: Boolean, action: () -> Unit) {
    val active by rememberUpdatedState(enabled)
    val current by rememberUpdatedState(action)
    DisposableEffect(Unit) {
        val handler = {
            if (active) {
                current()
                true
            } else {
                false
            }
        }
        EscapeKey.add(handler)
        onDispose { EscapeKey.remove(handler) }
    }
}
