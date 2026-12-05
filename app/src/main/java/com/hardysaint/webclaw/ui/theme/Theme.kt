package com.hardysaint.webclaw.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.isSystemInDarkTheme
import com.hardysaint.webclaw.domain.model.ThemeMode

private val DarkColors = darkColorScheme(
    primary = WebClawLavender,
    onPrimary = Color(0xFF24163D),
    primaryContainer = Color(0xFF342649),
    onPrimaryContainer = Color(0xFFE9DCFF),
    secondary = WebClawLime,
    onSecondary = Color(0xFF1D2A0D),
    secondaryContainer = Color(0xFF29391A),
    onSecondaryContainer = Color(0xFFD7F8B4),
    tertiary = Color(0xFF8ED7D0),
    background = WebClawInk,
    onBackground = Color(0xFFF2F0F7),
    surface = WebClawSurface,
    onSurface = Color(0xFFF2F0F7),
    surfaceVariant = WebClawElevated,
    onSurfaceVariant = WebClawMuted,
    outline = Color(0xFF474651),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF6844A2),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEBDDFF),
    onPrimaryContainer = Color(0xFF250B54),
    secondary = Color(0xFF42651D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC2F094),
    onSecondaryContainer = Color(0xFF102000),
    tertiary = Color(0xFF176B67),
    background = WebClawLightBackground,
    onBackground = WebClawLightInk,
    surface = WebClawLightSurface,
    onSurface = WebClawLightInk,
    surfaceVariant = Color(0xFFECE8F2),
    onSurfaceVariant = Color(0xFF4C4855),
    outline = Color(0xFF7C7785),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
)

@Composable
fun WebClawTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val useDarkTheme = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    MaterialTheme(
        colorScheme = if (useDarkTheme) DarkColors else LightColors,
        typography = WebClawTypography,
        content = content,
    )
}
