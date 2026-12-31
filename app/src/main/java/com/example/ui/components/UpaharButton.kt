package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BrutalBorder
import com.example.ui.theme.ButtonShape
import com.example.ui.theme.DisabledBorder
import com.example.ui.theme.DisabledContent
import com.example.ui.theme.DisabledSurface
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.Ink
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.UpaharDimens

/**
 * Primary UPAHAR soft neo-brutalist button:
 * - Full 52dp body height (shadow space reserved outside so height is never reduced)
 * - 12dp corners, 2dp #111A14 ink border, 4dp solid ink hard shadow
 * - Presses smoothly into its shadow when tapped; disabled removes shadow with muted fill
 * - BrandGreen with white text, or destructive Error red with white text
 */
@Composable
fun UpaharButtonPrimary(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    isDestructive: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val isInteractive = enabled && !isLoading
    val interactionSource = remember { MutableInteractionSource() }
    val containerColor: Color = if (isDestructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }
    val contentColor: Color = if (isDestructive) {
        MaterialTheme.colorScheme.onError
    } else {
        MaterialTheme.colorScheme.onPrimary
    }
    val borderColor = if (isInteractive) BrutalBorder else DisabledBorder

    Button(
        onClick = onClick,
        enabled = isInteractive,
        interactionSource = interactionSource,
        shape = ButtonShape,
        border = BorderStroke(UpaharDimens.BrutalBorderWidth, borderColor),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            disabledElevation = 0.dp,
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = DisabledSurface,
            disabledContentColor = DisabledContent,
        ),
        contentPadding = PaddingValues(
            horizontal = UpaharDimens.Space20,
            vertical = UpaharDimens.Space12,
        ),
        modifier = modifier
            .fillMaxWidth()
            .upaharBrutalShadow(
                shape = ButtonShape,
                shadowOffset = UpaharDimens.BrutalShadowOffset,
                enabled = isInteractive,
                interactionSource = interactionSource,
            )
            .defaultMinSize(minHeight = UpaharDimens.PrimaryButtonHeight),
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = contentColor,
                strokeWidth = 2.dp,
            )
        } else {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(modifier = Modifier.width(UpaharDimens.Space8))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Secondary UPAHAR soft neo-brutalist button:
 * - Pure white fill with #111A14 ink text & 2dp ink border (or soft red fill + red text when destructive)
 * - 12dp corners, 4dp hard shadow, press-into-shadow tactile feel, guaranteed 48dp body height
 */
@Composable
fun UpaharButtonSecondary(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    isDestructive: Boolean = false,
    fillMaxWidth: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val isInteractive = enabled && !isLoading
    val interactionSource = remember { MutableInteractionSource() }
    val containerColor: Color = if (isDestructive) {
        ErrorContainerLight
    } else {
        SurfaceWhite
    }
    val contentColor: Color = if (isDestructive) {
        MaterialTheme.colorScheme.error
    } else {
        Ink
    }
    val borderColor = if (isInteractive) BrutalBorder else DisabledBorder

    val widthModifier = if (fillMaxWidth) {
        modifier.fillMaxWidth()
    } else {
        modifier
    }

    Button(
        onClick = onClick,
        enabled = isInteractive,
        interactionSource = interactionSource,
        shape = ButtonShape,
        border = BorderStroke(UpaharDimens.BrutalBorderWidth, borderColor),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            disabledElevation = 0.dp,
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = DisabledSurface,
            disabledContentColor = DisabledContent,
        ),
        contentPadding = PaddingValues(
            horizontal = UpaharDimens.Space20,
            vertical = UpaharDimens.Space12,
        ),
        modifier = widthModifier
            .upaharBrutalShadow(
                shape = ButtonShape,
                shadowOffset = UpaharDimens.BrutalShadowOffset,
                enabled = isInteractive,
                interactionSource = interactionSource,
            )
            .defaultMinSize(minHeight = UpaharDimens.MinTouchTarget),
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = contentColor,
                strokeWidth = 2.dp,
            )
        } else {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(modifier = Modifier.width(UpaharDimens.Space8))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Shared text button for tertiary actions, dialog dismissals, and top-bar text actions.
 */
@Composable
fun UpaharTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isDestructive: Boolean = false,
    contentColor: Color = if (isDestructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    },
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        shape = ButtonShape,
        colors = ButtonDefaults.textButtonColors(
            contentColor = contentColor,
            disabledContentColor = DisabledContent,
        ),
        contentPadding = PaddingValues(
            horizontal = UpaharDimens.Space16,
            vertical = UpaharDimens.Space8,
        ),
        modifier = modifier.defaultMinSize(minHeight = UpaharDimens.MinTouchTarget),
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(modifier = Modifier.width(UpaharDimens.Space8))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Compact 12dp neo-brutalist button for inline multi-action grids (e.g. WhatsApp / Call / SMS / Copy).
 * Uses a 2dp small hard shadow and 2dp ink border while preserving a full 48dp touch height.
 */
@Composable
fun UpaharCompactButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val containerColor = if (emphasized) {
        MaterialTheme.colorScheme.primary
    } else {
        SurfaceWhite
    }
    val contentColor = if (emphasized) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        Ink
    }
    val borderColor = if (enabled) BrutalBorder else DisabledBorder

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = ButtonShape,
        border = BorderStroke(UpaharDimens.BrutalBorderWidth, borderColor),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            disabledElevation = 0.dp,
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = DisabledSurface,
            disabledContentColor = DisabledContent,
        ),
        contentPadding = PaddingValues(
            horizontal = UpaharDimens.Space16,
            vertical = UpaharDimens.Space12,
        ),
        modifier = modifier
            .upaharBrutalShadow(
                shape = ButtonShape,
                shadowOffset = UpaharDimens.BrutalShadowOffsetSmall,
                enabled = enabled,
                interactionSource = interactionSource,
            )
            .defaultMinSize(minHeight = UpaharDimens.MinTouchTarget),
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(modifier = Modifier.width(UpaharDimens.Space8))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
