package by.azarkevich.minibustaxi.chertyazh.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import by.azarkevich.minibustaxi.chertyazh.data.Schedule

/**
 * Настройки: показ конечного пункта и сегодняшнее состояние карт.
 * Карты перечисляются из самого расписания — какие номера есть, те и показываем.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    schedule: Schedule,
    showTerminal: Boolean,
    brokenCards: Set<String>,
    onShowTerminalChange: (Boolean) -> Unit,
    onCardWorkingChange: (variant: String, working: Boolean) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Настройки") },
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
                "Вид",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Показывать конечный пункт", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Для последней остановки направления видно только приезд, " +
                            "а не отправление — по умолчанию она скрыта.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(checked = showTerminal, onCheckedChange = onShowTerminalChange)
            }
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            )
            Text(
                "Карты",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Карта — это машина на маршруте. Если машина сошла с линии, выключите " +
                    "её: рейсы останутся в расписании, но время будет зачёркнуто. " +
                    "На следующий день пометки сбрасываются сами.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            schedule.cardNumbers.forEach { variant ->
                CardRow(
                    variant = variant,
                    working = variant !in brokenCards,
                    onWorkingChange = { working -> onCardWorkingChange(variant, working) },
                )
            }
        }
    }
}

@Composable
private fun CardRow(
    variant: String,
    working: Boolean,
    onWorkingChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VariantBadge(variant)
        Spacer(Modifier.width(10.dp))
        Text("Карта $variant", style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.weight(1f))
        Text(
            if (working) "работает" else "не работает",
            style = MaterialTheme.typography.bodySmall,
            color = if (working) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.error
            },
        )
        Spacer(Modifier.width(12.dp))
        Switch(checked = working, onCheckedChange = onWorkingChange)
    }
}
