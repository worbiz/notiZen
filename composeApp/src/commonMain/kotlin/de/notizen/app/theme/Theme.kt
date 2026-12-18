package de.notizen.app.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import de.notizen.core.model.ThemeMode

private val LightColors = lightColorScheme(
    primary = Color(0xFF2F6B5F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB4DED4),
    onPrimaryContainer = Color(0xFF0B2F29),
    secondary = Color(0xFF4E635B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD0E8DF),
    onSecondaryContainer = Color(0xFF0B1F1A),
    tertiary = Color(0xFF6E5B2E),
    background = Color(0xFFF7FAF8),
    onBackground = Color(0xFF171D1B),
    surface = Color(0xFFF7FAF8),
    onSurface = Color(0xFF171D1B),
    surfaceVariant = Color(0xFFDCE5E1),
    onSurfaceVariant = Color(0xFF404946),
    outline = Color(0xFF707976),
    error = Color(0xFFBA1A1A),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8FD5C4),
    onPrimary = Color(0xFF00382F),
    primaryContainer = Color(0xFF155044),
    onPrimaryContainer = Color(0xFFB4DED4),
    secondary = Color(0xFFB4CCC3),
    onSecondary = Color(0xFF1F352E),
    secondaryContainer = Color(0xFF354B44),
    onSecondaryContainer = Color(0xFFD0E8DF),
    tertiary = Color(0xFFDCC38B),
    background = Color(0xFF0F1513),
    onBackground = Color(0xFFDEE4E1),
    surface = Color(0xFF0F1513),
    onSurface = Color(0xFFDEE4E1),
    surfaceVariant = Color(0xFF3F4946),
    onSurfaceVariant = Color(0xFFBEC9C4),
    outline = Color(0xFF889390),
    error = Color(0xFFFFB4AB),
)

@Composable
fun NotiZenTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
