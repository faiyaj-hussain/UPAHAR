package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.GeohashUtils
import com.example.domain.model.DiscoveredGiftItem
import com.example.domain.model.ItemCondition
import com.example.domain.model.ItemStatus
import com.example.domain.model.RequestStatus
import com.example.ui.theme.BrutalBorder
import com.example.ui.theme.Ink
import com.example.ui.theme.PillShape
import com.example.ui.theme.ReservedPhotoDim
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.UpaharDimens

@StringRes
fun ItemCondition.labelRes(): Int = when (this) {
    ItemCondition.NEW -> R.string.condition_new
    ItemCondition.LIKE_NEW -> R.string.condition_like_new
    ItemCondition.GOOD -> R.string.condition_good
    ItemCondition.FAIR -> R.string.condition_fair
    ItemCondition.NEEDS_REPAIR -> R.string.condition_needs_repair
}

@StringRes
fun ItemStatus.labelRes(): Int = when (this) {
    ItemStatus.AVAILABLE -> R.string.status_available
    ItemStatus.RESERVED -> R.string.status_reserved
    ItemStatus.GIVEN -> R.string.status_given
    ItemStatus.REMOVED -> R.string.status_removed
}

fun ItemStatus.chipTone(): StatusChipTone = when (this) {
    ItemStatus.AVAILABLE -> StatusChipTone.POSITIVE
    ItemStatus.RESERVED -> StatusChipTone.WARNING
    ItemStatus.GIVEN -> StatusChipTone.NEUTRAL
    ItemStatus.REMOVED -> StatusChipTone.ERROR
}

fun ItemStatus.chipIcon(): ImageVector = when (this) {
    ItemStatus.AVAILABLE -> Icons.Outlined.CheckCircle
    ItemStatus.RESERVED -> Icons.Outlined.Schedule
    ItemStatus.GIVEN -> Icons.Outlined.CardGiftcard
    ItemStatus.REMOVED -> Icons.Outlined.Block
}

@StringRes
fun RequestStatus.labelRes(): Int = when (this) {
    RequestStatus.PENDING -> R.string.request_status_pending
    RequestStatus.SELECTED -> R.string.request_status_selected
    RequestStatus.DECLINED -> R.string.request_status_declined
    RequestStatus.CANCELLED -> R.string.request_status_cancelled
    RequestStatus.COMPLETED -> R.string.request_status_completed
    RequestStatus.EXPIRED -> R.string.request_status_expired
}

fun RequestStatus.chipTone(): StatusChipTone = when (this) {
    RequestStatus.PENDING -> StatusChipTone.WARNING
    RequestStatus.SELECTED -> StatusChipTone.POSITIVE
    RequestStatus.COMPLETED -> StatusChipTone.POSITIVE
    RequestStatus.DECLINED -> StatusChipTone.NEUTRAL
    RequestStatus.CANCELLED -> StatusChipTone.NEUTRAL
    RequestStatus.EXPIRED -> StatusChipTone.ERROR
}

fun RequestStatus.chipIcon(): ImageVector = when (this) {
    RequestStatus.PENDING -> Icons.Outlined.Schedule
    RequestStatus.SELECTED -> Icons.Outlined.Verified
    RequestStatus.COMPLETED -> Icons.Outlined.CardGiftcard
    RequestStatus.DECLINED -> Icons.Outlined.Block
    RequestStatus.CANCELLED -> Icons.Outlined.Cancel
    RequestStatus.EXPIRED -> Icons.Outlined.HourglassEmpty
}

/**
 * Unified discovery gift card:
 * - Clickable soft neo-brutalist 12dp white card with 2dp ink border and 4dp hard shadow
 * - Square (1:1) photo with 2dp bottom ink divider, status badge, and 2dp-bordered distance/area pill
 * - Title (max 2 lines, SemiBold) and condition below
 */
@Composable
fun UpaharGiftCard(
    entry: DiscoveredGiftItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    nowEpochMillis: Long = System.currentTimeMillis(),
) {
    val item = entry.item
    val conditionLabel = stringResource(item.condition.labelRes())
    val distancePillLabel = if (entry.distanceKm != null) {
        GeohashUtils.formatApproxDistance(entry.distanceKm)
    } else {
        item.areaLabel
    }
    val photoBadge = PhotoStatusBadgeRules.resolve(
        status = item.status,
        createdAtEpochMillis = item.createdAtEpochMillis,
        nowEpochMillis = nowEpochMillis,
    )
    val isReserved = item.status == ItemStatus.RESERVED

    UpaharCard(
        onClick = onClick,
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("gift_card_${item.id}"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(topStart = UpaharDimens.CardRadius, topEnd = UpaharDimens.CardRadius)),
        ) {
            UpaharListingImage(
                model = item.primaryPhotoUrl,
                contentDescription = stringResource(R.string.gift_photo_cd, item.title),
                placeholderIconSize = 32.dp,
                modifier = Modifier.fillMaxSize(),
            )

            if (isReserved) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ReservedPhotoDim)
                        .testTag("gift_card_reserved_dim_${item.id}"),
                )
            }

            if (photoBadge != null) {
                UpaharPhotoStatusBadge(
                    kind = photoBadge,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(UpaharDimens.Space8)
                        .testTag("gift_card_status_badge_${item.id}"),
                )
            }

            if (distancePillLabel.isNotBlank()) {
                Surface(
                    shape = PillShape,
                    color = SurfaceWhite,
                    contentColor = Ink,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    border = BorderStroke(UpaharDimens.BrutalBorderWidth, BrutalBorder),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(UpaharDimens.Space8)
                        .testTag("gift_card_distance_pill_${item.id}"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = UpaharDimens.Space8, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = Ink,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = distancePillLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        HorizontalDivider(
            thickness = UpaharDimens.BrutalBorderWidth,
            color = BrutalBorder,
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space4),
            modifier = Modifier.padding(
                horizontal = UpaharDimens.Space12,
                vertical = UpaharDimens.Space12,
            ),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = conditionLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
