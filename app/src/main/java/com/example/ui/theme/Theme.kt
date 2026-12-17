package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.prefs.HudAccentTheme
import com.example.data.prefs.ThemeMode

private fun buildDarkScheme(accent: HudAccentTheme): ColorScheme {
    return when (accent) {
        HudAccentTheme.EMERALD_HUD -> darkColorScheme(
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
        HudAccentTheme.CYAN_PULSE -> darkColorScheme(
            primary = CyanTelemetry,
            onPrimary = HudObsidianBg,
            primaryContainer = CyanContainer,
            onPrimaryContainer = OnCyan,
            secondary = IndigoAccent,
            onSecondary = TextPrimary,
            secondaryContainer = IndigoContainer,
            onSecondaryContainer = OnIndigo,
            tertiary = EmeraldPrimary,
            onTertiary = OnEmeraldPrimary,
            tertiaryContainer = EmeraldContainer,
            onTertiaryContainer = EmeraldGlow,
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
        HudAccentTheme.AMBER_SPORT -> darkColorScheme(
            primary = AmberWarning,
            onPrimary = HudObsidianBg,
            primaryContainer = AmberContainer,
            onPrimaryContainer = OnAmber,
            secondary = EmeraldPrimary,
            onSecondary = OnEmeraldPrimary,
            secondaryContainer = EmeraldContainer,
            onSecondaryContainer = EmeraldGlow,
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
        HudAccentTheme.COBALT_EV -> darkColorScheme(
            primary = CobaltPrimary,
            onPrimary = TextPrimary,
            primaryContainer = CobaltContainer,
            onPrimaryContainer = OnCobalt,
            secondary = TealAccent,
            onSecondary = HudObsidianBg,
            secondaryContainer = TealContainer,
            onSecondaryContainer = OnTeal,
            tertiary = AmberWarning,
            onTertiary = HudObsidianBg,
            tertiaryContainer = AmberContainer,
            onTertiaryContainer = OnAmber,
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
    }
}

private fun buildLightScheme(accent: HudAccentTheme): ColorScheme {
    return when (accent) {
        HudAccentTheme.EMERALD_HUD -> lightColorScheme(
            primary = EmeraldDarkText,
            onPrimary = Color.White,
            primaryContainer = EmeraldLightContainer,
            onPrimaryContainer = OnEmeraldPrimary,
            secondary = AmberDarkText,
            onSecondary = Color.White,
            secondaryContainer = AmberLightContainer,
            onSecondaryContainer = AmberDarkText,
            tertiary = CyanDarkText,
            onTertiary = Color.White,
            tertiaryContainer = CyanLightContainer,
            onTertiaryContainer = CyanDarkText,
            error = CrimsonDarkText,
            onError = Color.White,
            errorContainer = CrimsonLightContainer,
            onErrorContainer = CrimsonDarkText,
            background = LightBg,
            onBackground = TextDarkPrimary,
            surface = LightSurface,
            onSurface = TextDarkPrimary,
            surfaceVariant = LightSurfaceContainer,
            onSurfaceVariant = TextDarkSecondary,
            surfaceContainerLowest = LightSurface,
            surfaceContainerLow = LightBg,
            surfaceContainer = LightSurfaceContainer,
            surfaceContainerHigh = LightSurfaceElevated,
            outline = LightOutline,
            outlineVariant = LightOutlineSubtle
        )
        HudAccentTheme.CYAN_PULSE -> lightColorScheme(
            primary = CyanDarkText,
            onPrimary = Color.White,
            primaryContainer = CyanLightContainer,
            onPrimaryContainer = CyanDarkText,
            secondary = IndigoAccent,
            onSecondary = Color.White,
            secondaryContainer = IndigoLightContainer,
            onSecondaryContainer = IndigoAccent,
            tertiary = EmeraldDarkText,
            onTertiary = Color.White,
            tertiaryContainer = EmeraldLightContainer,
            onTertiaryContainer = EmeraldDarkText,
            error = CrimsonDarkText,
            onError = Color.White,
            errorContainer = CrimsonLightContainer,
            onErrorContainer = CrimsonDarkText,
            background = LightBg,
            onBackground = TextDarkPrimary,
            surface = LightSurface,
            onSurface = TextDarkPrimary,
            surfaceVariant = LightSurfaceContainer,
            onSurfaceVariant = TextDarkSecondary,
            surfaceContainerLowest = LightSurface,
            surfaceContainerLow = LightBg,
            surfaceContainer = LightSurfaceContainer,
            surfaceContainerHigh = LightSurfaceElevated,
            outline = LightOutline,
            outlineVariant = LightOutlineSubtle
        )
        HudAccentTheme.AMBER_SPORT -> lightColorScheme(
            primary = AmberDarkText,
            onPrimary = Color.White,
            primaryContainer = AmberLightContainer,
            onPrimaryContainer = AmberDarkText,
            secondary = EmeraldDarkText,
            onSecondary = Color.White,
            secondaryContainer = EmeraldLightContainer,
            onSecondaryContainer = EmeraldDarkText,
            tertiary = CyanDarkText,
            onTertiary = Color.White,
            tertiaryContainer = CyanLightContainer,
            onTertiaryContainer = CyanDarkText,
            error = CrimsonDarkText,
            onError = Color.White,
            errorContainer = CrimsonLightContainer,
            onErrorContainer = CrimsonDarkText,
            background = LightBg,
            onBackground = TextDarkPrimary,
            surface = LightSurface,
            onSurface = TextDarkPrimary,
            surfaceVariant = LightSurfaceContainer,
            onSurfaceVariant = TextDarkSecondary,
            surfaceContainerLowest = LightSurface,
            surfaceContainerLow = LightBg,
            surfaceContainer = LightSurfaceContainer,
            surfaceContainerHigh = LightSurfaceElevated,
            outline = LightOutline,
            outlineVariant = LightOutlineSubtle
        )
        HudAccentTheme.COBALT_EV -> lightColorScheme(
            primary = CobaltDarkText,
            onPrimary = Color.White,
            primaryContainer = CobaltLightContainer,
            onPrimaryContainer = CobaltDarkText,
            secondary = TealAccent,
            onSecondary = Color.White,
            secondaryContainer = TealLightContainer,
            onSecondaryContainer = CyanDarkText,
            tertiary = AmberDarkText,
            onTertiary = Color.White,
            tertiaryContainer = AmberLightContainer,
            onTertiaryContainer = AmberDarkText,
            error = CrimsonDarkText,
            onError = Color.White,
            errorContainer = CrimsonLightContainer,
            onErrorContainer = CrimsonDarkText,
            background = LightBg,
            onBackground = TextDarkPrimary,
            surface = LightSurface,
            onSurface = TextDarkPrimary,
            surfaceVariant = LightSurfaceContainer,
            onSurfaceVariant = TextDarkSecondary,
            surfaceContainerLowest = LightSurface,
            surfaceContainerLow = LightBg,
            surfaceContainer = LightSurfaceContainer,
            surfaceContainerHigh = LightSurfaceElevated,
            outline = LightOutline,
            outlineVariant = LightOutlineSubtle
        )
    }
}

val EcoTreadShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun EcoTreadTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentTheme: HudAccentTheme = HudAccentTheme.EMERALD_HUD,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) buildDarkScheme(accentTheme) else buildLightScheme(accentTheme)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = EcoTreadTypography,
        shapes = EcoTreadShapes,
        content = content
    )
}
