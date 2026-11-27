package by.azarkevich.minibustaxi.chertyazh.data

import by.azarkevich.minibustaxi.chertyazh.domain.ScheduleUpdateLogic
import org.json.JSONObject

/**
 * version.json на Firebase Hosting — «маленький файл», который приложение
 * проверяет при запуске. Большой schedule.json скачивается, только если
 * [hash] отличается от sha256 локальной копии.
 *
 * Пример:
 * ```json
 * {"hash": "8e279e…", "updated": "2026-11-27", "file": "schedule.json"}
 * ```
 * Файл собирает `tools/publish_schedule.py` из `data/schedule.json`.
 */
data class ScheduleManifest(
    /** sha256 содержимого schedule.json в hex — обязателен. */
    val hash: String,
    /** Дата правки расписания из источника, для показа в интерфейсе. */
    val updated: String?,
    /** Имя файла расписания на хостинге. */
    val file: String,
) {
    companion object {
        const val DEFAULT_FILE = ScheduleUpdateLogic.DEFAULT_FILE

        private val SHA256 = Regex("[0-9a-fA-F]{64}")

        /** @throws org.json.JSONException если это не JSON; @throws IllegalArgumentException если нет корректного hash. */
        fun parse(json: String): ScheduleManifest {
            val root = JSONObject(json)
            val hash = optStringOrNull(root, "hash")
            require(hash != null && SHA256.matches(hash)) {
                "hash: нужен sha256 в hex (64 символа)"
            }
            return ScheduleManifest(
                hash = hash.lowercase(),
                updated = optStringOrNull(root, "updated"),
                file = optStringOrNull(root, "file") ?: DEFAULT_FILE,
            )
        }

        private fun optStringOrNull(root: JSONObject, key: String): String? =
            if (root.has(key) && !root.isNull(key)) root.optString(key).takeIf { it.isNotEmpty() } else null
    }
}
