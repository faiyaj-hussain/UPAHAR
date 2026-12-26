package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.R
import com.example.core.GeohashUtils
import com.example.domain.model.DiscoveredGiftItem
import com.example.domain.model.ItemCondition
import com.example.domain.model.ItemStatus
import com.example.domain.model.RequestStatus
import com.example.ui.theme.InkMuted
import com.example.ui.theme.SurfaceAlt
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.UpaharShapes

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

@Composable
fun UpaharGiftCard(
    entry: DiscoveredGiftItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = entry.item
    val conditionLabel = stringResource(item.condition.labelRes())
    val metadataLine = if (entry.distanceKm != null) {
        stringResource(
            R.string.gift_card_meta_with_distance,
            conditionLabel,
            GeohashUtils.formatApproxDistance(entry.distanceKm),
        )
    } else {
        stringResource(
            R.string.gift_card_meta_area_only,
            conditionLabel,
            item.areaLabel,
        )
    }

    Surface(
        onClick = onClick,
        shape = UpaharShapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(UpaharDimens.CardBorderWidth, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("gift_card_${item.id}"),
    ) {
        Column {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(UpaharShapes.medium)
                    .background(SurfaceAlt),
            ) {
                if (item.primaryPhotoUrl != null) {
                    AsyncImage(
                        model = item.primaryPhotoUrl,
                        contentDescription = stringResource(R.string.gift_photo_cd, item.title),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Inventory2,
                        contentDescription = null,
                        tint = InkMuted,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space4),
                modifier = Modifier.padding(UpaharDimens.Space12),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = metadataLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
