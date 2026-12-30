package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import com.example.R
import com.example.ui.theme.DialogShape
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.UpaharDimens

/**
 * Content-shaped shimmer loading state for list and form screens.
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
 * layered illustration badge, Bold headline, concise single-paragraph subtitle, and one clear action.
 */
@Composable
private fun UpaharFeedbackState(
    icon: ImageVector,
    iconTint: Color,
    outerCircleColor: Color,
    innerCircleColor: Color,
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
                Surface(
                    shape = CircleShape,
                    color = outerCircleColor,
                    modifier = Modifier.size(80.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Surface(
                            shape = CircleShape,
                            color = innerCircleColor,
                            modifier = Modifier.size(56.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                    }
                }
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
        outerCircleColor = SoftGreen.copy(alpha = 0.55f),
        innerCircleColor = SoftGreen,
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
        outerCircleColor = ErrorContainerLight.copy(alpha = 0.55f),
        innerCircleColor = ErrorContainerLight,
        title = title,
        subtitle = message,
        actionLabel = stringResource(R.string.action_retry),
        onActionClick = onRetry,
        usePrimaryAction = true,
        modifier = modifier,
    )
}

@Composable
fun UpaharConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    isDestructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = DialogShape,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        icon = if (isDestructive) {
            {
                Surface(
                    shape = CircleShape,
                    color = ErrorContainerLight,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        } else {
            null
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        dismissButton = {
            UpaharTextButton(
                text = stringResource(R.string.action_cancel),
                onClick = onDismiss,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            UpaharTextButton(
                text = confirmLabel,
                onClick = onConfirm,
                isDestructive = isDestructive,
            )
        },
    )
}
