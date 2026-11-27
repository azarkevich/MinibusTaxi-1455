package by.azarkevich.minibustaxi.chertyazh.data

import android.content.Context
import java.io.File

/**
 * Файлы расписания: встроенная копия в assets и скачанная с Firebase в filesDir.
 *
 * Скачанная копия пишется через временный файл и rename: если запись оборвётся
 * (нет места, процесс убили), на месте кеша не окажется половины JSON.
 */
object ScheduleStore {

    private const val ASSET_NAME = "schedule.json"
    private const val CACHED_NAME = "schedule-cached.json"
    private const val TMP_NAME = "schedule-cached.json.tmp"

    fun readBundled(context: Context): String =
        context.assets.open(ASSET_NAME).bufferedReader().use { it.readText() }

    fun readCached(context: Context): String? =
        cachedFile(context).takeIf { it.isFile }?.readText()

    /** @return false, если записать не удалось (место, права, оборванный rename). */
    fun writeCached(context: Context, bytes: ByteArray): Boolean = runCatching {
        val tmp = File(context.filesDir, TMP_NAME)
        val target = cachedFile(context)
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            // renameTo не перезаписывает файл на всех файловых системах.
            target.delete()
            if (!tmp.renameTo(target)) return false
        }
        true
    }.getOrDefault(false)

    fun clearCached(context: Context) {
        cachedFile(context).delete()
    }

    private fun cachedFile(context: Context): File =
        File(context.filesDir, CACHED_NAME)
}
