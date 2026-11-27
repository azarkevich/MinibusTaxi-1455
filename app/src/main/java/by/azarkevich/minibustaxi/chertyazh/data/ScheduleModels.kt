package by.azarkevich.minibustaxi.chertyazh.data

import java.time.LocalTime

/**
 * Модели соответствуют schedule.json (schemaVersion 1).
 * Времена хранятся уже разобранными в [LocalTime] — это дешевле, чем парсить строки на каждый кадр.
 */

/** Остановка в общем справочнике. */
data class Stop(
    val id: String,
    val name: String,
    val lat: Double?,
    val lon: Double?,
    val osm: String? = null,
    val osmName: String? = null,
    val osmRef: String? = null,
)

/** Остановка в составе конкретного направления: у неё может быть своя точка (другая сторона дороги). */
data class DirectionStop(
    val id: String,
    val name: String,
    val lat: Double?,
    val lon: Double?,
    val osm: String? = null,
)

/** Один рейс. [times] параллелен списку остановок направления. */
data class Trip(
    val id: String,
    val variant: String,
    val departure: LocalTime,
    val arrival: LocalTime,
    val times: List<LocalTime>,
)

data class Direction(
    val id: String,
    val name: String,
    /** Конечная, к которой едет направление: «Великий Лес» или «Чертяж». */
    val towards: String,
    val stops: List<DirectionStop>,
    val trips: List<Trip>,
) {
    /** Индекс остановки в маршруте или -1, если её здесь нет. */
    fun stopIndex(stopId: String): Int = stops.indexOfFirst { it.id == stopId }
}

data class Schedule(
    val title: String,
    val notes: List<String>,
    val days: String?,
    val stops: List<Stop>,
    val directions: List<Direction>,
    /**
     * Версия содержимого из data/schedule.json. По ней сравнивается встроенная
     * копия с той, что лежит на Firebase Hosting; [by.azarkevich.minibustaxi.chertyazh.data.ScheduleUpdater]
     * скачивает файл только если версия на сервере выше.
     */
    val revision: Int = 0,
) {
    val stopsById: Map<String, Stop> = stops.associateBy { it.id }

    /** Номера карт (машин), встречающихся в расписании, по возрастанию. */
    val cardNumbers: List<String> =
        directions.flatMap { dir -> dir.trips.map { it.variant } }.distinct().sorted()
}

/** Широта/долгота. Своя пара координат, чтобы не тащить Play Services ради двух чисел. */
data class GeoPoint(val lat: Double, val lon: Double)
