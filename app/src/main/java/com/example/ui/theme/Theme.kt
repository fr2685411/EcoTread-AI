package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val EcoTreadDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = OnEmeraldPrimary,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldGlow,
    secondary = AmberWarning,
    onSecondary = HudObsidianBg,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = OnAmber,
    tertiary = CyanTelemetry,
    onTertiary = HudObsidianBg,
    tertiaryContainer = CyanContainer,
    onTertiaryContainer = OnCyan,
    error = CrimsonCritical,
    onError = TextPrimary,
    errorContainer = CrimsonContainer,
    onErrorContainer = OnCrimson,
    background = HudObsidianBg,
    onBackground = TextPrimary,
    surface = HudSurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = HudSurfaceContainer,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = HudObsidianBg,
    surfaceContainerLow = HudSurfaceDark,
    surfaceContainer = HudSurfaceContainer,
    surfaceContainerHigh = HudSurfaceElevated,
    outline = HudOutline,
    outlineVariant = HudOutlineSubtle
)

val EcoTreadShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun EcoTreadTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = EcoTreadDarkColorScheme,
        typography = EcoTreadTypography,
        shapes = EcoTreadShapes,
        content = content
    )
}
