package by.azarkevich.minibustaxi.chertyazh.data

import android.content.Context
import by.azarkevich.minibustaxi.chertyazh.BuildConfig
import java.io.File

/**
 * Файлы расписания: встроенная копия в assets и скачанная с Firebase в filesDir.
 *
 * Скачанная копия пишется через временный файл и rename: если запись оборвётся
 * (нет места, процесс убили), на месте кеша не окажется половины JSON.
 *
 * У хэша нет порядка, поэтому кеш помечается versionCode приложения: после
 * обновления APK скачанный файл может быть старше новой встроенной копии,
 * и доверять ему нельзя.
 */
object ScheduleStore {

    private const val ASSET_NAME = "schedule.json"
    private const val CACHED_NAME = "schedule-cached.json"
    private const val TMP_NAME = "schedule-cached.json.tmp"
    private const val PREFS_NAME = "schedule_cache"
    private const val KEY_VERSION_CODE = "app_version_code"

    fun readBundled(context: Context): ByteArray =
        context.assets.open(ASSET_NAME).use { it.readBytes() }

    fun readCached(context: Context): ByteArray? {
        val file = cachedFile(context)
        if (!file.isFile) return null
        return runCatching { file.readBytes() }.getOrNull()
    }

    /** Кеш записан той же версией приложения, которая сейчас запущена. */
    fun isCacheForCurrentApp(context: Context): Boolean =
        prefs(context).getInt(KEY_VERSION_CODE, -1) == BuildConfig.VERSION_CODE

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
        prefs(context).edit().putInt(KEY_VERSION_CODE, BuildConfig.VERSION_CODE).apply()
        true
    }.getOrDefault(false)

    fun clearCached(context: Context) {
        cachedFile(context).delete()
        prefs(context).edit().remove(KEY_VERSION_CODE).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun cachedFile(context: Context): File =
        File(context.filesDir, CACHED_NAME)
}
