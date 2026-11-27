package by.azarkevich.minibustaxi.chertyazh.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleUpdateLogicTest {

    private val hashA = ScheduleUpdateLogic.sha256Hex("schedule A".toByteArray())
    private val hashB = ScheduleUpdateLogic.sha256Hex("schedule B".toByteArray())

    @Test
    fun downloadsOnlyWhenHashesDiffer() {
        assertTrue(ScheduleUpdateLogic.hashDiffers(remoteHash = hashB, currentHash = hashA))
        assertFalse(ScheduleUpdateLogic.hashDiffers(remoteHash = hashA, currentHash = hashA))
        // регистр hex-символов не должен давать ложное обновление
        assertFalse(ScheduleUpdateLogic.hashDiffers(remoteHash = hashA.uppercase(), currentHash = hashA))
    }

    @Test
    fun sha256MatchesKnownVector() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            ScheduleUpdateLogic.sha256Hex("abc".toByteArray()),
        )
    }

    @Test
    fun hashMatchesRejectsMismatchAndBlank() {
        val bytes = "{}".toByteArray()
        val hash = ScheduleUpdateLogic.sha256Hex(bytes)

        assertTrue(ScheduleUpdateLogic.hashMatches(hash, bytes))
        assertTrue(ScheduleUpdateLogic.hashMatches(hash.uppercase(), bytes))
        assertFalse(ScheduleUpdateLogic.hashMatches("deadbeef", bytes))
        // пустой хэш — не «пропустить проверку», а ошибка манифеста
        assertFalse(ScheduleUpdateLogic.hashMatches("", bytes))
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
