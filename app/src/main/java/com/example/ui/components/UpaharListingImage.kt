package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.ui.theme.InkMuted
import com.example.ui.theme.SurfaceAlt

/**
 * Shared listing-photo composable backed by Coil 3.7.0.
 *
 * Renders a clean UPAHAR placeholder whenever [model] is null/blank or when a remote object
 * is missing (404/400) or fails to load, preventing broken or empty image frames.
 */
@Composable
fun UpaharListingImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    placeholderIcon: ImageVector = Icons.Outlined.Inventory2,
    placeholderIconSize: Dp = 28.dp,
) {
    val hasModel = when (model) {
        null -> false
        is String -> model.isNotBlank()
        else -> true
    }
    var hasLoadError by remember(model) { mutableStateOf(false) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.background(SurfaceAlt),
    ) {
        if (hasModel && !hasLoadError) {
            AsyncImage(
                model = model,
                contentDescription = contentDescription,
                contentScale = contentScale,
                onError = { hasLoadError = true },
                onSuccess = { hasLoadError = false },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = placeholderIcon,
                contentDescription = null,
                tint = InkMuted,
                modifier = Modifier.size(placeholderIconSize),
            )
        }
    }
}
