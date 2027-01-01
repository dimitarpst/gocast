package app.gocast.update

import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SetupLauncherTest {
    private val isWindows = System.getProperty("os.name").startsWith("Windows")

    private fun inTempFolder(block: (File) -> Unit) {
        val folder = Files.createTempDirectory("gocast setup test ").toFile()
        try { block(folder) } finally { folder.deleteRecursively() }
    }

    /** 1.0.3 and 1.0.4 could not do this: Java's Desktop.open() refuses .exe files. */
    @Test fun aDownloadedExeCanBeStarted() {
        if (!isWindows) return
        inTempFolder { folder ->
            val setup = File(folder, "gocast-9.9.9-windows-x64-setup.exe")
            File(System.getenv("SystemRoot"), "System32/whoami.exe").copyTo(setup)
            val process = SetupLauncher.start(setup)
            assertTrue(process.waitFor(20, TimeUnit.SECONDS))
        }
    }

    @Test fun anUpdateThatDidNotHappenIsReportedOnce() = inTempFolder { folder ->
        val marker = File(folder, "installing.txt")
        val current = ReleaseVersion(1, 0, 5)
        assertNull(SetupLauncher.takeUnfinished(marker, current))

        marker.writeText("1.0.6")
        assertEquals(ReleaseVersion(1, 0, 6), SetupLauncher.takeUnfinished(marker, current))
        assertNull(SetupLauncher.takeUnfinished(marker, current))

        marker.writeText("1.0.5")
        assertNull(SetupLauncher.takeUnfinished(marker, current))
        assertFalse(marker.exists())
    }
}
