package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

// Light theme first per confirmed Product Owner decision and UPAHAR_DESIGN.md §3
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
    onTertiary = SurfaceWhite,
    tertiaryContainer = SoftOrange,
    onTertiaryContainer = Warning,
    background = Canvas,
    onBackground = Ink,
    surface = SurfaceWhite,
    onSurface = Ink,
    surfaceVariant = SurfaceAlt,
    onSurfaceVariant = InkSecondary,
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
