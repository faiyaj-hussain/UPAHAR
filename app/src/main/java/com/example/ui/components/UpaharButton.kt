package com.example.ui.components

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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ButtonShape
import com.example.ui.theme.Disabled
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.UpaharDimens

/**
 * Primary UPAHAR pill button: 52dp tall, full width, crisp flat fill with subtle press scale.
 * Set [isDestructive] = true for separated red destructive actions (e.g. Delete Account).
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

    Button(
        onClick = onClick,
        enabled = isInteractive,
        interactionSource = interactionSource,
        shape = ButtonShape,
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            disabledElevation = 0.dp,
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = Disabled.copy(alpha = 0.42f),
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        contentPadding = PaddingValues(
            horizontal = UpaharDimens.Space20,
            vertical = UpaharDimens.Space12,
        ),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = UpaharDimens.PrimaryButtonHeight)
            .upaharPressScale(interactionSource = interactionSource, enabled = isInteractive),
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Secondary UPAHAR pill button: tonal SoftGreen fill (or soft red tint when [isDestructive] = true),
 * with no 1dp outline clutter, subtle press scale, and guaranteed 48dp minimum touch target.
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
        SoftGreen
    }
    val contentColor: Color = if (isDestructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    val sizeModifier = if (fillMaxWidth) {
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = UpaharDimens.MinTouchTarget)
    } else {
        modifier.defaultMinSize(minHeight = UpaharDimens.MinTouchTarget)
    }

    Button(
        onClick = onClick,
        enabled = isInteractive,
        interactionSource = interactionSource,
        shape = ButtonShape,
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            disabledElevation = 0.dp,
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        ),
        contentPadding = PaddingValues(
            horizontal = UpaharDimens.Space20,
            vertical = UpaharDimens.Space12,
        ),
        modifier = sizeModifier.upaharPressScale(
            interactionSource = interactionSource,
            enabled = isInteractive,
        ),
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
                maxLines = 1,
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
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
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
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Compact pill button for inline multi-action grids (e.g. WhatsApp / Call / SMS / Copy).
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
        SoftGreen
    }
    val contentColor = if (emphasized) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = ButtonShape,
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            disabledElevation = 0.dp,
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        ),
        contentPadding = PaddingValues(
            horizontal = UpaharDimens.Space16,
            vertical = UpaharDimens.Space12,
        ),
        modifier = modifier
            .defaultMinSize(minHeight = UpaharDimens.MinTouchTarget)
            .upaharPressScale(interactionSource = interactionSource, enabled = enabled),
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(modifier = Modifier.width(UpaharDimens.Space8))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
