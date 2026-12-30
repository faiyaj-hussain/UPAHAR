package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BrandGreenDark
import com.example.ui.theme.BrutalBorder
import com.example.ui.theme.ChipShape
import com.example.ui.theme.DisabledBorder
import com.example.ui.theme.DisabledContent
import com.example.ui.theme.DisabledSurface
import com.example.ui.theme.Info
import com.example.ui.theme.InfoContainerLight
import com.example.ui.theme.Ink
import com.example.ui.theme.InkOnWarm
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SoftYellow
import com.example.ui.theme.SurfaceAlt
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.WarmYellow
import com.example.ui.theme.Warning

enum class StatusChipTone {
    POSITIVE,
    WARNING,
    ERROR,
    INFO,
    NEUTRAL,
}

/**
 * Non-clickable soft neo-brutalist status pill:
 * - Pill shape, 2dp #111A14 ink border, zero hard shadow (non-clickable)
 * - Flat semantic tint with high-contrast ink/accent label
 */
@Composable
fun UpaharStatusChip(
    label: String,
    tone: StatusChipTone,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val targetContainer: Color
    val targetContent: Color
    when (tone) {
        StatusChipTone.POSITIVE -> {
            targetContainer = SoftGreen
            targetContent = BrandGreenDark
        }
        StatusChipTone.WARNING -> {
            targetContainer = SoftYellow
            targetContent = Warning
        }
        StatusChipTone.ERROR -> {
            targetContainer = MaterialTheme.colorScheme.errorContainer
            targetContent = MaterialTheme.colorScheme.error
        }
        StatusChipTone.INFO -> {
            targetContainer = InfoContainerLight
            targetContent = Info
        }
        StatusChipTone.NEUTRAL -> {
            targetContainer = SurfaceAlt
            targetContent = Ink
        }
    }

    val containerColor by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = upaharColorSpec(animationsEnabled),
        label = "statusChipContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = targetContent,
        animationSpec = upaharColorSpec(animationsEnabled),
        label = "statusChipContent",
    )

    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = ChipShape,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(UpaharDimens.BrutalBorderWidth, BrutalBorder),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(
                horizontal = UpaharDimens.Space12,
                vertical = 6.dp,
            ),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(UpaharDimens.Space4))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Clickable soft neo-brutalist selectable pill chip:
 * - Pill shape, 2dp #111A14 ink border, 2dp hard shadow + press-into-shadow when enabled
 * - WarmYellow (#FEB20F) with #111A14 ink text when selected (selection highlight)
 * - Pure White (or SurfaceAlt inside white cards) with #111A14 ink text when unselected
 * - Disabled removes shadow with muted fill; full 48dp minimum touch target preserved
 */
@Composable
fun UpaharSelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    onCard: Boolean = false,
    enabled: Boolean = true,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val interactionSource = remember { MutableInteractionSource() }
    val targetContainer = when {
        !enabled -> DisabledSurface
        selected -> WarmYellow
        onCard -> SurfaceAlt
        else -> SurfaceWhite
    }
    val targetContent = when {
        !enabled -> DisabledContent
        selected -> InkOnWarm
        else -> Ink
    }
    val borderColor = if (enabled) BrutalBorder else DisabledBorder

    val containerColor by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = upaharColorSpec(animationsEnabled),
        label = "chipContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = targetContent,
        animationSpec = upaharColorSpec(animationsEnabled),
        label = "chipContent",
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = ChipShape,
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(UpaharDimens.BrutalBorderWidth, borderColor),
        modifier = modifier
            .upaharBrutalShadow(
                shape = ChipShape,
                shadowOffset = UpaharDimens.BrutalShadowOffsetSmall,
                enabled = enabled,
                interactionSource = interactionSource,
            )
            .semantics { this.selected = selected },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .defaultMinSize(minHeight = 40.dp)
                .padding(horizontal = UpaharDimens.Space16, vertical = UpaharDimens.Space8),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(UpaharDimens.Space4))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
