package com.hardysaint.webclaw.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hardysaint.webclaw.domain.model.ThemeMode

private val WebClawDarkColorScheme = darkColorScheme(
    primary = ClawCyan,
    onPrimary = OnClawCyan,
    primaryContainer = ClawCyanContainer,
    onPrimaryContainer = OnClawCyanContainer,
    secondary = ClawIndigo,
    onSecondary = OnClawIndigo,
    secondaryContainer = ClawIndigoContainer,
    onSecondaryContainer = OnClawIndigoContainer,
    tertiary = ClawAmber,
    onTertiary = OnClawAmber,
    tertiaryContainer = ClawAmberContainer,
    onTertiaryContainer = OnClawAmberContainer,
    error = ClawRose,
    onError = OnClawRose,
    errorContainer = ClawRoseContainer,
    onErrorContainer = OnClawRoseContainer,
    background = ObsidianBg,
    onBackground = ObsidianOnSurface,
    surface = ObsidianBg,
    onSurface = ObsidianOnSurface,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = ObsidianOnSurfaceMuted,
    surfaceContainerLowest = ObsidianSurfaceLowest,
    surfaceContainerLow = ObsidianSurfaceLow,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
    inverseSurface = Color(0xFFEAF0F7),
    inverseOnSurface = Color(0xFF10141C),
    scrim = Color(0xCC000000)
)

private val WebClawLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = Color.White,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    error = LightError,
    onError = Color.White,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    background = AlabasterBg,
    onBackground = AlabasterOnSurface,
    surface = AlabasterBg,
    onSurface = AlabasterOnSurface,
    surfaceVariant = AlabasterSurfaceHigh,
    onSurfaceVariant = AlabasterOnSurfaceMuted,
    surfaceContainerLowest = AlabasterSurfaceLowest,
    surfaceContainerLow = AlabasterSurfaceLow,
    surfaceContainer = AlabasterSurface,
    surfaceContainerHigh = AlabasterSurfaceHigh,
    surfaceContainerHighest = AlabasterSurfaceHighest,
    outline = AlabasterOutline,
    outlineVariant = AlabasterOutlineVariant,
    scrim = Color(0x99000000)
)

val WebClawShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

val LocalReduceMotion = staticCompositionLocalOf { false }

@Composable
fun WebClawTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = if (isDark) WebClawDarkColorScheme else WebClawLightColorScheme

    CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
        MaterialTheme(
            colorScheme = colors,
            typography = WebClawTypography,
            shapes = WebClawShapes,
            content = content
        )
    }
}
