package by.azarkevich.minibustaxi.chertyazh.domain

import by.azarkevich.minibustaxi.chertyazh.data.Direction
import by.azarkevich.minibustaxi.chertyazh.data.GeoPoint
import by.azarkevich.minibustaxi.chertyazh.data.Schedule
import by.azarkevich.minibustaxi.chertyazh.data.Stop
import by.azarkevich.minibustaxi.chertyazh.data.Trip
import java.time.Duration
import java.time.LocalTime
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Рейс в применении к конкретной остановке. */
data class Departure(
    val direction: Direction,
    val trip: Trip,
    val stopIndex: Int,
    val time: LocalTime,
    val minutesUntil: Int,
    /** 0 — сегодня, 1 — завтра. */
    val dayOffset: Int,
) {
    /** Рейс уже ушёл: попал в «прошлое окно» и показывается приглушённо. */
    val hasDeparted: Boolean get() = minutesUntil < 0
}

/**
 * Вся логика «что дальше придёт» — чистые функции без Android,
 * поэтому покрывается обычными JUnit-тестами.
 */
object ScheduleLogic {

    /**
     * Ближайшие рейсы через остановку в обе стороны, начиная с [now].
     * Рейсы, ушедшие не более [lookBackMinutes] назад, тоже попадают в список
     * (у них [Departure.minutesUntil] отрицательный и отрисовка приглушена) —
     * так видно, что маршрутка только что ушла.
     * Если сегодня рейсов впереди больше нет, к ушедшим добавляются первые
     * рейсы завтрашнего дня.
     *
     * Если задан [directionId], учитывается только это направление — например,
     * чтобы показать ближайшие рейсы в каждую сторону отдельно.
     *
     * По умолчанию ([showTerminal] = false) не учитываются направления, для
     * которых остановка — последняя: там рейс приезжает, а не отправляется.
     */
    fun departuresAt(
        schedule: Schedule,
        stopId: String,
        now: LocalTime,
        limit: Int = Int.MAX_VALUE,
        includeTomorrow: Boolean = true,
        showTerminal: Boolean = false,
        lookBackMinutes: Int = 0,
        directionId: String? = null,
    ): List<Departure> {
        val today = departuresOn(
            schedule, stopId, now, dayOffset = 0, showTerminal = showTerminal,
            lookBackMinutes = lookBackMinutes, directionId = directionId,
        )
        if (!includeTomorrow || today.any { !it.hasDeparted }) return today.take(limit)
        val tomorrow = departuresOn(
            schedule, stopId, LocalTime.MIDNIGHT, dayOffset = 1, showTerminal = showTerminal,
            directionId = directionId,
        )
        // Ушедшие сегодняшние рейсы остаются первыми, завтрашние идут после них.
        val result = today.toMutableList()
        result += tomorrow.take((limit - result.size).coerceAtLeast(0))
        return result
    }

    /** Остановка — конечная этого направления (последняя в списке). */
    fun isTerminal(direction: Direction, index: Int): Boolean =
        index >= 0 && index == direction.stops.lastIndex

    private fun departuresOn(
        schedule: Schedule,
        stopId: String,
        after: LocalTime,
        dayOffset: Int,
        showTerminal: Boolean,
        lookBackMinutes: Int = 0,
        directionId: String? = null,
    ): List<Departure> = schedule.directions
        .filter { directionId == null || it.id == directionId }
        .flatMap { dir ->
        val index = dir.stopIndex(stopId)
        // Расписание не переходит через полночь: в 00:05 «10 минут назад» —
        // это не 23:55, поэтому окно не заворачивается на предыдущий день.
        val wrapped = after.minusMinutes(lookBackMinutes.toLong())
        val since = if (wrapped > after) LocalTime.MIDNIGHT else wrapped
        if (index < 0 || (!showTerminal && isTerminal(dir, index))) {
            emptyList()
        } else {
            dir.trips.mapNotNull { trip ->
                val time = trip.times.getOrNull(index) ?: return@mapNotNull null
                if (time < since) {
                    null
                } else {
                    Departure(
                        direction = dir,
                        trip = trip,
                        stopIndex = index,
                        time = time,
                        minutesUntil = Duration.between(after, time).toMinutes().toInt(),
                        dayOffset = dayOffset,
                    )
                }
            }
        }
    }.sortedWith(compareBy({ it.time }, { it.direction.id }))

    /**
     * Совпадение названия остановки с запросом фильтра: без учёта регистра,
     * «ё» приравнена к «е», лишние пробелы по краям не мешают.
     * Пустой запрос совпадает со всем.
     */
    fun matchesQuery(name: String, query: String): Boolean {
        val q = normalizeName(query)
        return q.isEmpty() || normalizeName(name).contains(q)
    }

    private fun normalizeName(value: String): String =
        value.lowercase().replace('ё', 'е').trim()

    /** Ближайшая остановка к точке (только те, у которых есть координаты). */
    fun nearestStop(schedule: Schedule, point: GeoPoint): Pair<Stop, Int>? =
        schedule.stops
            .asSequence()
            .mapNotNull { stop ->
                val lat = stop.lat ?: return@mapNotNull null
                val lon = stop.lon ?: return@mapNotNull null
                stop to distanceMeters(point.lat, point.lon, lat, lon)
            }
            .minByOrNull { it.second }

    /** Расстояние по большому кругу, метры. */
    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Int {
        val r = 6_371_000.0
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dPhi = Math.toRadians(lat2 - lat1)
        val dLambda = Math.toRadians(lon2 - lon1)
        val a = sin(dPhi / 2) * sin(dPhi / 2) +
            cos(phi1) * cos(phi2) * sin(dLambda / 2) * sin(dLambda / 2)
        return (2 * r * asin(min(1.0, sqrt(a)))).toInt()
    }
}
