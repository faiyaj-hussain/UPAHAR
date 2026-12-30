package com.example.feature.debug

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.example.BuildConfig
import com.example.R
import com.example.ui.components.UpaharCard
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.UpaharDimens

/**
 * DEBUG-only implementation of the temporary developer tools hook.
 * Replaced by a compile-time no-op stub in src/release.
 */
object DebugToolsEntry {
    const val isAvailable: Boolean = true
}

@Composable
fun DebugToolsProfileSection(
    onOpenDebugTools: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!BuildConfig.DEBUG) return

    UpaharCard(
        contentPadding = PaddingValues(0.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 60.dp)
                .clickable(onClick = onOpenDebugTools)
                .padding(horizontal = UpaharDimens.Space16, vertical = UpaharDimens.Space12)
                .testTag("profile_debug_tools_row"),
        ) {
            Surface(
                shape = CircleShape,
                color = SoftGreen,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.BugReport,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(UpaharDimens.Space12))
            Column(
                verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space2),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stringResource(R.string.profile_debug_tools_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.profile_debug_tools_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun DebugToolsDestination(
    onNavigateBack: () -> Unit,
) {
    if (!BuildConfig.DEBUG) return
    val viewModel: DebugTokenViewModel = hiltViewModel()
    DebugToolsScreen(
        viewModel = viewModel,
        onNavigateBack = onNavigateBack,
    )
}
