package by.azarkevich.minibustaxi.chertyazh.data

import android.content.Context
import by.azarkevich.minibustaxi.chertyazh.domain.CardPause
import java.time.LocalDate

/**
 * Настройки пользователя в SharedPreferences — без отдельной зависимости.
 *
 * Пометки «карта не работает» хранятся вместе с датой: см. [CardPause].
 */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Переключатель «Показывать конечный пункт». По умолчанию выключен. */
    var showTerminal: Boolean
        get() = prefs.getBoolean(KEY_SHOW_TERMINAL, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_TERMINAL, value).apply()
        }

    /** Избранные остановки: id, выбранные звёздочкой. Живут до удаления. */
    var favorites: Set<String>
        get() = prefs.getStringSet(KEY_FAVORITES, emptySet()).orEmpty().toSet()
        set(value) {
            prefs.edit().putStringSet(KEY_FAVORITES, value).apply()
        }

    fun cardPause(): CardPause {
        val day = prefs.getString(KEY_PAUSE_DAY, null)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val cards = prefs.getStringSet(KEY_PAUSE_CARDS, emptySet()).orEmpty().toSet()
        return CardPause(day = day, cards = cards)
    }

    fun saveCardPause(pause: CardPause) {
        prefs.edit()
            .putString(KEY_PAUSE_DAY, pause.day?.toString())
            .putStringSet(KEY_PAUSE_CARDS, pause.cards)
            .apply()
    }

    private companion object {
        const val KEY_SHOW_TERMINAL = "show_terminal"
        const val KEY_FAVORITES = "favorite_stops"
        const val KEY_PAUSE_DAY = "card_pause_day"
        const val KEY_PAUSE_CARDS = "card_pause_cards"
    }
}
