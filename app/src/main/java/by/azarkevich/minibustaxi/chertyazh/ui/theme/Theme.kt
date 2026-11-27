package by.azarkevich.minibustaxi.chertyazh.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF1F5FA8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4F7),
    onPrimaryContainer = Color(0xFF0B2B4E),
    secondary = Color(0xFFB45309),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFCE8C8),
    onSecondaryContainer = Color(0xFF3B2400),
    background = Color(0xFFF6F7F9),
    onBackground = Color(0xFF14171A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF14171A),
    surfaceVariant = Color(0xFFEDEFF3),
    onSurfaceVariant = Color(0xFF5A6169),
    outline = Color(0xFFBFC6CE),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9EC5F0),
    onPrimary = Color(0xFF04223F),
    primaryContainer = Color(0xFF1B3F66),
    onPrimaryContainer = Color(0xFFD6E4F7),
    secondary = Color(0xFFF0B860),
    onSecondary = Color(0xFF3B2400),
    secondaryContainer = Color(0xFF4A3510),
    onSecondaryContainer = Color(0xFFFCE8C8),
    background = Color(0xFF111417),
    onBackground = Color(0xFFE6E8EB),
    surface = Color(0xFF1A1E22),
    onSurface = Color(0xFFE6E8EB),
    surfaceVariant = Color(0xFF2A2F35),
    onSurfaceVariant = Color(0xFFAFB6BE),
    outline = Color(0xFF4A5158),
)

@Composable
fun ChertyazhTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
