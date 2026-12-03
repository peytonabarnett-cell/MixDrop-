package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val MixDropDarkColorScheme = darkColorScheme(
    primary = MashupLime,
    onPrimary = MashupLimeInk,
    primaryContainer = MashupLimeMuted,
    onPrimaryContainer = MashupLime,
    secondary = DeckCyan,
    onSecondary = StudioObsidian,
    secondaryContainer = DeckCyanMuted,
    onSecondaryContainer = DeckCyan,
    tertiary = DeckCoral,
    onTertiary = StudioObsidian,
    tertiaryContainer = DeckCoralMuted,
    onTertiaryContainer = DeckCoral,
    background = StudioObsidian,
    onBackground = StudioTextPrimary,
    surface = StudioConsole,
    onSurface = StudioTextPrimary,
    surfaceVariant = StudioDeckSurface,
    onSurfaceVariant = StudioTextSecondary,
    surfaceContainerHigh = StudioElevated,
    outline = StudioBorder,
    outlineVariant = StudioBorder,
    error = StudioError,
    onError = StudioTextPrimary,
    errorContainer = StudioErrorContainer,
    onErrorContainer = StudioError,
)

private val MixDropShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

@Composable
fun MixDropTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = MixDropDarkColorScheme,
        typography = Typography,
        shapes = MixDropShapes,
        content = content,
    )
}
