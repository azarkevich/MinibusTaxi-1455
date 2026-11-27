package by.azarkevich.minibustaxi.chertyazh.data

import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScheduleManifestTest {

    private val hash = "a".repeat(64)

    @Test
    fun parsesFullManifest() {
        val manifest = ScheduleManifest.parse(
            """
            {"hash": "$hash", "updated": "2026-11-27", "file": "schedule.json"}
            """.trimIndent(),
        )

        assertEquals(hash, manifest.hash)
        assertEquals("2026-11-27", manifest.updated)
        assertEquals("schedule.json", manifest.file)
    }

    @Test
    fun lowercasesHashAndDefaultsOptionalFields() {
        val manifest = ScheduleManifest.parse("""{"hash": "${hash.uppercase()}", "updated": null}""")

        assertEquals(hash, manifest.hash)
        assertNull(manifest.updated)
        assertEquals(ScheduleManifest.DEFAULT_FILE, manifest.file)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsJsonWithoutHash() {
        ScheduleManifest.parse("""{"file": "schedule.json"}""")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMalformedHash() {
        ScheduleManifest.parse("""{"hash": "abc"}""")
    }

    @Test(expected = JSONException::class)
    fun rejectsInvalidJson() {
        ScheduleManifest.parse("not json")
    }
}
