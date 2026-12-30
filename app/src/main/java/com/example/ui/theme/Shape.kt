package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// Unified UPAHAR corner radius system: 20dp cards, 24dp headers/sheets/dialogs, pill buttons/chips
val UpaharShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

val CardShape = RoundedCornerShape(20.dp)
val HeaderBottomShape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
val SheetTopShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
val DialogShape = RoundedCornerShape(24.dp)
val TextFieldShape = RoundedCornerShape(16.dp)
val PillShape = RoundedCornerShape(percent = 50)
val ChipShape = PillShape
val ButtonShape = PillShape
