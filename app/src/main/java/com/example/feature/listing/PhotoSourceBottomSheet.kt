package com.example.feature.listing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.UpaharSheet
import com.example.ui.components.UpaharSheetHeader
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SurfaceAlt
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.UpaharShapes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoSourceBottomSheet(
    onDismiss: () -> Unit,
    onTakePhoto: () -> Unit,
    onChooseFromGallery: () -> Unit,
) {
    UpaharSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("listing_photo_source_sheet"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = UpaharDimens.ScreenHorizontalPadding)
                .navigationBarsPadding()
                .padding(bottom = UpaharDimens.Space24),
        ) {
            UpaharSheetHeader(
                title = stringResource(R.string.listing_photo_source_title),
                subtitle = stringResource(R.string.listing_photo_source_subtitle),
            )

            PhotoSourceOptionRow(
                icon = Icons.Outlined.PhotoCamera,
                title = stringResource(R.string.listing_photo_source_camera),
                subtitle = stringResource(R.string.listing_photo_source_camera_desc),
                onClick = onTakePhoto,
                testTag = "listing_photo_source_camera",
            )

            PhotoSourceOptionRow(
                icon = Icons.Outlined.PhotoLibrary,
                title = stringResource(R.string.listing_photo_source_gallery),
                subtitle = stringResource(R.string.listing_photo_source_gallery_desc),
                onClick = onChooseFromGallery,
                testTag = "listing_photo_source_gallery",
            )
        }
    }
}

@Composable
private fun PhotoSourceOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        shape = UpaharShapes.medium,
        color = SurfaceAlt,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .testTag(testTag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing),
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = UpaharDimens.Space16,
                    vertical = UpaharDimens.Space12,
                ),
        ) {
            Surface(
                shape = CircleShape,
                color = SoftGreen,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space2),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
