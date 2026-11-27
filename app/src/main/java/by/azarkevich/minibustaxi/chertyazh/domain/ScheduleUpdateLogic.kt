package by.azarkevich.minibustaxi.chertyazh.domain

import java.security.MessageDigest

/**
 * Решения по обновлению расписания — чистые функции без Android и сети,
 * поэтому проверяются юнит-тестами на JVM.
 */
object ScheduleUpdateLogic {

    const val DEFAULT_FILE = "schedule.json"

    /** Скачивать большой файл нужно только если версия на сервере строго новее. */
    fun shouldDownload(remoteRevision: Int, currentRevision: Int): Boolean =
        remoteRevision > currentRevision

    /** sha256 в нижнем hex. */
    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }

    /** Пустой или отсутствующий хеш в манифесте означает «не проверять». */
    fun hashMatches(expected: String?, bytes: ByteArray): Boolean =
        expected.isNullOrBlank() || sha256Hex(bytes).equals(expected.trim(), ignoreCase = true)

    /**
     * Адрес файла расписания. Имя приходит из манифеста, то есть из сети,
     * поэтому пропускаем только простое имя файла: без схемы, слэшей и «..».
     *
     * @return null, если адрес собрать нельзя (пустой baseUrl или подозрительное имя).
     */
    fun scheduleUrl(baseUrl: String, file: String?): String? {
        val base = baseUrl.trim().trimEnd('/')
        if (base.isEmpty()) return null
        val name = file?.trim().takeUnless { it.isNullOrEmpty() } ?: DEFAULT_FILE
        if (!FILE_NAME.matches(name) || name.contains("..")) return null
        return "$base/$name"
    }

    private val FILE_NAME = Regex("[A-Za-z0-9][A-Za-z0-9._-]*")
}
