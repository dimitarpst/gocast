package app.gocast.update

import app.gocast.platform.GocastDataDirs
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * One-press update: setup runs on its own, gocast closes so its files can be
 * replaced, and a small helper opens gocast again once setup is done.
 * Windows still asks for permission once, because setup installs for all users.
 */
object SetupLauncher {
    private val marker get() = File(GocastDataDirs.root(), "updates/installing.txt")

    /**
     * Starts [setup] for [version]. Returns true if gocast should close now because
     * the helper will reopen it, false in a development run, which has no app to reopen.
     */
    fun install(setup: File, version: ReleaseVersion): Boolean {
        val process = start(setup)
        val app = System.getProperty("jpackage.app-path")?.takeIf { it.isNotBlank() } ?: return false
        runCatching { marker.writeText(version.toString()) }
        // Setup is already running, so close either way; without the helper gocast is opened by hand.
        runCatching { reopenAfter(process, File(app), setup.parentFile) }
        waitForPrompt(process)
        return true
    }

    /**
     * Java's Desktop.open() must not be used here: since an update to JDK 21 it refuses
     * .exe files ("Unsupported URI content"), which broke updating from 1.0.3 and 1.0.4.
     */
    internal fun start(setup: File): Process =
        // /passive: progress only, no buttons to click. Setup asks for permission itself.
        ProcessBuilder(setup.absolutePath, "/passive", "/norestart")
            .directory(setup.absoluteFile.parentFile)
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .start()

    /** gocast has to stay the front window until Windows asks, or the prompt hides on the taskbar. */
    private fun waitForPrompt(setup: Process) {
        val giveUp = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        // Setup first starts a copy of itself, and that copy asks for permission.
        while (setup.isAlive && setup.descendants().findAny().isEmpty && System.nanoTime() < giveUp) Thread.sleep(50)
        setup.waitFor(800, TimeUnit.MILLISECONDS)
    }

    /** Opens [app] when [setup] and this process are gone, also if the update was refused or failed. */
    internal fun reopenAfter(setup: Process, app: File, workingDirectory: File) {
        val windows = System.getenv("SystemRoot") ?: "C:\\Windows"
        val helper = ProcessBuilder(
            "$windows\\System32\\WindowsPowerShell\\v1.0\\powershell.exe",
            "-NoProfile",
            "-NonInteractive",
            "-Command",
            "Wait-Process -Id ${setup.pid()} -ErrorAction SilentlyContinue; " +
                "Wait-Process -Id ${ProcessHandle.current().pid()} -Timeout 30 -ErrorAction SilentlyContinue; " +
                "Start-Process -FilePath \$env:GOCAST_APP",
        )
        helper.environment()["GOCAST_APP"] = app.absolutePath
        // Not the install folder: a helper sitting in it would block setup from replacing it.
        helper.directory(workingDirectory.absoluteFile)
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .start()
    }

    /** The version the last update was going for, if gocast came back without it. Reported once. */
    fun takeUnfinished(): ReleaseVersion? = takeUnfinished(marker, ReleaseInfo.version)

    internal fun takeUnfinished(marker: File, current: ReleaseVersion): ReleaseVersion? = try {
        if (!marker.isFile) null else {
            val target = ReleaseVersion.parse(marker.readText().trim())
            marker.delete()
            target?.takeIf { it > current }
        }
    } catch (_: IOException) {
        null
    }
}
