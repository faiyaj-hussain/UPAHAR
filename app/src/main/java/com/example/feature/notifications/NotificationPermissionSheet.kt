package com.example.feature.notifications

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharButtonSecondary
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.PillShape
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.UpaharDimens

/**
 * Calm contextual Android 13+ notification prompt shown after the user's first gift request
 * or first recipient selection. Never shown on cold launch or sign-in.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationPermissionSheet(
    onAllowClicked: () -> Unit,
    onNotNowClicked: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onNotNowClicked,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = UpaharDimens.Space24, vertical = UpaharDimens.Space8)
                .navigationBarsPadding()
                .testTag("notification_permission_sheet"),
        ) {
            Surface(
                shape = PillShape,
                color = SoftGreen,
                modifier = Modifier.size(56.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsActive,
                    contentDescription = null,
                    tint = BrandGreen,
                    modifier = Modifier.padding(14.dp),
                )
            }

            Text(
                text = stringResource(R.string.notifications_prompt_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Text(
                text = stringResource(R.string.notifications_prompt_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(UpaharDimens.Space4))

            UpaharButtonPrimary(
                text = stringResource(R.string.notifications_prompt_allow),
                onClick = onAllowClicked,
                modifier = Modifier.testTag("notification_prompt_allow_button"),
            )

            UpaharButtonSecondary(
                text = stringResource(R.string.notifications_prompt_not_now),
                onClick = onNotNowClicked,
                modifier = Modifier.testTag("notification_prompt_not_now_button"),
            )

            Spacer(modifier = Modifier.height(UpaharDimens.Space8))
        }
    }
}
