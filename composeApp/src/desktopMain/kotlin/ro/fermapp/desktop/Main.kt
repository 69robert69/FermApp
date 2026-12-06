package ro.fermapp.desktop

import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import androidx.compose.runtime.remember
import ro.fermapp.app.App
import ro.fermapp.app.platform.EscapeKey
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import ro.fermapp.app.presentation.components.FarmMark
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.util.prefs.Preferences

/** Where the window was when it was last closed, kept in the user's preferences. */
private object WindowMemory {
    private val prefs: Preferences = Preferences.userRoot().node("ro/fermapp/window")

    fun restore(): WindowState? {
        val width = prefs.getInt("width", 0)
        val height = prefs.getInt("height", 0)
        if (width < 380 || height < 640) return null
        val x = prefs.getInt("x", Int.MIN_VALUE)
        val y = prefs.getInt("y", Int.MIN_VALUE)
        // A window saved on a monitor that is no longer connected opens at the default place instead.
        val onScreen = x != Int.MIN_VALUE && GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices
            .any { it.defaultConfiguration.bounds.intersects(Rectangle(x, y, width, height)) }
        return WindowState(
            placement = if (prefs.getBoolean("maximized", false)) WindowPlacement.Maximized else WindowPlacement.Floating,
            position = if (onScreen) WindowPosition(x.dp, y.dp) else WindowPosition.PlatformDefault,
            size = DpSize(width.dp, height.dp),
        )
    }

    fun save(state: WindowState) {
        prefs.putBoolean("maximized", state.placement == WindowPlacement.Maximized)
        // The floating size and place are kept even when closed maximized, so un-maximizing restores them.
        if (state.placement == WindowPlacement.Floating) {
            prefs.putInt("width", state.size.width.value.toInt())
            prefs.putInt("height", state.size.height.value.toInt())
            val position = state.position
            if (position is WindowPosition.Absolute) {
                prefs.putInt("x", position.x.value.toInt())
                prefs.putInt("y", position.y.value.toInt())
            }
        }
        prefs.flush()
    }
}

/** The Windows app: the shared Compose UI in a phone-proportioned window that can be resized freely. */
fun main() = application {
    val state = remember { WindowMemory.restore() ?: WindowState(size = DpSize(460.dp, 900.dp)) }
    Window(
        onCloseRequest = {
            WindowMemory.save(state)
            exitApplication()
        },
        state = state,
        title = "FermApp",
        icon = rememberVectorPainter(FarmMark),
        onPreviewKeyEvent = { event -> event.key == Key.Escape && event.type == KeyEventType.KeyDown && EscapeKey.dispatch() },
    ) {
        window.minimumSize = java.awt.Dimension(380, 640)
        App()
    }
}
