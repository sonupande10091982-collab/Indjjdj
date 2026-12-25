package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DeskOsDarkColorScheme = darkColorScheme(
    primary = AccentBlue,
    onPrimary = AccentOnBright,
    primaryContainer = AccentBlueDeep,
    onPrimaryContainer = TextPrimary,
    secondary = FocusTeal,
    onSecondary = AccentOnBright,
    secondaryContainer = PanelGlassElevated,
    onSecondaryContainer = FocusTeal,
    tertiary = StatusGreen,
    onTertiary = AccentOnBright,
    background = DeepNavy,
    onBackground = TextPrimary,
    surface = PanelGlass,
    onSurface = TextPrimary,
    surfaceVariant = PanelGlassElevated,
    onSurfaceVariant = TextMuted,
    surfaceContainerLowest = DeepNavy,
    surfaceContainerLow = MidnightCanvas,
    surfaceContainer = SlateSurface,
    surfaceContainerHigh = PanelGlassElevated,
    surfaceContainerHighest = PanelGlassHigh,
    outline = OutlineSubtle,
    outlineVariant = OutlineStrong,
    error = StatusError,
    onError = DeepNavy,
    errorContainer = StatusErrorBg,
    onErrorContainer = StatusError,
)

val DeskOsShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun DeskOsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DeskOsDarkColorScheme,
        typography = DeskOsTypography,
        shapes = DeskOsShapes,
        content = content,
    )
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    DeskOsTheme(content = content)
}
