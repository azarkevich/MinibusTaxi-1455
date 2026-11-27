package by.azarkevich.minibustaxi.chertyazh.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleUpdateLogicTest {

    @Test
    fun downloadsOnlyWhenRemoteRevisionIsNewer() {
        assertTrue(ScheduleUpdateLogic.shouldDownload(remoteRevision = 2, currentRevision = 1))
        assertFalse(ScheduleUpdateLogic.shouldDownload(remoteRevision = 1, currentRevision = 1))
        // откат на сервере не должен понижать расписание на устройстве
        assertFalse(ScheduleUpdateLogic.shouldDownload(remoteRevision = 1, currentRevision = 3))
    }

    @Test
    fun sha256MatchesKnownVector() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            ScheduleUpdateLogic.sha256Hex("abc".toByteArray()),
        )
    }

    @Test
    fun emptyHashMeansNoCheck() {
        val bytes = "{}".toByteArray()

        assertTrue(ScheduleUpdateLogic.hashMatches(null, bytes))
        assertTrue(ScheduleUpdateLogic.hashMatches("   ", bytes))
        assertTrue(
            ScheduleUpdateLogic.hashMatches(
                ScheduleUpdateLogic.sha256Hex(bytes).uppercase(),
                bytes,
            ),
        )
        assertFalse(ScheduleUpdateLogic.hashMatches("deadbeef", bytes))
    }

    @Test
    fun buildsUrlFromBaseAndFileName() {
        assertEquals(
            "https://route.web.app/schedule.json",
            ScheduleUpdateLogic.scheduleUrl("https://route.web.app/", null),
        )
        assertEquals(
            "https://route.web.app/version.json",
            ScheduleUpdateLogic.scheduleUrl("https://route.web.app", "version.json"),
        )
    }

    @Test
    fun rejectsForeignOrMalformedFileNames() {
        val base = "https://route.web.app"
        assertNull(ScheduleUpdateLogic.scheduleUrl(base, "../schedule.json"))
        assertNull(ScheduleUpdateLogic.scheduleUrl(base, "https://evil.example/schedule.json"))
        assertNull(ScheduleUpdateLogic.scheduleUrl(base, "/absolute.json"))
        assertNull(ScheduleUpdateLogic.scheduleUrl(base, "nested/schedule.json"))
        // пустое имя в манифесте = имя по умолчанию
        assertEquals(
            "https://route.web.app/schedule.json",
            ScheduleUpdateLogic.scheduleUrl(base, ""),
        )
    }

    @Test
    fun emptyBaseUrlDisablesUpdates() {
        assertNull(ScheduleUpdateLogic.scheduleUrl("", "schedule.json"))
        assertNull(ScheduleUpdateLogic.scheduleUrl("   ", "schedule.json"))
    }
}
