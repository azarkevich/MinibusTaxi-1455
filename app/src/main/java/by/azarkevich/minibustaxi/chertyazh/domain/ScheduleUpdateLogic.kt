package by.azarkevich.minibustaxi.chertyazh.domain

import java.security.MessageDigest

/**
 * Решения по обновлению расписания — чистые функции без Android и сети,
 * поэтому проверяются юнит-тестами на JVM.
 *
 * Версии-числа нет: идентичность содержимого — sha256 файла. Скачиваем,
 * только если хэш на сервере отличается от хэша локальной копии.
 */
object ScheduleUpdateLogic {

    const val DEFAULT_FILE = "schedule.json"

    /** Нужно ли скачивать файл: хэши различаются. */
    fun hashDiffers(remoteHash: String, currentHash: String): Boolean =
        !remoteHash.trim().equals(currentHash.trim(), ignoreCase = true)

    /** sha256 в нижнем hex. */
    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }

    /** Сверка скачанного файла с хэшем из манифеста. */
    fun hashMatches(expected: String, bytes: ByteArray): Boolean =
        expected.isNotBlank() && sha256Hex(bytes).equals(expected.trim(), ignoreCase = true)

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
