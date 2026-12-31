package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.ui.theme.BrutalBorder
import com.example.ui.theme.DialogShape
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.UpaharDimens

/**
 * Content-shaped flat pulsing loading state for list and form screens.
 */
@Composable
fun LoadingState(
    message: String? = null,
    modifier: Modifier = Modifier,
) {
    val brush = rememberShimmerBrush()
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxSize()
            .padding(
                horizontal = UpaharDimens.ScreenHorizontalPadding,
                vertical = UpaharDimens.Space20,
            ),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = UpaharDimens.MaxContentWidth),
        ) {
            repeat(3) {
                UpaharListRowSkeleton(brush = brush)
            }
            if (!message.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(UpaharDimens.Space8))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Shared layout for both [EmptyState] and [ErrorState]:
 * non-clickable 2dp-bordered card, focal bordered icon tile, heavy title, subtitle, and clear CTA.
 */
@Composable
private fun UpaharFeedbackState(
    icon: ImageVector,
    iconTint: Color,
    tileColor: Color,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    actionTestTag: String? = null,
    usePrimaryAction: Boolean = true,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .padding(UpaharDimens.ScreenHorizontalPadding),
    ) {
        UpaharCard(
            contentPadding = PaddingValues(
                horizontal = UpaharDimens.Space24,
                vertical = UpaharDimens.Space32,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = UpaharDimens.MaxContentWidth),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                UpaharIconTile(
                    icon = icon,
                    containerColor = tileColor,
                    iconTint = iconTint,
                    tileSize = 60.dp,
                    iconSize = 28.dp,
                )
                Spacer(modifier = Modifier.height(UpaharDimens.Space20))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(UpaharDimens.Space8))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (actionLabel != null && onActionClick != null) {
                    Spacer(modifier = Modifier.height(UpaharDimens.Space24))
                    val buttonModifier = if (actionTestTag != null) {
                        Modifier.testTag(actionTestTag)
                    } else {
                        Modifier
                    }
                    if (usePrimaryAction) {
                        UpaharButtonPrimary(
                            text = actionLabel,
                            onClick = onActionClick,
                            modifier = buttonModifier,
                        )
                    } else {
                        UpaharButtonSecondary(
                            text = actionLabel,
                            onClick = onActionClick,
                            modifier = buttonModifier,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    actionTestTag: String? = null,
) {
    UpaharFeedbackState(
        icon = icon,
        iconTint = MaterialTheme.colorScheme.primary,
        tileColor = SoftGreen,
        title = title,
        subtitle = subtitle,
        actionLabel = actionLabel,
        onActionClick = onActionClick,
        actionTestTag = actionTestTag,
        usePrimaryAction = true,
        modifier = modifier,
    )
}

@Composable
fun ErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.error_state_title),
) {
    UpaharFeedbackState(
        icon = Icons.Outlined.ErrorOutline,
        iconTint = MaterialTheme.colorScheme.error,
        tileColor = ErrorContainerLight,
        title = title,
        subtitle = message,
        actionLabel = stringResource(R.string.action_retry),
        onActionClick = onRetry,
        usePrimaryAction = true,
        modifier = modifier,
    )
}

/**
 * Shared soft neo-brutalist confirmation dialog:
 * - 12dp corners, crisp 2dp #111A14 ink border, flat white surface, zero blur shadow
 * - Stacked full-width confirm & cancel actions so labels never clip at large system font sizes
 */
@Composable
fun UpaharConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    isDestructive: Boolean = false,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = DialogShape,
            color = SurfaceWhite,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(UpaharDimens.BrutalBorderWidth, BrutalBorder),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space16),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(UpaharDimens.CardPaddingLarge),
            ) {
                if (isDestructive) {
                    UpaharIconTile(
                        icon = Icons.Outlined.WarningAmber,
                        containerColor = ErrorContainerLight,
                        iconTint = MaterialTheme.colorScheme.error,
                        tileSize = 48.dp,
                        iconSize = 24.dp,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    UpaharButtonPrimary(
                        text = confirmLabel,
                        onClick = onConfirm,
                        isDestructive = isDestructive,
                    )
                    UpaharButtonSecondary(
                        text = stringResource(R.string.action_cancel),
                        onClick = onDismiss,
                    )
                }
            }
        }
    }
}
