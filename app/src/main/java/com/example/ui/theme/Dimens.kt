package com.example.ui.theme

import androidx.compose.ui.unit.dp

// Unified UPAHAR spacing, sizing, and elevation tokens (4dp grid)
object UpaharDimens {
    val Space2 = 2.dp
    val Space4 = 4.dp
    val Space8 = 8.dp
    val Space12 = 12.dp
    val Space16 = 16.dp
    val Space20 = 20.dp
    val Space24 = 24.dp
    val Space32 = 32.dp
    val Space40 = 40.dp
    val Space48 = 48.dp

    // Layout rhythm
    val ScreenHorizontalPadding = 20.dp
    val ItemSpacing = 12.dp
    val SectionSpacing = 24.dp
    val CardPadding = 16.dp
    val CardPaddingLarge = 20.dp
    val BottomBarPadding = 16.dp

    // Corner radii & component sizing
    val CardRadius = 20.dp
    val HeaderCornerRadius = 24.dp
    val PrimaryButtonHeight = 52.dp
    val TopBarHeight = 64.dp
    val MinTouchTarget = 48.dp
    val MaxContentWidth = 600.dp

    // Surface elevation & selective borders (no 1dp border on default cards)
    val CardShadowElevation = 3.dp
    val CardTonalElevation = 0.dp
    val CardBorderWidth = 1.dp // Legacy / input outline token; reserved for inputs & selection states
    val InputBorderWidth = 1.dp
    val SelectionBorderWidth = 1.5.dp
}
