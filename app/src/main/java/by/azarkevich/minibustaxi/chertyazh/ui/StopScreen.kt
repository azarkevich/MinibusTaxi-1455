package by.azarkevich.minibustaxi.chertyazh.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import by.azarkevich.minibustaxi.chertyazh.data.Direction
import by.azarkevich.minibustaxi.chertyazh.data.Schedule
import by.azarkevich.minibustaxi.chertyazh.domain.ScheduleLogic
import java.time.LocalTime

/** Расписание конкретной остановки: ближайшие рейсы или весь день. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StopScreen(
    schedule: Schedule,
    stopId: String,
    now: LocalTime,
    showTerminal: Boolean,
    brokenCards: Set<String>,
    favorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit,
) {
    val stop = schedule.stopsById[stopId]
    if (stop == null) {
        Scaffold(topBar = { TopAppBar(title = { Text("Остановка не найдена") }) }) { p ->
            Text("Нет остановки с id=$stopId", Modifier.padding(p).padding(16.dp))
        }
        return
    }

    val directions = remember(schedule, stopId, showTerminal) {
        schedule.directions.filter { dir ->
            val index = dir.stopIndex(stopId)
            // Для конечной остановки направления здесь только приезд: по умолчанию скрываем.
            index >= 0 && (showTerminal || !ScheduleLogic.isTerminal(dir, index))
        }
    }
    val upcoming = remember(schedule, stopId, now, showTerminal) {
        ScheduleLogic.departuresAt(
            schedule, stopId, now, limit = 100, showTerminal = showTerminal,
            // На подробном экране видно и рейсы, ушедшие в последние 30 минут.
            lookBackMinutes = 30,
        )
    }
    var showAll by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stop.name) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Text("←", style = MaterialTheme.typography.headlineSmall)
                    }
                },
                actions = {
                    IconButton(onClick = onToggleFavorite) {
                        Text(
                            if (favorite) "★" else "☆",
                            style = MaterialTheme.typography.titleLarge,
                            color = if (favorite) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    TextButton(onClick = { showAll = !showAll }) {
                        Text(if (showAll) "Ближайшие" else "Всё")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        ) {
            directions.forEach { dir ->
                item(key = "header-${dir.id}") {
                    DirectionHeader(dir)
                }
                if (showAll) {
                    item(key = "grid-${dir.id}") {
                        TimetableGrid(dir, dir.stopIndex(stopId), brokenCards)
                    }
                } else {
                    val next = upcoming.filter { it.direction.id == dir.id }.take(8)
                    if (next.isEmpty()) {
                        item(key = "empty-${dir.id}") {
                            Text(
                                "На сегодня рейсов больше нет",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    } else {
                        items(next, key = { "${dir.id}-${it.trip.id}" }) { departure ->
                            DepartureRow(
                                departure,
                                showDirection = false,
                                broken = departure.trip.variant in brokenCards,
                            )
                        }
                    }
                }
                item(key = "divider-${dir.id}") {
                    HorizontalDivider(
                        modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }
            }
            if (directions.isEmpty()) {
                item {
                    Text(
                        "Это конечная остановка: сюда маршрутка только приезжает. " +
                            "Рейсы «отсюда» появятся, если включить «Показывать конечный пункт» " +
                            "в настройках.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            item {
                Text(
                    "Номера в кружках — номера карт (машин) из шапки исходной таблицы. " +
                        "Дни действия в источнике не указаны.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DirectionHeader(dir: Direction) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "→ ${dir.towards}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.weight(1f))
        Text(
            "${dir.trips.size} рейсов",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Полный день по одной остановке: сетка «время + номер карты». */
@Composable
private fun TimetableGrid(dir: Direction, index: Int, brokenCards: Set<String>) {
    val cells = dir.trips.mapNotNull { trip ->
        trip.times.getOrNull(index)?.let { time -> Triple(time, trip.variant, trip.variant in brokenCards) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        cells.chunked(4).forEach { chunk ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                chunk.forEach { (time, variant, broken) -> TimeChip(time.toString(), variant, broken) }
            }
        }
    }
}

@Composable
private fun TimeChip(time: String, variant: String, broken: Boolean) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VariantBadge(variant)
            Spacer(Modifier.width(6.dp))
            Text(
                time,
                style = MaterialTheme.typography.bodyMedium,
                textDecoration = if (broken) TextDecoration.LineThrough else null,
                color = if (broken) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                } else {
                    LocalContentColor.current
                },
            )
        }
    }
}
