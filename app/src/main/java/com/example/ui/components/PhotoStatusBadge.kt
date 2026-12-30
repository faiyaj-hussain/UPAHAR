package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ItemStatus
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrutalBorder
import com.example.ui.theme.PillShape
import com.example.ui.theme.ReservedBadgeAmber
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.UpaharDimens

enum class PhotoStatusBadgeKind {
    RESERVED,
    NEW,
}

object PhotoStatusBadgeRules {
    const val NEW_WINDOW_MILLIS: Long = 48L * 60L * 60L * 1000L

    /**
     * Resolves at most ONE top-left photo status badge:
     * - [PhotoStatusBadgeKind.RESERVED] when the item is reserved (takes precedence over New).
     * - [PhotoStatusBadgeKind.NEW] when the item is available and posted within the last 48 hours.
     * - `null` otherwise.
     */
    fun resolve(
        status: ItemStatus,
        createdAtEpochMillis: Long?,
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): PhotoStatusBadgeKind? {
        if (status == ItemStatus.RESERVED) return PhotoStatusBadgeKind.RESERVED
        if (status != ItemStatus.AVAILABLE) return null
        val createdAt = createdAtEpochMillis ?: return null
        val ageMillis = nowEpochMillis - createdAt
        return if (ageMillis <= NEW_WINDOW_MILLIS) {
            PhotoStatusBadgeKind.NEW
        } else {
            null
        }
    }

    /**
     * Avoids duplicating the Reserved status chip below the Gift details photo when the
     * shared Reserved badge is already displayed on top of the photo.
     */
    fun shouldShowBelowPhotoStatusChip(
        photoBadge: PhotoStatusBadgeKind?,
    ): Boolean = photoBadge != PhotoStatusBadgeKind.RESERVED
}

/**
 * Shared top-left photo status pill used on both Home gift cards and Gift details hero photos.
 * Non-clickable, so it carries a crisp 2dp #111A14 ink border with zero shadow:
 * - [PhotoStatusBadgeKind.RESERVED]: dark amber pill with white clock icon and white "Reserved" text
 * - [PhotoStatusBadgeKind.NEW]: brand green pill with white "New" text
 */
@Composable
fun UpaharPhotoStatusBadge(
    kind: PhotoStatusBadgeKind,
    modifier: Modifier = Modifier,
) {
    val containerColor = when (kind) {
        PhotoStatusBadgeKind.RESERVED -> ReservedBadgeAmber
        PhotoStatusBadgeKind.NEW -> BrandGreen
    }
    val labelRes = when (kind) {
        PhotoStatusBadgeKind.RESERVED -> R.string.status_reserved
        PhotoStatusBadgeKind.NEW -> R.string.photo_badge_new
    }

    Surface(
        shape = PillShape,
        color = containerColor,
        contentColor = SurfaceWhite,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(UpaharDimens.BrutalBorderWidth, BrutalBorder),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = UpaharDimens.Space8, vertical = 4.dp),
        ) {
            if (kind == PhotoStatusBadgeKind.RESERVED) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = SurfaceWhite,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = SurfaceWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
