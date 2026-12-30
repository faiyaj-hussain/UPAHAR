package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core UPAHAR brand palette (light-only, preserved across all phases)
val BrandGreen = Color(0xFF036232)
val BrandGreenDark = Color(0xFF024B27)
val BrandGreenHighlight = Color(0xFF0A7A40)
val LauncherGreen = Color(0xFF015924)
val LeafGreen = Color(0xFF48A038)
val GiftOrange = Color(0xFFF05A00)
val GiftOrangeDark = Color(0xFF9A3600)
val WarmYellow = Color(0xFFFEB20F)

// Canvas & flat surface hierarchy
val Canvas = Color(0xFFF7F9F6)
val SurfaceWhite = Color(0xFFFFFFFF)
val SurfaceAlt = Color(0xFFF0F4F0)
val SoftGreen = Color(0xFFEAF3EC)
val SoftOrange = Color(0xFFFFF1E8)
val SoftYellow = Color(0xFFFFF6DC)

// Soft neo-brutalist ink, borders, shadows & disabled fills
val Ink = Color(0xFF111A14)
val BrutalBorder = Ink
val BrutalShadow = Ink
val InkSecondary = Color(0xFF4A574F) // >= 6.8:1 contrast on Canvas & SurfaceWhite
val InkMuted = Color(0xFF5A675E) // >= 5.3:1 contrast on Canvas & SurfaceWhite
val InkOnWarm = Ink // High-contrast #111A14 ink on WarmYellow & GiftOrange accents
val Outline = Color(0xFFD5DFD7)
val OutlineStrong = Color(0xFFAAB8AE)
val Disabled = Color(0xFFAAB5AC)
val DisabledSurface = Color(0xFFE6ECE8)
val DisabledBorder = Color(0xFF94A198)
val DisabledContent = Color(0xFF56635A)

// Legacy elevation / scrim / skeleton tokens (no blurred card shadows in neo-brutalism)
val CardShadow = Color(0x160E291A)
val CardShadowAmbient = Color(0x0D0E291A)
val ScrimDark = Color(0x8A111A14)
val ShimmerBase = Color(0xFFE4ECE6)
val ShimmerHighlight = Color(0xFFF0F5F1)

// Semantic colors (always paired with text labels and icons)
val Success = Color(0xFF1E6E3E)
val SuccessContainerLight = SoftGreen
val Warning = Color(0xFF9A5200) // >= 5.0:1 contrast on Canvas, SurfaceWhite & SoftYellow
val WarningContainerLight = SoftYellow
val ReservedBadgeAmber = Color(0xFF9A5200) // Dark amber pill for Reserved photo badge (>= 6:1 contrast with white)
val ReservedPhotoDim = Color(0x38000000) // Subtle 22% dark scrim on reserved item photos
val Error = Color(0xFFB42318)
val ErrorContainerLight = Color(0xFFFEE4E2)
val Info = Color(0xFF1D5696)
val InfoContainerLight = Color(0xFFEBF3FC)
