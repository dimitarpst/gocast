package app.gocast.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.gocast.update.AvailableRelease
import app.gocast.update.GitHubUpdates
import app.gocast.update.ReleaseInfo
import app.gocast.update.ReleaseVersion
import app.gocast.update.SetupLauncher
import app.gocast.update.UpdateAsset
import app.gocast.update.UpdateFailure
import app.gocast.update.UpdateNotice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface UpdateState {
    data object Checking : UpdateState
    data class Current(val ahead: Boolean) : UpdateState
    data class Available(val release: AvailableRelease) : UpdateState
    data class Downloading(val progress: Float) : UpdateState
    /** Downloaded, but gocast isn't the front window: the user has to come back first. */
    data class Waiting(val back: CompletableJob) : UpdateState
    data object Starting : UpdateState
    data class Failed(val message: String) : UpdateState
    data object Opened : UpdateState

    val isUpdating get() = this is Downloading || this is Waiting || this == Starting
}

/** Coming back by clicking "Not now" also activates the window. Its click has to win. */
private const val CANCEL_CLICK_MILLIS = 400L

@Composable
fun DesktopUpdateControl(canInstall: Boolean) {
    val unfinished = remember { SetupLauncher.takeUnfinished() }
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { GitHubUpdates.deleteUsed() } }
    if (!ReleaseInfo.isDevelopment) LaunchedEffect(Unit) { UpdateNotice.app.keepChecking() }
    val newer by UpdateNotice.app.available.collectAsState()
    var visible by remember { mutableStateOf(unfinished != null) }
    if (newer != null) {
        FilledTonalButton(onClick = { visible = true }) {
            Text("Update to $newer", style = MaterialTheme.typography.bodySmall)
        }
    } else TextButton(onClick = { visible = true }) {
        val suffix = if (ReleaseInfo.isDevelopment) " Dev" else ""
        Text("gocast ${ReleaseInfo.version}$suffix · Updates", style = MaterialTheme.typography.bodySmall)
    }
    if (visible) UpdateDialog(canInstall, unfinished, onDismiss = { visible = false })
}

@Composable
private fun UpdateDialog(canInstall: Boolean, unfinished: ReleaseVersion?, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val latestCanInstall by rememberUpdatedState(canInstall)
    val appWindow = LocalAppWindow.current
    var state by remember { mutableStateOf<UpdateState>(UpdateState.Checking) }
    var job by remember { mutableStateOf<Job?>(null) }

    fun check() {
        job?.cancel()
        state = UpdateState.Checking
        job = scope.launch {
            try {
                val release = GitHubUpdates.check()
                UpdateNotice.app.found(release)
                state = if (release.version > ReleaseInfo.version) UpdateState.Available(release)
                else UpdateState.Current(release.version < ReleaseInfo.version)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                state = UpdateState.Failed((error as? UpdateFailure)?.message ?: "Couldn't reach GitHub. Check your connection and try again.")
            }
        }
    }

    // One press: download, check, hand over to setup, close. Setup's helper reopens gocast.
    fun update(release: AvailableRelease, asset: UpdateAsset) {
        job?.cancel()
        state = UpdateState.Downloading(0f)
        job = scope.launch {
            try {
                val file = GitHubUpdates.cachedDownload(asset)
                    ?: GitHubUpdates.download(asset) { progress -> state = UpdateState.Downloading(progress) }
                if (appWindow != null && !appWindow.isInFront) {
                    val back = Job()
                    state = UpdateState.Waiting(back)
                    appWindow.callBack(back)
                    delay(CANCEL_CLICK_MILLIS)
                }
                state = UpdateState.Starting
                GitHubUpdates.verifyDownloaded(file, asset)
                if (!latestCanInstall) {
                    // A phone connected during the download. The file is kept for the next press.
                    state = UpdateState.Available(release)
                } else {
                    // Once setup runs, gocast has to close, even if this dialog was just dismissed.
                    withContext(NonCancellable) {
                        val reopens = withContext(Dispatchers.IO) { SetupLauncher.install(file, release.version) }
                        if (reopens) appWindow?.closeForUpdate() else state = UpdateState.Opened
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                state = UpdateState.Failed(
                    (error as? UpdateFailure)?.message
                        ?: "The update couldn't start. Try again, or open Releases to download it manually.",
                )
            }
        }
    }

    fun releases() {
        runCatching { GitHubUpdates.openReleases() }.onFailure {
            state = UpdateState.Failed("Couldn't open your browser. Releases are at github.com/${ReleaseInfo.repository}/releases.")
        }
    }

    LaunchedEffect(Unit) {
        if (unfinished == null) check()
        else state = UpdateState.Failed("The update to $unfinished didn't finish, so this is still ${ReleaseInfo.version}. Allow it when Windows asks.")
    }
    DisposableEffect(Unit) { onDispose { job?.cancel() } }

    AlertDialog(
        // While updating, only the button cancels: a click beside the dialog is how people come back.
        onDismissRequest = { if (!state.isUpdating) { job?.cancel(); onDismiss() } },
        title = { Text("gocast updates") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Version ${ReleaseInfo.version}${if (ReleaseInfo.isDevelopment) " · Development build" else ""}")
                when (val current = state) {
                    UpdateState.Checking -> {
                        Text("Checking GitHub for updates…")
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    is UpdateState.Current -> Text(if (current.ahead) "This build is newer than the latest published release." else "You're up to date.")
                    is UpdateState.Available -> {
                        Text("Version ${current.release.version} is available.")
                        if (current.release.notes.isNotBlank()) {
                            Text(current.release.notes, modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()))
                        }
                        if (current.release.asset == null) Text("There isn't a compatible download available for this PC yet. You can check the release page.")
                        else if (canInstall) Text("gocast closes, updates and opens again. Windows asks for permission once.")
                        else Text("Finish casting and disconnect your phone to update.")
                    }
                    is UpdateState.Downloading -> {
                        Text("Downloading update · ${(current.progress * 100).toInt()}%")
                        LinearProgressIndicator(progress = { current.progress }, modifier = Modifier.fillMaxWidth())
                        Text("You can do something else. gocast comes back to the front when it's ready.")
                    }
                    is UpdateState.Waiting -> {
                        Text("The update is ready.")
                        Text("Click here to continue. Windows then asks for permission.")
                    }
                    UpdateState.Starting -> {
                        Text("Allow the update when Windows asks. gocast closes, updates and opens again.")
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    is UpdateState.Failed -> Text(current.message)
                    UpdateState.Opened -> Text("Setup is running. Close this development build so it can finish.")
                }
            }
        },
        confirmButton = {
            when (val current = state) {
                is UpdateState.Available -> {
                    val asset = current.release.asset
                    if (asset == null) TextButton(onClick = ::releases) { Text("Open Releases") }
                    else TextButton(enabled = canInstall, onClick = { update(current.release, asset) }) { Text("Update") }
                }
                is UpdateState.Waiting -> TextButton(onClick = { current.back.complete() }) { Text("Continue") }
                is UpdateState.Failed -> TextButton(onClick = ::check) { Text("Try again") }
                is UpdateState.Current -> TextButton(onClick = ::releases) { Text("Open Releases") }
                else -> Unit
            }
        },
        dismissButton = {
            Row {
                if (state is UpdateState.Failed) TextButton(onClick = ::releases) { Text("Open Releases") }
                if (state != UpdateState.Starting) TextButton(onClick = { job?.cancel(); onDismiss() }) {
                    Text(
                        when (state) {
                            is UpdateState.Downloading -> "Cancel download"
                            is UpdateState.Waiting -> "Not now"
                            else -> "Close"
                        },
                    )
                }
            }
        },
    )
}
