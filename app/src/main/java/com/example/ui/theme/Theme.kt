package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Light-only UPAHAR theme with pure white card surfaces on Canvas (#F7F9F6)
// and contrast-safe warm accents (never white small text on orange or yellow).
private val UpaharLightColorScheme = lightColorScheme(
    primary = BrandGreen,
    onPrimary = SurfaceWhite,
    primaryContainer = SoftGreen,
    onPrimaryContainer = BrandGreenDark,
    secondary = LeafGreen,
    onSecondary = SurfaceWhite,
    secondaryContainer = SoftGreen,
    onSecondaryContainer = BrandGreenDark,
    tertiary = GiftOrange,
    onTertiary = InkOnWarm,
    tertiaryContainer = SoftOrange,
    onTertiaryContainer = GiftOrangeDark,
    background = Canvas,
    onBackground = Ink,
    surface = SurfaceWhite,
    onSurface = Ink,
    surfaceVariant = SurfaceAlt,
    onSurfaceVariant = InkSecondary,
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = SurfaceWhite,
    surfaceContainerLow = SurfaceWhite,
    surfaceContainer = SurfaceWhite,
    surfaceContainerHigh = SurfaceAlt,
    surfaceContainerHighest = SurfaceAlt,
    outline = Outline,
    outlineVariant = OutlineStrong,
    error = Error,
    onError = SurfaceWhite,
    errorContainer = ErrorContainerLight,
    onErrorContainer = Error,
)

@Composable
fun UpaharTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = UpaharLightColorScheme,
        typography = UpaharTypography,
        shapes = UpaharShapes,
        content = content,
    )
}
