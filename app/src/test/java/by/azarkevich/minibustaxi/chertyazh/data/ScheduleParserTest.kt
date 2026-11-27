package by.azarkevich.minibustaxi.chertyazh.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalTime

class ScheduleParserTest {

    private val json = """
        {
          "schemaVersion": 1,
          "meta": {
            "title": "Тест",
            "updated": "2026-11-27",
            "days": null,
            "notes": ["примечание"]
          },
          "stops": {
            "a": {"id": "a", "name": "Чертяж", "lat": 54.031436, "lon": 27.633395,
                  "osm": "node/1", "osmName": "Чарцяж", "osmRef": null},
            "b": {"id": "b", "name": "Почтовая", "lat": 53.9437, "lon": 27.7081}
          },
          "directions": [
            {
              "id": "dir-1",
              "name": "Чертяж → Великий Лес",
              "stops": [
                {"id": "a", "name": "Чертяж", "lat": 54.031436, "lon": 27.633395},
                {"id": "b", "name": "Почтовая", "lat": 53.9437, "lon": 27.7081}
              ],
              "trips": [
                {"id": "1-0650", "variant": "1", "departure": "06:50", "arrival": "07:39",
                 "durationMinutes": 49, "times": ["06:50", "07:39"]}
              ]
            }
          ]
        }
    """.trimIndent()

    @Test
    fun parsesMetaStopsAndDirections() {
        val schedule = ScheduleParser.parse(json)

        assertEquals("Тест", schedule.title)
        assertNull(schedule.days)
        assertEquals(listOf("примечание"), schedule.notes)

        assertEquals(2, schedule.stops.size)
        val chertyazh = schedule.stopsById.getValue("a")
        assertEquals("Чертяж", chertyazh.name)
        assertEquals(54.031436, chertyazh.lat!!, 1e-9)
        assertEquals("node/1", chertyazh.osm)
        assertNull(chertyazh.osmRef)
        assertNull(schedule.stopsById.getValue("b").osm)

        val direction = schedule.directions.single()
        assertEquals("Великий Лес", direction.towards)
        assertEquals(2, direction.stops.size)
        assertEquals(LocalTime.parse("06:50"), direction.trips.single().departure)
        assertEquals(LocalTime.parse("07:39"), direction.trips.single().times.last())
    }

    @Test
    fun updatedDateIsParsedAndDefaultsToNull() {
        assertEquals("2026-11-27", ScheduleParser.parse(json).updated)
        assertNull(ScheduleParser.parse(json.replace("\"updated\": \"2026-11-27\",", "")).updated)
    }

    @Test
    fun stopIndexIsResolvedById() {
        val direction = ScheduleParser.parse(json).directions.single()
        assertEquals(1, direction.stopIndex("b"))
        assertEquals(-1, direction.stopIndex("zzz"))
    }
}
