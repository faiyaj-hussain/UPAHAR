package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BrutalBorder
import com.example.ui.theme.BrutalShadow
import com.example.ui.theme.CardShape
import com.example.ui.theme.UpaharDimens

/**
 * Reusable soft neo-brutalist hard-shadow + press-into-shadow modifier for **clickable** controls.
 *
 * Design guarantees:
 * - Draws a solid, unblurred [shadowColor] offset right & down by [shadowOffset] using the exact [shape] outline.
 * - Reserves outer space via [padding] BEFORE inner minimum-size / touch-target modifiers so neither the
 *   52dp button height nor the 48dp touch target is ever reduced, and parent lists/grids/pagers/sheets
 *   never clip the shadow.
 * - When [interactionSource] is pressed and [enabled] is true, translates the foreground surface right & down
 *   into its stationary hard shadow (snapping immediately when system animations are disabled).
 * - When [enabled] is false, draws no shadow while preserving outer geometry so toggling enabled state
 *   never causes layout jitter.
 */
fun Modifier.upaharBrutalShadow(
    shape: Shape,
    shadowOffset: Dp = UpaharDimens.BrutalShadowOffset,
    enabled: Boolean = true,
    interactionSource: InteractionSource? = null,
    shadowColor: Color = BrutalShadow,
    reserveSpace: Boolean = true,
): Modifier = composed {
    val animationsEnabled = rememberAnimationsEnabled()
    val isPressed = if (enabled && interactionSource != null) {
        interactionSource.collectIsPressedAsState().value
    } else {
        false
    }
    val pressFraction by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = if (animationsEnabled) {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessHigh,
            )
        } else {
            snap()
        },
        label = "upaharBrutalPressFraction",
    )

    val spaceModifier = if (reserveSpace && shadowOffset > 0.dp) {
        Modifier.padding(end = shadowOffset, bottom = shadowOffset)
    } else {
        Modifier
    }

    this
        .then(spaceModifier)
        .drawBehind {
            if (enabled && shadowOffset > 0.dp) {
                val offsetPx = shadowOffset.toPx()
                val outline = shape.createOutline(
                    size = size,
                    layoutDirection = layoutDirection,
                    density = this,
                )
                translate(left = offsetPx, top = offsetPx) {
                    drawOutline(
                        outline = outline,
                        color = shadowColor,
                    )
                }
            }
        }
        .graphicsLayer {
            if (enabled && shadowOffset > 0.dp && pressFraction > 0f) {
                val offsetPx = shadowOffset.toPx() * pressFraction
                translationX = offsetPx
                translationY = offsetPx
            }
        }
}

/**
 * Small 2dp-bordered flat accent tile for focal icons (empty states, error states, dialogs, key highlights).
 * Non-clickable, so it uses a crisp 2dp ink border with zero hard shadow.
 */
@Composable
fun UpaharIconTile(
    icon: ImageVector,
    containerColor: Color,
    iconTint: Color,
    modifier: Modifier = Modifier,
    tileSize: Dp = 56.dp,
    iconSize: Dp = 26.dp,
    shape: Shape = CardShape,
    contentDescription: String? = null,
) {
    Surface(
        shape = shape,
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(UpaharDimens.BrutalBorderWidth, BrutalBorder),
        modifier = modifier.size(tileSize),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
