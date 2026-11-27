package by.azarkevich.minibustaxi.chertyazh.data

import android.content.Context
import org.json.JSONObject
import java.time.LocalTime

/**
 * Разбор schedule.json.
 *
 * Используется org.json из Android SDK: для 30 рейсов этого достаточно, а
 * тянуть kotlinx.serialization ради одного файла — лишняя зависимость.
 * Разбор выделен в чистую функцию, чтобы его можно было тестировать на JVM.
 */
object ScheduleParser {

    fun parse(json: String): Schedule {
        val root = JSONObject(json)
        val meta = root.optJSONObject("meta")

        val stopsObj = root.getJSONObject("stops")
        val stops = stopsObj.keys().asSequence().map { id ->
            val o = stopsObj.getJSONObject(id)
            Stop(
                id = id,
                name = o.getString("name"),
                lat = o.optDoubleOrNull("lat"),
                lon = o.optDoubleOrNull("lon"),
                osm = o.optStringOrNull("osm"),
                osmName = o.optStringOrNull("osmName"),
                osmRef = o.optStringOrNull("osmRef"),
            )
        }.toList()

        val directionsJson = root.getJSONArray("directions")
        val directions = (0 until directionsJson.length()).map { i ->
            val d = directionsJson.getJSONObject(i)
            val name = d.getString("name")

            val stopsJson = d.getJSONArray("stops")
            val dirStops = (0 until stopsJson.length()).map { k ->
                val s = stopsJson.getJSONObject(k)
                DirectionStop(
                    id = s.getString("id"),
                    name = s.getString("name"),
                    lat = s.optDoubleOrNull("lat"),
                    lon = s.optDoubleOrNull("lon"),
                    osm = s.optStringOrNull("osm"),
                )
            }

            val tripsJson = d.getJSONArray("trips")
            val trips = (0 until tripsJson.length()).map { k ->
                val t = tripsJson.getJSONObject(k)
                val timesJson = t.getJSONArray("times")
                Trip(
                    id = t.getString("id"),
                    variant = t.getString("variant"),
                    departure = LocalTime.parse(t.getString("departure")),
                    arrival = LocalTime.parse(t.getString("arrival")),
                    times = (0 until timesJson.length()).map { LocalTime.parse(timesJson.getString(it)) },
                )
            }

            Direction(
                id = d.getString("id"),
                name = name,
                towards = name.substringAfter("→", name).trim(),
                stops = dirStops,
                trips = trips,
            )
        }

        return Schedule(
            title = meta?.optString("title").orEmpty(),
            notes = meta?.optJSONArray("notes")?.let { arr ->
                (0 until arr.length()).map { arr.getString(it) }
            }.orEmpty(),
            days = meta?.optStringOrNull("days"),
            stops = stops,
            directions = directions,
            revision = root.optInt("revision", 0),
        )
    }

    private fun JSONObject.optDoubleOrNull(key: String): Double? =
        if (has(key) && !isNull(key)) getDouble(key) else null

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (has(key) && !isNull(key)) getString(key) else null
}

/** Откуда взято расписание, с которым приложение стартовало. */
enum class ScheduleSource { BUNDLED, CACHED }

data class LoadedSchedule(val schedule: Schedule, val source: ScheduleSource)

/**
 * Что показывать при запуске: встроенную копию из assets или скачанную
 * с Firebase (если её [Schedule.revision] выше). Сеть здесь не трогается —
 * это делает [ScheduleUpdater] уже после старта.
 */
object ScheduleRepository {

    fun load(context: Context): LoadedSchedule {
        val bundled = parse(ScheduleStore.readBundled(context), "assets/schedule.json")
        // Битый кеш не должен мешать запуску: молча откатываемся на assets.
        val cached = ScheduleStore.readCached(context)?.let { text ->
            runCatching { ScheduleParser.parse(text) }.getOrNull()
        }
        return if (cached != null && cached.revision > bundled.revision) {
            LoadedSchedule(cached, ScheduleSource.CACHED)
        } else {
            LoadedSchedule(bundled, ScheduleSource.BUNDLED)
        }
    }

    private fun parse(text: String, where: String): Schedule =
        runCatching { ScheduleParser.parse(text) }
            .getOrElse { e -> throw IllegalStateException("Не удалось разобрать $where", e) }
}
