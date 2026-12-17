package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.prefs.HudAccentTheme
import com.example.data.prefs.ThemeMode

private fun buildDarkScheme(accent: HudAccentTheme, amoledBlack: Boolean): ColorScheme {
    val bg = if (amoledBlack) AmoledPitchBg else HudObsidianBg
    val surf = if (amoledBlack) AmoledSurface else HudSurfaceDark
    val surfContainer = if (amoledBlack) AmoledSurfaceContainer else HudSurfaceContainer
    val surfElevated = if (amoledBlack) AmoledSurfaceElevated else HudSurfaceElevated
    val outlineColor = if (amoledBlack) AmoledOutline else HudOutline

    return when (accent) {
        HudAccentTheme.EMERALD_HUD,
        HudAccentTheme.MATERIAL_YOU -> darkColorScheme(
            primary = EmeraldPrimary,
            onPrimary = OnEmeraldPrimary,
            primaryContainer = EmeraldContainer,
            onPrimaryContainer = EmeraldGlow,
            secondary = AmberWarning,
            onSecondary = bg,
            secondaryContainer = AmberContainer,
            onSecondaryContainer = OnAmber,
            tertiary = CyanTelemetry,
            onTertiary = bg,
            tertiaryContainer = CyanContainer,
            onTertiaryContainer = OnCyan,
            error = CrimsonCritical,
            onError = TextPrimary,
            errorContainer = CrimsonContainer,
            onErrorContainer = OnCrimson,
            background = bg,
            onBackground = TextPrimary,
            surface = surf,
            onSurface = TextPrimary,
            surfaceVariant = surfContainer,
            onSurfaceVariant = TextSecondary,
            surfaceContainerLowest = bg,
            surfaceContainerLow = surf,
            surfaceContainer = surfContainer,
            surfaceContainerHigh = surfElevated,
            outline = outlineColor,
            outlineVariant = HudOutlineSubtle
        )
        HudAccentTheme.CYAN_PULSE -> darkColorScheme(
            primary = CyanTelemetry,
            onPrimary = bg,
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
            background = bg,
            onBackground = TextPrimary,
            surface = surf,
            onSurface = TextPrimary,
            surfaceVariant = surfContainer,
            onSurfaceVariant = TextSecondary,
            surfaceContainerLowest = bg,
            surfaceContainerLow = surf,
            surfaceContainer = surfContainer,
            surfaceContainerHigh = surfElevated,
            outline = outlineColor,
            outlineVariant = HudOutlineSubtle
        )
        HudAccentTheme.AMBER_SPORT -> darkColorScheme(
            primary = AmberWarning,
            onPrimary = bg,
            primaryContainer = AmberContainer,
            onPrimaryContainer = OnAmber,
            secondary = EmeraldPrimary,
            onSecondary = OnEmeraldPrimary,
            secondaryContainer = EmeraldContainer,
            onSecondaryContainer = EmeraldGlow,
            tertiary = CyanTelemetry,
            onTertiary = bg,
            tertiaryContainer = CyanContainer,
            onTertiaryContainer = OnCyan,
            error = CrimsonCritical,
            onError = TextPrimary,
            errorContainer = CrimsonContainer,
            onErrorContainer = OnCrimson,
            background = bg,
            onBackground = TextPrimary,
            surface = surf,
            onSurface = TextPrimary,
            surfaceVariant = surfContainer,
            onSurfaceVariant = TextSecondary,
            surfaceContainerLowest = bg,
            surfaceContainerLow = surf,
            surfaceContainer = surfContainer,
            surfaceContainerHigh = surfElevated,
            outline = outlineColor,
            outlineVariant = HudOutlineSubtle
        )
        HudAccentTheme.COBALT_EV -> darkColorScheme(
            primary = CobaltPrimary,
            onPrimary = TextPrimary,
            primaryContainer = CobaltContainer,
            onPrimaryContainer = OnCobalt,
            secondary = TealAccent,
            onSecondary = bg,
            secondaryContainer = TealContainer,
            onSecondaryContainer = OnTeal,
            tertiary = AmberWarning,
            onTertiary = bg,
            tertiaryContainer = AmberContainer,
            onTertiaryContainer = OnAmber,
            error = CrimsonCritical,
            onError = TextPrimary,
            errorContainer = CrimsonContainer,
            onErrorContainer = OnCrimson,
            background = bg,
            onBackground = TextPrimary,
            surface = surf,
            onSurface = TextPrimary,
            surfaceVariant = surfContainer,
            onSurfaceVariant = TextSecondary,
            surfaceContainerLowest = bg,
            surfaceContainerLow = surf,
            surfaceContainer = surfContainer,
            surfaceContainerHigh = surfElevated,
            outline = outlineColor,
            outlineVariant = HudOutlineSubtle
        )
        HudAccentTheme.VIOLET_TURBO -> darkColorScheme(
            primary = VioletPrimary,
            onPrimary = TextPrimary,
            primaryContainer = VioletContainer,
            onPrimaryContainer = OnViolet,
            secondary = CyanTelemetry,
            onSecondary = bg,
            secondaryContainer = CyanContainer,
            onSecondaryContainer = OnCyan,
            tertiary = EmeraldPrimary,
            onTertiary = OnEmeraldPrimary,
            tertiaryContainer = EmeraldContainer,
            onTertiaryContainer = EmeraldGlow,
            error = CrimsonCritical,
            onError = TextPrimary,
            errorContainer = CrimsonContainer,
            onErrorContainer = OnCrimson,
            background = bg,
            onBackground = TextPrimary,
            surface = surf,
            onSurface = TextPrimary,
            surfaceVariant = surfContainer,
            onSurfaceVariant = TextSecondary,
            surfaceContainerLowest = bg,
            surfaceContainerLow = surf,
            surfaceContainer = surfContainer,
            surfaceContainerHigh = surfElevated,
            outline = outlineColor,
            outlineVariant = HudOutlineSubtle
        )
        HudAccentTheme.CRIMSON_GT -> darkColorScheme(
            primary = RoseSportPrimary,
            onPrimary = TextPrimary,
            primaryContainer = RoseSportContainer,
            onPrimaryContainer = OnRoseSport,
            secondary = AmberWarning,
            onSecondary = bg,
            secondaryContainer = AmberContainer,
            onSecondaryContainer = OnAmber,
            tertiary = CyanTelemetry,
            onTertiary = bg,
            tertiaryContainer = CyanContainer,
            onTertiaryContainer = OnCyan,
            error = CrimsonCritical,
            onError = TextPrimary,
            errorContainer = CrimsonContainer,
            onErrorContainer = OnCrimson,
            background = bg,
            onBackground = TextPrimary,
            surface = surf,
            onSurface = TextPrimary,
            surfaceVariant = surfContainer,
            onSurfaceVariant = TextSecondary,
            surfaceContainerLowest = bg,
            surfaceContainerLow = surf,
            surfaceContainer = surfContainer,
            surfaceContainerHigh = surfElevated,
            outline = outlineColor,
            outlineVariant = HudOutlineSubtle
        )
    }
}

private fun buildLightScheme(accent: HudAccentTheme): ColorScheme {
    return when (accent) {
        HudAccentTheme.EMERALD_HUD,
        HudAccentTheme.MATERIAL_YOU -> lightColorScheme(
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
        HudAccentTheme.VIOLET_TURBO -> lightColorScheme(
            primary = VioletDarkText,
            onPrimary = Color.White,
            primaryContainer = VioletLightContainer,
            onPrimaryContainer = VioletDarkText,
            secondary = CyanDarkText,
            onSecondary = Color.White,
            secondaryContainer = CyanLightContainer,
            onSecondaryContainer = CyanDarkText,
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
        HudAccentTheme.CRIMSON_GT -> lightColorScheme(
            primary = RoseSportDarkText,
            onPrimary = Color.White,
            primaryContainer = RoseSportLightContainer,
            onPrimaryContainer = RoseSportDarkText,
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
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    val colorScheme = if (accentTheme == HudAccentTheme.MATERIAL_YOU && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val dynamic = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        if (themeMode == ThemeMode.AMOLED) {
            dynamic.copy(
                background = AmoledPitchBg,
                surface = AmoledSurface,
                surfaceContainerLowest = AmoledPitchBg,
                surfaceContainerLow = AmoledSurface,
                surfaceContainer = AmoledSurfaceContainer,
                surfaceContainerHigh = AmoledSurfaceElevated
            )
        } else {
            dynamic
        }
    } else {
        if (isDark) {
            buildDarkScheme(accentTheme, amoledBlack = themeMode == ThemeMode.AMOLED)
        } else {
            buildLightScheme(accentTheme)
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = EcoTreadTypography,
        shapes = EcoTreadShapes,
        content = content
    )
}
