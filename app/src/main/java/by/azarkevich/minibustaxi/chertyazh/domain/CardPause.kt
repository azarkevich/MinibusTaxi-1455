package by.azarkevich.minibustaxi.chertyazh.domain

import java.time.LocalDate

/**
 * Какие карты (машины) пользователь пометил неработающими и на какой день.
 *
 * Пометка живёт до конца дня: на другой дате набор считается пустым, даже если
 * в настройках осталось вчерашнее значение. Так «карта сошла с линии» не
 * тянется на следующий день, но и сбрасывается явным переключением.
 */
data class CardPause(
    val day: LocalDate? = null,
    val cards: Set<String> = emptySet(),
) {

    /** Номера карт, неработающих в этот день. */
    fun brokenOn(today: LocalDate): Set<String> = if (day == today) cards else emptySet()

    /** Новая пометка: [working] = true снимает карту с паузы, false — ставит. */
    fun withCard(variant: String, working: Boolean, today: LocalDate): CardPause {
        val next = brokenOn(today).toMutableSet()
        if (working) next.remove(variant) else next.add(variant)
        return CardPause(day = today, cards = next)
    }
}
