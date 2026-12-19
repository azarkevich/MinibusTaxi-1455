package by.azarkevich.minibustaxi.chertyazh.domain

import by.azarkevich.minibustaxi.chertyazh.data.Direction
import by.azarkevich.minibustaxi.chertyazh.data.DirectionStop
import by.azarkevich.minibustaxi.chertyazh.data.GeoPoint
import by.azarkevich.minibustaxi.chertyazh.data.Schedule
import by.azarkevich.minibustaxi.chertyazh.data.Stop
import by.azarkevich.minibustaxi.chertyazh.data.Trip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class ScheduleLogicTest {

    private val a = Stop("a", "А", 53.9000, 27.6000)
    private val b = Stop("b", "Б", 53.9100, 27.6100)
    private val c = Stop("c", "В", 53.9200, 27.6200)

    private fun trip(id: String, variant: String, times: List<String>) = Trip(
        id = id,
        variant = variant,
        departure = LocalTime.parse(times.first()),
        arrival = LocalTime.parse(times.last()),
        times = times.map(LocalTime::parse),
    )

    private fun direction(id: String, stops: List<Stop>, trips: List<Trip>) = Direction(
        id = id,
        name = "А → В",
        towards = "В",
        stops = stops.map { DirectionStop(it.id, it.name, it.lat, it.lon) },
        trips = trips,
    )

    private val schedule = Schedule(
        title = "тест",
        notes = emptyList(),
        days = null,
        stops = listOf(a, b, c),
        directions = listOf(
            direction(
                "dir-1", listOf(a, b, c),
                listOf(
                    trip("1-0700", "1", listOf("07:00", "07:10", "07:20")),
                    trip("1-0900", "1", listOf("09:00", "09:10", "09:20")),
                ),
            ),
            direction(
                "dir-2", listOf(c, b, a),
                listOf(trip("3-0800", "3", listOf("08:00", "08:10", "08:20"))),
            ),
        ),
    )

    @Test
    fun departuresFilterPastAndSortByTime() {
        val result = ScheduleLogic.departuresAt(schedule, "b", LocalTime.parse("07:05"))
        assertEquals(listOf("07:10", "08:10", "09:10"), result.map { it.time.toString() })
        assertEquals(5, result.first().minutesUntil)
        assertEquals(0, result.first().dayOffset)
    }

    @Test
    fun stopWithoutDirectionsGivesNothing() {
        val d = Stop("d", "Г", null, null)
        val withD = schedule.copy(stops = schedule.stops + d)
        assertTrue(ScheduleLogic.departuresAt(withD, "d", LocalTime.parse("07:00")).isEmpty())
    }

    @Test
    fun afterLastTripReturnsTomorrow() {
        val result = ScheduleLogic.departuresAt(schedule, "b", LocalTime.parse("23:00"), limit = 2)
        assertEquals(2, result.size)
        assertTrue(result.all { it.dayOffset == 1 })
        // завтра первым через «б» идёт рейс 07:00 направления dir-1 (на остановке b — 07:10)
        assertEquals("07:10", result.first().time.toString())
        assertEquals(430, result.first().minutesUntil)
    }

    @Test
    fun pastDeparturesInsideLookBackWindowAreKept() {
        // 07:10 уже ушёл 2 минуты назад, но окно в 10 минут его показывает.
        val result = ScheduleLogic.departuresAt(
            schedule, "b", LocalTime.parse("07:12"), lookBackMinutes = 10,
        )
        assertEquals(listOf("07:10", "08:10", "09:10"), result.map { it.time.toString() })
        assertTrue(result.first().hasDeparted)
        assertEquals(-2, result.first().minutesUntil)
        assertFalse(result[1].hasDeparted)
    }

    @Test
    fun pastDeparturesOutsideLookBackWindowAreHidden() {
        val result = ScheduleLogic.departuresAt(
            schedule, "b", LocalTime.parse("07:12"), lookBackMinutes = 1,
        )
        assertEquals(listOf("08:10", "09:10"), result.map { it.time.toString() })
    }

    @Test
    fun lastPastDepartureStaysBeforeTomorrow() {
        // Впереди сегодня рейсов нет: ушедший 09:10 остаётся первым, дальше — завтра.
        val result = ScheduleLogic.departuresAt(
            schedule, "b", LocalTime.parse("09:15"), limit = 3, lookBackMinutes = 30,
        )
        assertEquals(listOf("09:10", "07:10", "08:10"), result.map { it.time.toString() })
        assertEquals(listOf(0, 1, 1), result.map { it.dayOffset })
        assertTrue(result.first().hasDeparted)
    }

    @Test
    fun lookBackDoesNotWrapToPreviousDay() {
        // В 00:05 «10 минут назад» — это полночь, а не 23:55 прошлого дня.
        val result = ScheduleLogic.departuresAt(
            schedule, "b", LocalTime.parse("00:05"), lookBackMinutes = 10,
        )
        assertEquals(listOf("07:10", "08:10", "09:10"), result.map { it.time.toString() })
        assertTrue(result.all { it.dayOffset == 0 })
    }

    @Test
    fun departuresOnlyForRequestedDirection() {
        val result = ScheduleLogic.departuresAt(
            schedule, "b", LocalTime.parse("07:05"), directionId = "dir-2",
        )
        assertEquals(listOf("08:10"), result.map { it.time.toString() })
        assertTrue(result.all { it.direction.id == "dir-2" })
    }

    @Test
    fun nearestStopByDistance() {
        val nearest = ScheduleLogic.nearestStop(schedule, GeoPoint(53.905, 27.605))
        assertNotNull(nearest)
        assertEquals("a", nearest!!.first.id)
    }

    @Test
    fun stopsWithoutCoordinatesAreIgnored() {
        val far = Stop("far", "Далёкая", null, null)
        val withFar = schedule.copy(stops = schedule.stops + far)
        val nearest = ScheduleLogic.nearestStop(withFar, GeoPoint(53.905, 27.605))
        assertEquals("a", nearest!!.first.id)
    }

    @Test
    fun distanceIsPlausible() {
        // 0.01° по широте и долготе на широте 53° — примерно 1.3 км
        val d = ScheduleLogic.distanceMeters(53.90, 27.60, 53.91, 27.61)
        assertTrue("получилось $d м", d in 1200..1500)
    }

    @Test
    fun unknownStopIndexIsMinusOne() {
        assertEquals(-1, schedule.directions.first().stopIndex("zzz"))
    }

    @Test
    fun terminalArrivalsHiddenByDefault() {
        // «c» — последняя в dir-1 (там только приезд) и первая в dir-2.
        // По умолчанию конечный пункт не показывается.
        val hidden = ScheduleLogic.departuresAt(schedule, "c", LocalTime.parse("07:00"))
        assertEquals(listOf("08:00"), hidden.map { it.time.toString() })
    }

    @Test
    fun terminalArrivalsShownWhenEnabled() {
        val shown = ScheduleLogic.departuresAt(
            schedule, "c", LocalTime.parse("07:00"), showTerminal = true,
        )
        assertEquals(listOf("07:20", "08:00", "09:20"), shown.map { it.time.toString() })
    }

    @Test
    fun matchesQueryIgnoresCaseYoAndSpaces() {
        assertTrue(ScheduleLogic.matchesQuery("Рынок \"Уручье-3\"", "уручье"))
        assertTrue(ScheduleLogic.matchesQuery("Рынок \"Уручье-3\"", "УРУЧЬЕ"))
        assertTrue(ScheduleLogic.matchesQuery("Боровляны-2", "  боров  "))
        assertTrue(ScheduleLogic.matchesQuery("Ёлки", "елки"))
        assertTrue(ScheduleLogic.matchesQuery("Боровая", ""))
        assertFalse(ScheduleLogic.matchesQuery("Боровая", "уручье"))
    }

    @Test
    fun intermediateStopUnaffectedByTerminalFilter() {
        val shown = ScheduleLogic.departuresAt(schedule, "b", LocalTime.parse("07:00"), showTerminal = false)
        assertEquals(listOf("07:10", "08:10", "09:10"), shown.map { it.time.toString() })
    }
}
