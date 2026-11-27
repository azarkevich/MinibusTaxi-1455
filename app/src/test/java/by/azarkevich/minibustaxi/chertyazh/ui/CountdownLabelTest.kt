package by.azarkevich.minibustaxi.chertyazh.ui

import by.azarkevich.minibustaxi.chertyazh.data.Direction
import by.azarkevich.minibustaxi.chertyazh.data.Trip
import by.azarkevich.minibustaxi.chertyazh.domain.Departure
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class CountdownLabelTest {

    private fun departure(minutesUntil: Int, dayOffset: Int = 0) = Departure(
        direction = Direction("d", "А → Б", "Б", emptyList(), emptyList()),
        trip = Trip("t", "1", LocalTime.NOON, LocalTime.NOON, emptyList()),
        stopIndex = 0,
        time = LocalTime.NOON,
        minutesUntil = minutesUntil,
        dayOffset = dayOffset,
    )

    @Test
    fun lessThanHourShowsMinutesOnly() {
        assertEquals("10 мин", countdownLabel(departure(10)))
        assertEquals("59 мин", countdownLabel(departure(59)))
    }

    @Test
    fun wholeHourShowsHoursOnly() {
        assertEquals("1 ч", countdownLabel(departure(60)))
    }

    @Test
    fun hoursAndMinutes() {
        assertEquals("1 ч 25 мин", countdownLabel(departure(85)))
    }

    @Test
    fun tomorrowAndNow() {
        assertEquals("завтра", countdownLabel(departure(600, dayOffset = 1)))
        assertEquals("сейчас", countdownLabel(departure(0)))
    }

    @Test
    fun departedShowsMinutesAgo() {
        assertEquals("5 мин назад", countdownLabel(departure(-5)))
        assertEquals("30 мин назад", countdownLabel(departure(-30)))
    }
}
