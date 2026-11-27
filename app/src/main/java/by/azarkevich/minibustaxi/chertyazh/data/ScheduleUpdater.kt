package by.azarkevich.minibustaxi.chertyazh.data

import android.content.Context
import by.azarkevich.minibustaxi.chertyazh.BuildConfig
import by.azarkevich.minibustaxi.chertyazh.domain.ScheduleUpdateLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** Чем закончилась проверка обновления. */
sealed interface ScheduleUpdateResult {
    /** Адрес хостинга не задан в local.properties — обновление выключено. */
    data object Disabled : ScheduleUpdateResult
    data object UpToDate : ScheduleUpdateResult
    data class Applied(
        val schedule: Schedule,
        val fromHash: String,
        val toHash: String,
    ) : ScheduleUpdateResult
    data class Failed(val reason: String) : ScheduleUpdateResult
}

/**
 * Проверка расписания на Firebase Hosting.
 *
 * Схема «маленький файл + большой файл»: version.json (сотни байт) читается
 * при запуске с If-None-Match — неизменившийся файл приходит как 304 без тела.
 * schedule.json скачивается, только если версия в манифесте новее текущей,
 * и перед сохранением сверяется с sha256 из манифеста и разбирается парсером.
 */
class ScheduleUpdater(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("schedule_update", Context.MODE_PRIVATE)
    private val baseUrl = BuildConfig.SCHEDULE_BASE_URL.trim()

    suspend fun check(currentHash: String): ScheduleUpdateResult = withContext(Dispatchers.IO) {
        if (baseUrl.isEmpty()) return@withContext ScheduleUpdateResult.Disabled
        try {
            fetchUpdate(currentHash)
        } catch (e: Exception) {
            ScheduleUpdateResult.Failed(e.describe())
        }
    }

    private fun fetchUpdate(currentHash: String): ScheduleUpdateResult {
        val manifestUrl = ScheduleUpdateLogic.scheduleUrl(baseUrl, "version.json")
            ?: return ScheduleUpdateResult.Failed("некорректный адрес хостинга")
        val manifestResponse = get(manifestUrl, useEtag = true)
        if (manifestResponse.notModified) return ScheduleUpdateResult.UpToDate
        if (manifestResponse.code != HttpURLConnection.HTTP_OK) {
            return ScheduleUpdateResult.Failed("version.json: HTTP ${manifestResponse.code}")
        }
        val manifestBody = manifestResponse.body
            ?: return ScheduleUpdateResult.Failed("version.json: пустой ответ")
        val manifest = ScheduleManifest.parse(manifestBody.toString(Charsets.UTF_8))

        if (!ScheduleUpdateLogic.hashDiffers(manifest.hash, currentHash)) {
            rememberEtag(manifestResponse)
            return ScheduleUpdateResult.UpToDate
        }

        val scheduleUrl = ScheduleUpdateLogic.scheduleUrl(baseUrl, manifest.file)
            ?: return ScheduleUpdateResult.Failed("некорректное имя файла в манифесте")
        val fileResponse = get(scheduleUrl)
        val bytes = fileResponse.body
        if (fileResponse.code != HttpURLConnection.HTTP_OK || bytes == null) {
            return ScheduleUpdateResult.Failed("${manifest.file}: HTTP ${fileResponse.code}")
        }
        if (!ScheduleUpdateLogic.hashMatches(manifest.hash, bytes)) {
            return ScheduleUpdateResult.Failed("sha256 не совпал с манифестом")
        }
        val schedule = runCatching { ScheduleParser.parse(bytes.toString(Charsets.UTF_8)) }
            .getOrElse { return ScheduleUpdateResult.Failed("разбор: ${it.describe()}") }
        if (!ScheduleStore.writeCached(appContext, bytes)) {
            return ScheduleUpdateResult.Failed("не удалось сохранить файл")
        }
        // ETag запоминаем только после успеха: если скачивание большого файла
        // сорвалось, следующий запуск должен снова увидеть манифест (200),
        // а не получить 304 «ничего не изменилось» и остаться со старым кешем.
        rememberEtag(manifestResponse)
        return ScheduleUpdateResult.Applied(schedule, fromHash = currentHash, toHash = manifest.hash)
    }

    private fun rememberEtag(response: Response) {
        response.etag?.let {
            prefs.edit()
                .putString(KEY_ETAG, it)
                .putInt(KEY_ETAG_VERSION_CODE, BuildConfig.VERSION_CODE)
                .apply()
        }
    }

    /**
     * ETag действителен только для версии приложения, которая его получила.
     * После обновления APK встроенная копия могла измениться, и ответ 304
     * скрыл бы от нас серверный файл; поэтому тогда манифест запрашивается
     * заново, без If-None-Match.
     */
    private fun etagForCurrentApp(): String? =
        if (prefs.getInt(KEY_ETAG_VERSION_CODE, -1) == BuildConfig.VERSION_CODE) {
            prefs.getString(KEY_ETAG, null)
        } else {
            null
        }

    private data class Response(
        val code: Int,
        val body: ByteArray?,
        val etag: String?,
        val notModified: Boolean,
    )

    /** @param useEtag условный GET с сохранённым ETag — только для version.json. */
    private fun get(url: String, useEtag: Boolean = false): Response {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("Accept", "application/json")
            if (useEtag) {
                etagForCurrentApp()?.let {
                    connection.setRequestProperty("If-None-Match", it)
                }
            }
            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_NOT_MODIFIED) {
                return Response(code, body = null, etag = null, notModified = true)
            }
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.use { it.readBytes() }
            return Response(code, body, connection.getHeaderField("ETag"), notModified = false)
        } finally {
            connection.disconnect()
        }
    }

    private fun Throwable.describe(): String =
        (message ?: javaClass.simpleName).take(120)

    private companion object {
        const val KEY_ETAG = "version_etag"
        const val KEY_ETAG_VERSION_CODE = "version_etag_app_version"
        const val CONNECT_TIMEOUT_MS = 5_000
        const val READ_TIMEOUT_MS = 10_000
    }
}
