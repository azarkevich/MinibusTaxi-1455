package by.azarkevich.minibustaxi.chertyazh.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import by.azarkevich.minibustaxi.chertyazh.domain.Departure
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime

/** Текущее время, обновляющееся само — от него живут все «через N мин». */
@Composable
fun rememberClock(periodSeconds: Long = 15): State<LocalTime> =
    produceState(LocalTime.now()) {
        while (true) {
            value = LocalTime.now()
            delay(periodSeconds * 1000)
        }
    }

/** Сегодняшняя дата; обновляется после полуночи — на ней живёт сброс пометок карт. */
@Composable
fun rememberToday(periodSeconds: Long = 60): State<LocalDate> =
    produceState(LocalDate.now()) {
        while (true) {
            value = LocalDate.now()
            delay(periodSeconds * 1000)
        }
    }

/** Цвет текста рейса: у ушедшего — красный, у остальных — [normal]. */
@Composable
fun departedColor(
    departure: Departure,
    normal: Color = LocalContentColor.current,
): Color = if (departure.hasDeparted) MaterialTheme.colorScheme.error else normal

/** «сейчас», «12 мин», «1 ч», «1 ч 25 мин», «завтра», «5 мин назад». */
fun countdownLabel(departure: Departure): String = when {
    departure.dayOffset > 0 -> "завтра"
    departure.minutesUntil < 0 -> "${-departure.minutesUntil} мин назад"
    departure.minutesUntil == 0 -> "сейчас"
    departure.minutesUntil < 60 -> "${departure.minutesUntil} мин"
    else -> {
        val hours = departure.minutesUntil / 60
        val minutes = departure.minutesUntil % 60
        if (minutes == 0) "$hours ч" else "$hours ч $minutes мин"
    }
}

/** Кружок с номером маршрутки: 1 — жёлтый, 3 — голубой, как в бумажном расписании. */
@Composable
fun VariantBadge(variant: String, modifier: Modifier = Modifier) {
    val (background, foreground) = when (variant) {
        "1" -> Color(0xFFF2C200) to Color(0xFF3B2F00)
        else -> Color(0xFF9DC8F0) to Color(0xFF0B2B4E)
    }
    Box(
        modifier = modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Text(variant, color = foreground, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * Время рейса. У неработающей карты оно зачёркнуто и приглушено, но рейс
 * остаётся в списке — так видно, что время было, а машина не вышла.
 */
@Composable
fun TripTime(
    time: String,
    broken: Boolean,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
) {
    Text(
        time,
        modifier = modifier,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        textDecoration = if (broken) TextDecoration.LineThrough else null,
        color = if (broken) color.copy(alpha = 0.55f) else color,
    )
}

@Composable
fun DepartureRow(
    departure: Departure,
    showDirection: Boolean,
    broken: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VariantBadge(departure.trip.variant)
        Spacer(Modifier.width(10.dp))
        // Ушедший рейс остаётся в списке, но время и «N мин назад» — красные.
        TripTime(departure.time.toString(), broken, color = departedColor(departure))
        Spacer(Modifier.width(10.dp))
        Text(
            countdownLabel(departure),
            style = MaterialTheme.typography.bodyMedium,
            color = departedColor(departure, MaterialTheme.colorScheme.onSurfaceVariant),
        )
        Spacer(Modifier.weight(1f))
        if (showDirection) {
            Text(
                "→ ${departure.direction.towards}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** «120 м» / «1,4 км». */
fun formatDistance(meters: Int): String =
    if (meters < 1000) "$meters м" else "%.1f км".format(meters / 1000.0).replace('.', ',')
