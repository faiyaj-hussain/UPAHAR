package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// Unified UPAHAR soft neo-brutalist shapes: 12dp cards/buttons/inputs/dialogs, pill chips
val UpaharShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

val CardShape = RoundedCornerShape(UpaharDimens.CardRadius)
val ButtonShape = RoundedCornerShape(UpaharDimens.ButtonRadius)
val TextFieldShape = RoundedCornerShape(UpaharDimens.InputRadius)
val DialogShape = RoundedCornerShape(UpaharDimens.DialogRadius)
val SheetTopShape = RoundedCornerShape(
    topStart = UpaharDimens.SheetCornerRadius,
    topEnd = UpaharDimens.SheetCornerRadius,
)
val HeaderBottomShape = RoundedCornerShape(
    bottomStart = UpaharDimens.HeaderCornerRadius,
    bottomEnd = UpaharDimens.HeaderCornerRadius,
)
val PillShape = RoundedCornerShape(percent = 50)
val ChipShape = PillShape
