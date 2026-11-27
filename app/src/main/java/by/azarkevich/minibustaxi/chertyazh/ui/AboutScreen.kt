package by.azarkevich.minibustaxi.chertyazh.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import by.azarkevich.minibustaxi.chertyazh.BuildConfig
import by.azarkevich.minibustaxi.chertyazh.ScheduleInfo
import by.azarkevich.minibustaxi.chertyazh.data.ScheduleSource
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** О приложении: версия, откуда данные, обязательное указание авторства OSM. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    scheduleInfo: ScheduleInfo,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("О приложении") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Text("←", style = MaterialTheme.typography.headlineSmall)
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            Text(
                "Чертяж — Великий Лес",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "Расписание маршрутки · Минск / Боровляны",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            Text("Версия ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium)
            Text(
                "Расписание: " + listOfNotNull(
                    scheduleInfo.shortHash,
                    formatScheduleDate(scheduleInfo.updated),
                    when (scheduleInfo.source) {
                        ScheduleSource.BUNDLED -> "встроенная копия"
                        ScheduleSource.CACHED -> "обновлено с сервера"
                    },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            )
            Text(
                "Данные",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Расписание восстановлено с фотографий, снятых для перевозчика. " +
                    "Время на остановках — отправление плюс одинаковые для всех рейсов " +
                    "смещения, поэтому на перегонах возможна погрешность в минуту-другую.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Номера в кружках (1, 3) — номера карт, то есть машин на маршруте. " +
                    "Не работающую сегодня карту можно выключить в настройках: " +
                    "её время будет показано зачёркнутым.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Дни действия расписания (будни или выходные) в источнике не указаны.",
                style = MaterialTheme.typography.bodyMedium,
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            )
            Text(
                "Координаты и названия остановок — © OpenStreetMap contributors, ODbL 1.0.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy")

/** "2026-11-27" → "27.11.2026"; нестандартную дату показываем как есть. */
private fun formatScheduleDate(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    return runCatching { LocalDate.parse(raw).format(DATE_FORMAT) }.getOrDefault(raw)
}
