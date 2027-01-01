package app.gocast.update

import java.io.IOException
import java.net.URI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

class UpdateNoticeTest {
    private val current = ReleaseVersion(1, 0, 5)

    private fun release(patch: Int, withSetup: Boolean = true) = AvailableRelease(
        ReleaseVersion(1, 0, patch),
        notes = "",
        asset = UpdateAsset("setup.exe", URI("https://github.com/"), 1, "0").takeIf { withSetup },
    )

    @Test fun onlyANewerVersionWithASetupIsShown() {
        val notice = UpdateNotice(current) { error("not used") }
        listOf(release(4), release(5), release(6, withSetup = false)).forEach {
            notice.found(it)
            assertNull(notice.available.value)
        }
        notice.found(release(6))
        assertEquals(ReleaseVersion(1, 0, 6), notice.available.value)
    }

    @Test fun aFailedCheckStaysSilentAndIsTriedAgain() = runBlocking {
        var calls = 0
        val notice = UpdateNotice(current, interval = 1.hours, retry = 10.milliseconds) {
            if (++calls < 3) throw IOException("offline") else release(6)
        }
        val checking = launch { notice.keepChecking() }
        assertEquals(ReleaseVersion(1, 0, 6), withTimeout(5_000) { notice.available.first { it != null } })
        checking.cancelAndJoin()
        assertEquals(3, calls)
    }

    @Test fun reopeningTheScreenDoesNotCheckAgain() = runBlocking {
        var calls = 0
        val notice = UpdateNotice(current) { calls++; release(6) }
        repeat(3) {
            val checking = launch { notice.keepChecking() }
            withTimeout(5_000) { notice.available.first { it != null } }
            delay(50)
            checking.cancelAndJoin()
        }
        assertEquals(1, calls)
    }

    @Test fun itChecksAgainWhileTheAppStaysOpen() = runBlocking {
        var calls = 0
        val notice = UpdateNotice(current, interval = 10.milliseconds) { release(if (++calls < 3) 5 else 6) }
        val checking = launch { notice.keepChecking() }
        assertEquals(ReleaseVersion(1, 0, 6), withTimeout(5_000) { notice.available.first { it != null } })
        checking.cancelAndJoin()
    }
}
