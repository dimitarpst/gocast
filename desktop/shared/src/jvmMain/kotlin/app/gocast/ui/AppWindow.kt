package app.gocast.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import java.awt.Frame
import java.awt.Taskbar
import java.awt.Window
import kotlin.concurrent.thread
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.delay

/** What an update needs from gocast's window. Provided by the app, null in previews and tests. */
val LocalAppWindow = staticCompositionLocalOf<AppWindow?> { null }

class AppWindow(private val frame: Frame, private val close: () -> Unit) {
    /** Asks Windows itself: Java calls a window active that was only just restored behind others. */
    val isInFront: Boolean
        get() {
            val windows = user32 ?: return frame.isActive
            return frame.isDisplayable && windows.GetForegroundWindow() == Native.getWindowPointer(frame)
        }

    /**
     * Keeps gocast above the other windows until it is the front window or [back] completes.
     *
     * Windows only shows a permission prompt in front when the app asking is in front.
     * Otherwise it's a flashing taskbar icon, which went unseen for four minutes (1 Jan).
     */
    suspend fun callBack(back: CompletableJob) {
        val wasOnTop = frame.isAlwaysOnTop
        try {
            frame.extendedState = frame.extendedState and Frame.ICONIFIED.inv()
            frame.isAlwaysOnTop = true
            // Windows allows this only if it doesn't interrupt someone typing. Otherwise a click does it.
            frame.toFront()
            runCatching { Taskbar.getTaskbar().requestWindowUserAttention(frame) }
            while (!isInFront && back.isActive) delay(100)
        } finally {
            // Also before the prompt and setup's own window, which must not end up behind gocast.
            frame.isAlwaysOnTop = wasOnTop
        }
    }

    /**
     * Closes gocast for an update. A normal close can take over two seconds, and setup checks
     * for open files about two seconds after the user allows it, so the rest is cut short.
     */
    fun closeForUpdate() {
        thread(name = "gocast-update-exit", isDaemon = true) {
            Thread.sleep(CLOSE_MILLIS)
            Runtime.getRuntime().halt(0)
        }
        close()
    }

    private companion object {
        const val CLOSE_MILLIS = 500L
    }
}

/**
 * Puts [window] right above [owner], so an app in front of gocast stays in front of both.
 * Without this, Windows shows a new window above every other app.
 */
internal fun placeRightAbove(owner: Window, window: Window) {
    val windows = user32 ?: return
    if (!owner.isDisplayable || !window.isDisplayable) return
    val handle = Native.getWindowPointer(window)
    val above = windows.GetWindow(Native.getWindowPointer(owner), NEXT_WINDOW_ABOVE)
    if (above != handle) windows.SetWindowPos(handle, above, 0, 0, 0, 0, ONLY_CHANGE_ORDER)
}

private const val NEXT_WINDOW_ABOVE = 3

/** Same size, same place, not activated, and the owner stays where it is. */
private const val ONLY_CHANGE_ORDER = 0x0001 or 0x0002 or 0x0010 or 0x0200

private val user32: User32? by lazy {
    if (!System.getProperty("os.name").orEmpty().startsWith("Windows")) null
    else runCatching { Native.load("user32", User32::class.java) }.getOrNull()
}

@Suppress("FunctionName") // The name Windows uses.
private interface User32 : Library {
    fun GetForegroundWindow(): Pointer?
    fun GetWindow(window: Pointer, which: Int): Pointer?

    /** [after] is the window that ends up directly above, or null for none. */
    fun SetWindowPos(window: Pointer, after: Pointer?, x: Int, y: Int, width: Int, height: Int, flags: Int): Boolean
}
