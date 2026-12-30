package com.example.feature.safety

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.toStringRes
import com.example.domain.model.BlockedUser
import com.example.ui.components.EmptyState
import com.example.ui.components.ErrorState
import com.example.ui.components.LoadingState
import com.example.ui.components.UpaharButtonSecondary
import com.example.ui.components.UpaharCard
import com.example.ui.components.UpaharConfirmDialog
import com.example.ui.components.UpaharTopBar
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.UpaharDimens

@Composable
fun BlockedUsersScreen(
    onNavigateBack: () -> Unit,
    onUnblocked: () -> Unit = {},
    viewModel: BlockedUsersViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val actionState by viewModel.actionState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    var pendingUnblockUser by remember { mutableStateOf<BlockedUser?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is BlockedUsersEvent.UserUnblocked -> {
                    onUnblocked()
                    val name = event.displayName.ifBlank {
                        resources.getString(R.string.blocked_users_fallback_name)
                    }
                    snackbarHostState.showSnackbar(
                        resources.getString(R.string.snackbar_user_unblocked, name),
                    )
                }
            }
        }
    }

    LaunchedEffect(actionState.actionError) {
        val err = actionState.actionError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(resources.getString(err.toStringRes()))
        viewModel.clearError()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding(),
            )
        },
        topBar = {
            UpaharTopBar(
                title = stringResource(R.string.blocked_users_title),
                onNavigateBack = onNavigateBack,
                backTestTag = "blocked_users_back_button",
            )
        },
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
        ) {
            when (val state = uiState) {
                BlockedUsersUiState.Loading -> LoadingState()
                is BlockedUsersUiState.Error -> ErrorState(
                    message = stringResource(state.error.toStringRes()),
                    onRetry = viewModel::retry,
                )
                is BlockedUsersUiState.Loaded -> {
                    if (state.blockedUsers.isEmpty()) {
                        EmptyState(
                            icon = Icons.Outlined.Block,
                            title = stringResource(R.string.blocked_users_empty_title),
                            subtitle = stringResource(R.string.blocked_users_empty_subtitle),
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                horizontal = UpaharDimens.ScreenHorizontalPadding,
                                vertical = UpaharDimens.Space16,
                            ),
                            verticalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing),
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = UpaharDimens.MaxContentWidth)
                                .testTag("blocked_users_list"),
                        ) {
                            item(key = "header_note") {
                                Text(
                                    text = stringResource(R.string.blocked_users_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(UpaharDimens.Space4))
                            }
                            items(
                                items = state.blockedUsers,
                                key = { it.blockedUid },
                            ) { user ->
                                BlockedUserCard(
                                    user = user,
                                    isUnblocking = actionState.busyUid == user.blockedUid,
                                    isAnyBusy = actionState.busyUid != null,
                                    onUnblockClick = { pendingUnblockUser = user },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingUnblockUser?.let { target ->
        val displayName = target.blockedDisplayName.ifBlank {
            stringResource(R.string.blocked_users_fallback_name)
        }
        UpaharConfirmDialog(
            title = stringResource(R.string.dialog_unblock_title, displayName),
            message = stringResource(R.string.dialog_unblock_message),
            confirmLabel = stringResource(R.string.dialog_unblock_confirm),
            onConfirm = {
                pendingUnblockUser = null
                viewModel.unblockUser(target)
            },
            onDismiss = { pendingUnblockUser = null },
        )
    }
}

@Composable
private fun BlockedUserCard(
    user: BlockedUser,
    isUnblocking: Boolean,
    isAnyBusy: Boolean,
    onUnblockClick: () -> Unit,
) {
    val displayName = user.blockedDisplayName.ifBlank {
        stringResource(R.string.blocked_users_fallback_name)
    }
    val initial = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "N"

    UpaharCard(
        contentPadding = PaddingValues(
            horizontal = UpaharDimens.Space16,
            vertical = UpaharDimens.Space12,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("blocked_user_card_${user.blockedUid}"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(SoftGreen),
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(modifier = Modifier.width(UpaharDimens.Space12))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(UpaharDimens.Space8))
            UpaharButtonSecondary(
                text = stringResource(R.string.blocked_users_unblock_button),
                onClick = onUnblockClick,
                enabled = !isAnyBusy,
                isLoading = isUnblocking,
                fillMaxWidth = false,
                modifier = Modifier.testTag("unblock_user_${user.blockedUid}"),
            )
        }
    }
}
