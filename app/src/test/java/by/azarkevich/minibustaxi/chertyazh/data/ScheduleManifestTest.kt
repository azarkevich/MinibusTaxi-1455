package by.azarkevich.minibustaxi.chertyazh.data

import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScheduleManifestTest {

    @Test
    fun parsesFullManifest() {
        val manifest = ScheduleManifest.parse(
            """
            {"version": 3, "updated": "2026-11-27",
             "sha256": "abc", "file": "schedule.json"}
            """.trimIndent(),
        )

        assertEquals(3, manifest.version)
        assertEquals("2026-11-27", manifest.updated)
        assertEquals("abc", manifest.sha256)
        assertEquals("schedule.json", manifest.file)
    }

    @Test
    fun defaultsMissingOptionalFields() {
        val manifest = ScheduleManifest.parse("""{"version": 1, "updated": null}""")

        assertEquals(1, manifest.version)
        assertNull(manifest.updated)
        assertNull(manifest.sha256)
        assertEquals(ScheduleManifest.DEFAULT_FILE, manifest.file)
    }

    @Test(expected = JSONException::class)
    fun rejectsJsonWithoutVersion() {
        ScheduleManifest.parse("""{"file": "schedule.json"}""")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonPositiveVersion() {
        ScheduleManifest.parse("""{"version": 0}""")
    }
}
