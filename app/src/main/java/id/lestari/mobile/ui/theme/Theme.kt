package id.lestari.mobile.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val light = lightColorScheme(
    primary = Color(0xFF007A3A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2F0DB),
    onPrimaryContainer = Color(0xFF00391A),
    secondary = Color(0xFF4A635A),
    secondaryContainer = Color(0xFFDDEBE4),
    onSecondaryContainer = Color(0xFF14261F),
    tertiaryContainer = Color(0xFFFFE8C2),
    onTertiaryContainer = Color(0xFF4A3000),
    background = Color(0xFFF5F8F6),
    surface = Color(0xFFF5F8F6),
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFEBF1ED),
    surfaceContainerHigh = Color(0xFFE5ECE8),
)

private val dark = darkColorScheme(
    primary = Color(0xFF7ADB9A),
    onPrimary = Color(0xFF003919),
    primaryContainer = Color(0xFF005227),
    onPrimaryContainer = Color(0xFFD2F0DB),
    secondaryContainer = Color(0xFF33493F),
    onSecondaryContainer = Color(0xFFDDEBE4),
    tertiaryContainer = Color(0xFF5C3F00),
    onTertiaryContainer = Color(0xFFFFE8C2),
)

@Composable
fun LestariTheme(isDark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) =
    MaterialTheme(if (isDark) dark else light, content = content)
