package by.azarkevich.minibustaxi.chertyazh.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import by.azarkevich.minibustaxi.chertyazh.data.Direction
import by.azarkevich.minibustaxi.chertyazh.data.GeoPoint
import by.azarkevich.minibustaxi.chertyazh.data.Schedule
import by.azarkevich.minibustaxi.chertyazh.data.Stop
import by.azarkevich.minibustaxi.chertyazh.domain.Departure
import by.azarkevich.minibustaxi.chertyazh.domain.ScheduleLogic
import java.time.LocalTime

/** Строка списка остановок: остановка и расстояние до неё (если известно положение). */
private data class StopRow(val stop: Stop, val meters: Int?)

/** Одна часть карточки ближайшей остановки: направление и его ближайшие рейсы. */
private data class NearestSection(
    val direction: Direction,
    val departures: List<Departure>,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    schedule: Schedule,
    location: GeoPoint?,
    permissionGranted: Boolean,
    now: LocalTime,
    showTerminal: Boolean,
    brokenCards: Set<String>,
    favorites: Set<String>,
    onOpenStop: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onRequestLocation: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val nearest = remember(schedule, location) {
        location?.let { ScheduleLogic.nearestStop(schedule, it) }
    }
    val rows = remember(schedule, location) {
        if (location == null) {
            schedule.stops.sortedBy { it.name }.map { StopRow(it, null) }
        } else {
            schedule.stops
                .mapNotNull { stop ->
                    val lat = stop.lat ?: return@mapNotNull null
                    val lon = stop.lon ?: return@mapNotNull null
                    StopRow(stop, ScheduleLogic.distanceMeters(location.lat, location.lon, lat, lon))
                }
                .sortedBy { it.meters }
        }
    }
    val sections = remember(schedule, nearest, now, showTerminal) {
        nearest?.first?.let { stop ->
            schedule.directions
                .filter { dir ->
                    val index = dir.stopIndex(stop.id)
                    // Конечная направления — там только приезд, отдельной части не нужно.
                    index >= 0 && (showTerminal || !ScheduleLogic.isTerminal(dir, index))
                }
                .map { dir ->
                    NearestSection(
                        direction = dir,
                        // На карточке видно и то, что уехало в последние 10 минут.
                        departures = ScheduleLogic.departuresAt(
                            schedule, stop.id, now, limit = 3, showTerminal = showTerminal,
                            lookBackMinutes = 10, directionId = dir.id,
                        ),
                    )
                }
        }.orEmpty()
    }
    // Фильтр по названию действует и на «Избранное», и на общий список.
    val visibleRows = remember(rows, query) {
        rows.filter { ScheduleLogic.matchesQuery(it.stop.name, query) }
    }
    val favoriteRows = remember(visibleRows, favorites) {
        visibleRows.filter { it.stop.id in favorites }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Чертяж — Великий Лес") },
                actions = {
                    IconButton(onClick = { menuOpen = true }) {
                        Text("⋮", style = MaterialTheme.typography.headlineSmall)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Настройки") },
                            onClick = { menuOpen = false; onOpenSettings() },
                        )
                        DropdownMenuItem(
                            text = { Text("О приложении") },
                            onClick = { menuOpen = false; onOpenAbout() },
                        )
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                NearestCard(
                    nearest = nearest,
                    sections = sections,
                    permissionGranted = permissionGranted,
                    brokenCards = brokenCards,
                    onOpenStop = onOpenStop,
                    onRequestLocation = onRequestLocation,
                )
            }
            item {
                // Верхний заголовок списка: ниже будут «Избранное» и «Все остановки».
                SectionTitle("Остановки")
            }
            item {
                val clearAction: (@Composable () -> Unit)? = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }) {
                            Text("✕", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                } else {
                    null
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Фильтр по названию") },
                    trailingIcon = clearAction,
                )
            }
            if (favoriteRows.isNotEmpty()) {
                item { SectionTitle("Избранное") }
                items(favoriteRows, key = { "fav-${it.stop.id}" }) { row ->
                    StopListRow(row, row.stop.id in favorites, onOpenStop, onToggleFavorite)
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                }
                // Отделяет избранное от полного списка: иначе строки сливаются.
                item { SectionTitle("Все остановки", topPadding = 32.dp) }
            }
            items(visibleRows, key = { "all-${it.stop.id}" }) { row ->
                StopListRow(row, row.stop.id in favorites, onOpenStop, onToggleFavorite)
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            }
            if (visibleRows.isEmpty()) {
                item {
                    Text(
                        "Ничего не найдено по запросу «$query»",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            if (schedule.notes.isNotEmpty()) {
                item {
                    Text(
                        schedule.notes.first(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun NearestCard(
    nearest: Pair<Stop, Int>?,
    sections: List<NearestSection>,
    permissionGranted: Boolean,
    brokenCards: Set<String>,
    onOpenStop: (String) -> Unit,
    onRequestLocation: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            when {
                nearest != null -> {
                    Text(
                        "Ближайшая остановка",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            nearest.first.name,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            formatDistance(nearest.second),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    if (sections.isEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "На сегодня рейсов больше нет",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    } else {
                        sections.forEachIndexed { index, section ->
                            if (index > 0) {
                                TearLine(
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                        .copy(alpha = 0.35f),
                                )
                            } else {
                                Spacer(Modifier.height(8.dp))
                            }
                            Text(
                                "→ ${section.direction.towards}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Spacer(Modifier.height(2.dp))
                            if (section.departures.isEmpty()) {
                                Text(
                                    "На сегодня рейсов больше нет",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            } else {
                                section.departures.forEach { d ->
                                    Row(
                                        Modifier.fillMaxWidth()
                                            .clickable { onOpenStop(nearest.first.id) }
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        VariantBadge(d.trip.variant)
                                        Spacer(Modifier.width(10.dp))
                                        TripTime(
                                            d.time.toString(),
                                            broken = d.trip.variant in brokenCards,
                                            modifier = Modifier,
                                            color = departedColor(
                                                d,
                                                MaterialTheme.colorScheme.onPrimaryContainer,
                                            ),
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            countdownLabel(d),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = departedColor(
                                                d,
                                                MaterialTheme.colorScheme.onPrimaryContainer,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    Text(
                        if (permissionGranted) "Ищем ваше местоположение…" else "Где вы?",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (permissionGranted) {
                            "Пока нет сигнала GPS — выберите остановку в списке ниже."
                        } else {
                            "Разрешите доступ к геопозиции, чтобы видеть ближайшую остановку " +
                                "и сколько ждать маршрутку. Или выберите остановку вручную."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    if (!permissionGranted) {
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onRequestLocation) { Text("Разрешить геолокацию") }
                    }
                }
            }
        }
    }
}

/** Пунктирная «линия отрыва» между направлениями на карточке ближайшей остановки. */
@Composable
private fun TearLine(color: Color) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .height(1.dp),
    ) {
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = size.height,
            pathEffect = PathEffect.dashPathEffect(
                floatArrayOf(6.dp.toPx(), 5.dp.toPx()),
                0f,
            ),
        )
    }
}

@Composable
private fun SectionTitle(text: String, topPadding: Dp = 8.dp) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = topPadding),
    )
}

@Composable
private fun StopListRow(
    row: StopRow,
    favorite: Boolean,
    onOpenStop: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onOpenStop(row.stop.id) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            row.stop.name,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        Spacer(Modifier.weight(1f))
        if (row.meters != null) {
            Text(
                formatDistance(row.meters),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = { onToggleFavorite(row.stop.id) }) {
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
    }
}
