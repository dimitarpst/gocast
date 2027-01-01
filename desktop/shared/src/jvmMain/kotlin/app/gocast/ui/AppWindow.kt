package app.gocast.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import java.awt.Frame
import java.awt.Taskbar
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

        val user32: User32? by lazy {
            if (!System.getProperty("os.name").orEmpty().startsWith("Windows")) null
            else runCatching { Native.load("user32", User32::class.java) }.getOrNull()
        }
    }
}

@Suppress("FunctionName") // The name Windows uses.
private interface User32 : Library {
    fun GetForegroundWindow(): Pointer?
}
