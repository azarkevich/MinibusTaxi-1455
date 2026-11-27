package by.azarkevich.minibustaxi.chertyazh.data

import by.azarkevich.minibustaxi.chertyazh.domain.ScheduleUpdateLogic
import org.json.JSONObject

/**
 * version.json на Firebase Hosting — «маленький файл», который приложение
 * проверяет при запуске. Большой schedule.json скачивается, только если
 * [version] больше уже установленной.
 *
 * Пример:
 * ```json
 * {"version": 3, "updated": "2026-11-27", "sha256": "…", "file": "schedule.json"}
 * ```
 * Файл собирает `tools/publish_schedule.py` из `data/schedule.json`.
 */
data class ScheduleManifest(
    val version: Int,
    val updated: String?,
    /** sha256 содержимого schedule.json в hex; null — не проверять. */
    val sha256: String?,
    /** Имя файла расписания на хостинге. */
    val file: String,
) {
    companion object {
        const val DEFAULT_FILE = ScheduleUpdateLogic.DEFAULT_FILE

        /** @throws org.json.JSONException если это не манифест; @throws IllegalArgumentException при неверной версии. */
        fun parse(json: String): ScheduleManifest {
            val root = JSONObject(json)
            val version = root.getInt("version")
            require(version > 0) { "version должна быть положительной" }
            return ScheduleManifest(
                version = version,
                updated = root.optStringOrNull("updated"),
                sha256 = root.optStringOrNull("sha256"),
                file = root.optStringOrNull("file") ?: DEFAULT_FILE,
            )
        }

        private fun JSONObject.optStringOrNull(key: String): String? =
            if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotEmpty() } else null
    }
}
