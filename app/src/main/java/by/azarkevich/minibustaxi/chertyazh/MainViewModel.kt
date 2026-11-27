package by.azarkevich.minibustaxi.chertyazh

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import by.azarkevich.minibustaxi.chertyazh.data.GeoPoint
import by.azarkevich.minibustaxi.chertyazh.data.Schedule
import by.azarkevich.minibustaxi.chertyazh.data.ScheduleRepository
import by.azarkevich.minibustaxi.chertyazh.data.ScheduleSource
import by.azarkevich.minibustaxi.chertyazh.data.ScheduleUpdateResult
import by.azarkevich.minibustaxi.chertyazh.data.ScheduleUpdater
import by.azarkevich.minibustaxi.chertyazh.data.SettingsStore
import by.azarkevich.minibustaxi.chertyazh.domain.CardPause
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Какая копия расписания сейчас на экране — для «О приложении». */
data class ScheduleInfo(
    /** Полный sha256 файла; сравнение только по нему. */
    val hash: String,
    /** Дата правки расписания (YYYY-MM-DD) из meta.updated. */
    val updated: String?,
    val source: ScheduleSource,
) {
    /** Человеческая подпись: 8 символов хэша достаточно, чтобы отличить версии. */
    val shortHash: String get() = hash.take(8)
}

/** Сколько символов хэша отправлять в аналитику: полный 64-символьный там не нужен. */
private const val SHORT_HASH_IN_EVENTS = 12

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val initial = ScheduleRepository.load(application)

    private val _schedule = MutableStateFlow(initial.schedule)

    /**
     * Расписание: сразу встроенная копия (или скачанная раньше), затем
     * в фоне может прийти версия с Firebase Hosting.
     */
    val schedule: StateFlow<Schedule> = _schedule.asStateFlow()

    private val _scheduleInfo = MutableStateFlow(
        ScheduleInfo(
            hash = initial.hash,
            updated = initial.schedule.updated,
            source = initial.source,
        ),
    )

    /** Хэш, дата и источник текущего расписания — для экрана «О приложении». */
    val scheduleInfo: StateFlow<ScheduleInfo> = _scheduleInfo.asStateFlow()

    private val updater = ScheduleUpdater(application)

    init {
        Analytics.event(
            "schedule_source",
            "source" to initial.source.name.lowercase(),
            "hash" to initial.hash.take(SHORT_HASH_IN_EVENTS),
        )
        viewModelScope.launch {
            when (val result = updater.check(initial.hash)) {
                is ScheduleUpdateResult.Applied -> {
                    _schedule.value = result.schedule
                    _scheduleInfo.value = ScheduleInfo(
                        hash = result.toHash,
                        updated = result.schedule.updated,
                        source = ScheduleSource.CACHED,
                    )
                    Analytics.event(
                        "schedule_updated",
                        "from_hash" to result.fromHash.take(SHORT_HASH_IN_EVENTS),
                        "to_hash" to result.toHash.take(SHORT_HASH_IN_EVENTS),
                    )
                }

                is ScheduleUpdateResult.Failed -> Analytics.event(
                    "schedule_update_failed",
                    "reason" to result.reason,
                )

                ScheduleUpdateResult.UpToDate -> Analytics.event(
                    "schedule_check",
                    "result" to "up_to_date",
                    "hash" to initial.hash.take(SHORT_HASH_IN_EVENTS),
                )

                ScheduleUpdateResult.Disabled -> Analytics.event(
                    "schedule_check",
                    "result" to "disabled",
                )
            }
        }
    }

    private val settings = SettingsStore(application)

    private val _showTerminal = MutableStateFlow(settings.showTerminal)

    /** Показывать ли рейсы, для которых остановка — последняя (приезд). */
    val showTerminal: StateFlow<Boolean> = _showTerminal.asStateFlow()

    private val _cardPause = MutableStateFlow(settings.cardPause())

    /** Пометки «карта не работает» вместе с датой, на которую они сделаны. */
    val cardPause: StateFlow<CardPause> = _cardPause.asStateFlow()

    private val _favorites = MutableStateFlow(settings.favorites)

    /** Id избранных остановок (звёздочка в списке). */
    val favorites: StateFlow<Set<String>> = _favorites.asStateFlow()

    private val _location = MutableStateFlow<GeoPoint?>(null)
    val location: StateFlow<GeoPoint?> = _location.asStateFlow()

    private val tracker = LocationTracker(application) { point -> _location.value = point }

    fun hasPermission(): Boolean = tracker.hasPermission()

    fun onPermissionResult(granted: Boolean) {
        if (granted) tracker.start()
    }

    fun refreshLocation() = tracker.refresh()

    fun setShowTerminal(value: Boolean) {
        settings.showTerminal = value
        _showTerminal.value = value
        Analytics.event("show_terminal_toggle", "value" to value)
    }

    /** Добавить остановку в избранное или убрать из него. */
    fun toggleFavorite(stopId: String) {
        val wasFavorite = stopId in _favorites.value
        val next = _favorites.value.toMutableSet()
        if (!next.add(stopId)) next.remove(stopId)
        settings.favorites = next
        _favorites.value = next
        Analytics.event(
            "favorite_toggle",
            "stop_id" to stopId,
            "action" to if (wasFavorite) "removed" else "added",
        )
    }

    /** Пометить карту неработающей ([working] = false) или вернуть её в строй. */
    fun setCardWorking(variant: String, working: Boolean, today: LocalDate = LocalDate.now()) {
        val next = _cardPause.value.withCard(variant, working, today)
        settings.saveCardPause(next)
        _cardPause.value = next
        Analytics.event("card_working_toggle", "variant" to variant, "working" to working)
    }

    override fun onCleared() {
        tracker.stop()
        super.onCleared()
    }
}
