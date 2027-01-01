package app.gocast.update

import java.io.File
import java.net.URI
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class DownloadedUpdateTest {
    @Test fun changedInstallerCannotBeOpenedAsTheVerifiedDownload() = runBlocking<Unit> {
        val file = Files.createTempFile("gocast-update-test-", ".msi").toFile()
        val asset = UpdateAsset(
            "fixture.msi", URI("https://github.com/dimitarpst/gocast/releases/download/v1.0.4/fixture.msi"), 3,
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
        )
        try {
            file.writeText("abc")
            GitHubUpdates.verifyDownloaded(file, asset)
            file.writeText("abd") // Same size; length checking alone would miss this.
            assertFailsWith<UpdateFailure> { GitHubUpdates.verifyDownloaded(file, asset) }
            file.writeText("ab")
            assertFailsWith<UpdateFailure> { GitHubUpdates.verifyDownloaded(file, asset) }
        } finally {
            Files.deleteIfExists(file.toPath())
        }
    }

    @Test fun onlyUsedSetupsAndAbandonedPiecesAreDeleted() {
        val folder = Files.createTempDirectory("gocast-updates-test-").toFile()
        try {
            fun setup(version: String) = File(folder, "gocast-$version-windows-x64-setup.exe").apply { writeText("x") }
            fun piece(name: String, ageHours: Long) = File(folder, name).apply {
                mkdir()
                File(this, "installer.part").writeText("x")
                setLastModified(System.currentTimeMillis() - ageHours * 60 * 60 * 1000)
            }
            val older = setup("1.0.4")
            val installed = setup("1.0.5")
            val newer = setup("1.0.10")
            val unrelated = File(folder, "notes.txt").apply { writeText("x") }
            val abandoned = piece("download-1", ageHours = 48)
            val running = piece("download-2", ageHours = 0)

            GitHubUpdates.deleteUsed(folder, ReleaseVersion(1, 0, 5))

            listOf(older, installed, abandoned).forEach { assertFalse(it.exists(), it.name) }
            listOf(newer, unrelated, running).forEach { assertTrue(it.exists(), it.name) }
        } finally {
            folder.deleteRecursively()
        }
    }
}
