package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Light-only soft neo-brutalist UPAHAR theme with #111A14 ink outlines/text
// and contrast-safe flat brand surfaces (no gradients, no blurred card shadows).
private val UpaharLightColorScheme = lightColorScheme(
    primary = BrandGreen,
    onPrimary = SurfaceWhite,
    primaryContainer = SoftGreen,
    onPrimaryContainer = BrandGreenDark,
    secondary = WarmYellow,
    onSecondary = InkOnWarm,
    secondaryContainer = SoftYellow,
    onSecondaryContainer = Ink,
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
    outline = BrutalBorder,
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
