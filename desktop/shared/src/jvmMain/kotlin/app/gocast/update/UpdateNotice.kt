package app.gocast.update

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A light check for a newer version, like the phone's: one small request when gocast
 * starts and every few hours while it stays open. It only changes the Updates button.
 * Nothing is downloaded until the user presses Update, and a failed check stays silent.
 */
class UpdateNotice(
    private val current: ReleaseVersion,
    private val interval: Duration = 6.hours,
    private val retry: Duration = 30.minutes,
    private val check: suspend () -> AvailableRelease,
) {
    private val _available = MutableStateFlow<ReleaseVersion?>(null)
    val available: StateFlow<ReleaseVersion?> = _available.asStateFlow()

    // Kept here, so leaving and reopening the pairing screen doesn't ask GitHub again.
    private var nextCheck = TimeSource.Monotonic.markNow()

    /** Runs until cancelled. The button is hidden while casting, so nothing is checked then. */
    suspend fun keepChecking() {
        while (true) {
            delay(-nextCheck.elapsedNow())
            val pause = try {
                found(check())
                interval
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                retry
            }
            nextCheck = TimeSource.Monotonic.markNow() + pause
        }
    }

    /** A release without a setup for this PC (a phone-only one) is not worth a notice. */
    fun found(release: AvailableRelease) {
        _available.value = release.version.takeIf { it > current && release.asset != null }
    }

    companion object {
        val app = UpdateNotice(ReleaseInfo.version) { GitHubUpdates.check() }
    }
}
