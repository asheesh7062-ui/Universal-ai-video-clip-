package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StudioDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnElectricCyan,
    primaryContainer = CyanContainerDark,
    onPrimaryContainer = OnCyanContainerDark,
    secondary = CoralSpark,
    onSecondary = OnCoralSpark,
    secondaryContainer = CoralContainerDark,
    onSecondaryContainer = OnCoralContainerDark,
    tertiary = EmeraldPulse,
    onTertiary = OnEmeraldPulse,
    tertiaryContainer = EmeraldContainerDark,
    onTertiaryContainer = OnEmeraldContainerDark,
    background = ObsidianBg,
    onBackground = StudioTextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = StudioTextPrimaryDark,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = StudioTextSecondaryDark,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceVariant,
    outline = ObsidianOutline,
    outlineVariant = ObsidianSurfaceVariant,
    error = StudioErrorDark,
    onError = ObsidianBg
)

private val StudioLightColorScheme = lightColorScheme(
    primary = DeepCyanLight,
    onPrimary = OnDeepCyanLight,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = OnCyanContainerLight,
    secondary = BurntCoralLight,
    onSecondary = OnBurntCoralLight,
    secondaryContainer = CoralContainerLight,
    onSecondaryContainer = OnCoralContainerLight,
    tertiary = ForestEmeraldLight,
    onTertiary = OnForestEmeraldLight,
    tertiaryContainer = EmeraldContainerLight,
    onTertiaryContainer = OnEmeraldContainerLight,
    background = DaylightBg,
    onBackground = StudioTextPrimaryLight,
    surface = DaylightSurface,
    onSurface = StudioTextPrimaryLight,
    surfaceVariant = DaylightSurfaceVariant,
    onSurfaceVariant = StudioTextSecondaryLight,
    surfaceContainerLow = DaylightSurface,
    surfaceContainer = DaylightSurfaceHigh,
    surfaceContainerHigh = DaylightSurfaceVariant,
    outline = DaylightOutline,
    outlineVariant = DaylightSurfaceVariant,
    error = StudioErrorLight,
    onError = DaylightSurface
)

val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun UniversalClipMakerTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) StudioDarkColorScheme else StudioLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
