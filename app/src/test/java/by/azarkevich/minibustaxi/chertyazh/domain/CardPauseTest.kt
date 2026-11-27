package by.azarkevich.minibustaxi.chertyazh.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CardPauseTest {

    private val today = LocalDate.of(2026, 11, 26)

    @Test
    fun nothingIsBrokenByDefault() {
        assertTrue(CardPause().brokenOn(today).isEmpty())
    }

    @Test
    fun cardCanBeMarkedAndReturned() {
        val paused = CardPause().withCard("1", working = false, today)
        assertEquals(setOf("1"), paused.brokenOn(today))

        val both = paused.withCard("3", working = false, today)
        assertEquals(setOf("1", "3"), both.brokenOn(today))

        val back = both.withCard("1", working = true, today)
        assertEquals(setOf("3"), back.brokenOn(today))
    }

    @Test
    fun marksResetOnNextDay() {
        val paused = CardPause().withCard("1", working = false, today)
        assertTrue(paused.brokenOn(today.plusDays(1)).isEmpty())
    }

    @Test
    fun yesterdayMarksDoNotCarryOver() {
        val yesterday = CardPause(today.minusDays(1), setOf("1"))
        assertTrue(yesterday.brokenOn(today).isEmpty())

        // Новая пометка в новый день начинает набор заново.
        assertEquals(setOf("3"), yesterday.withCard("3", working = false, today).brokenOn(today))
    }
}
