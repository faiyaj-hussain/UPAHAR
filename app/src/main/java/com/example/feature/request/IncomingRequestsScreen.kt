package com.example.feature.request

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppConfig
import com.example.core.toStringRes
import com.example.domain.model.GiftRequest
import com.example.domain.model.ItemStatus
import com.example.domain.model.ReportDraft
import com.example.domain.model.ReportTargetType
import com.example.domain.model.RequestRules
import com.example.feature.safety.ReportBottomSheet
import com.example.ui.components.EmptyState
import com.example.ui.components.ErrorState
import com.example.ui.components.LoadingState
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharButtonSecondary
import com.example.ui.components.UpaharCard
import com.example.ui.components.UpaharConfirmDialog
import com.example.ui.components.UpaharListingImage
import com.example.ui.components.UpaharStatusChip
import com.example.ui.components.UpaharTextButton
import com.example.ui.components.UpaharTopBar
import com.example.ui.components.chipIcon
import com.example.ui.components.chipTone
import com.example.ui.components.labelRes
import com.example.ui.theme.BrandGreenDark
import com.example.ui.theme.BrutalBorder
import com.example.ui.theme.CardShape
import com.example.ui.theme.InkOnWarm
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SurfaceAlt
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.Warning
import com.example.ui.theme.WarningContainerLight

private enum class OwnerDialogType {
    SELECT,
    DECLINE,
    RELEASE,
    HANDOFF,
}

private data class PendingOwnerDialog(
    val type: OwnerDialogType,
    val request: GiftRequest,
)

@Composable
fun IncomingRequestsScreen(
    uiState: IncomingRequestsUiState,
    actionState: IncomingRequestsActionState,
    onSelectRecipient: (GiftRequest) -> Unit,
    onDeclineRequest: (GiftRequest) -> Unit,
    onOpenContactExchange: (requestId: String, itemId: String) -> Unit,
    onReleaseReservation: (GiftRequest) -> Unit,
    onConfirmHandoff: (GiftRequest) -> Unit,
    onSubmitReport: (draft: ReportDraft, alsoBlockRequester: Boolean, requesterName: String?) -> Unit,
    onBlockRequester: (requesterUid: String, requesterName: String?) -> Unit,
    onRetry: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingDialog by remember { mutableStateOf<PendingOwnerDialog?>(null) }
    var requestToReport by remember { mutableStateOf<GiftRequest?>(null) }
    var requestToBlock by remember { mutableStateOf<GiftRequest?>(null) }

    pendingDialog?.let { dialog ->
        when (dialog.type) {
            OwnerDialogType.SELECT -> UpaharConfirmDialog(
                title = stringResource(R.string.dialog_select_title, dialog.request.requesterName),
                message = stringResource(R.string.dialog_select_message, AppConfig.RESERVATION_EXPIRY_HOURS),
                confirmLabel = stringResource(R.string.dialog_select_confirm),
                onConfirm = {
                    pendingDialog = null
                    onSelectRecipient(dialog.request)
                },
                onDismiss = { pendingDialog = null },
            )

            OwnerDialogType.DECLINE -> UpaharConfirmDialog(
                title = stringResource(R.string.dialog_decline_title, dialog.request.requesterName),
                message = stringResource(R.string.dialog_decline_message),
                confirmLabel = stringResource(R.string.dialog_decline_confirm),
                onConfirm = {
                    pendingDialog = null
                    onDeclineRequest(dialog.request)
                },
                onDismiss = { pendingDialog = null },
                isDestructive = true,
            )

            OwnerDialogType.RELEASE -> UpaharConfirmDialog(
                title = stringResource(R.string.dialog_release_title),
                message = stringResource(R.string.dialog_release_message),
                confirmLabel = stringResource(R.string.dialog_release_confirm),
                onConfirm = {
                    pendingDialog = null
                    onReleaseReservation(dialog.request)
                },
                onDismiss = { pendingDialog = null },
                isDestructive = true,
            )

            OwnerDialogType.HANDOFF -> UpaharConfirmDialog(
                title = stringResource(R.string.dialog_handoff_title),
                message = stringResource(R.string.dialog_handoff_message),
                confirmLabel = stringResource(R.string.dialog_handoff_confirm),
                onConfirm = {
                    pendingDialog = null
                    onConfirmHandoff(dialog.request)
                },
                onDismiss = { pendingDialog = null },
            )
        }
    }

    requestToReport?.let { req ->
        ReportBottomSheet(
            targetType = ReportTargetType.USER,
            targetId = req.requesterId,
            targetOwnerId = req.requesterId,
            targetTitle = req.requesterName,
            neighborNameForBlock = req.requesterName,
            showAlsoBlockOption = true,
            isSubmitting = actionState.isSubmittingAction,
            onDismiss = { requestToReport = null },
            onSubmit = { draft, alsoBlock ->
                requestToReport = null
                onSubmitReport(draft, alsoBlock, req.requesterName)
            },
        )
    }

    requestToBlock?.let { req ->
        UpaharConfirmDialog(
            title = if (req.requesterName.isNotBlank()) {
                stringResource(R.string.dialog_block_title, req.requesterName)
            } else {
                stringResource(R.string.dialog_block_title_generic)
            },
            message = stringResource(R.string.dialog_block_message),
            confirmLabel = stringResource(R.string.dialog_block_confirm),
            isDestructive = true,
            onConfirm = {
                requestToBlock = null
                onBlockRequester(req.requesterId, req.requesterName)
            },
            onDismiss = { requestToBlock = null },
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            UpaharTopBar(
                title = stringResource(R.string.requests_received_title),
                onNavigateBack = onNavigateBack,
                backTestTag = "requests_received_back_button",
            )
        },
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        when (uiState) {
            IncomingRequestsUiState.Loading -> {
                LoadingState(modifier = Modifier.padding(innerPadding))
            }

            IncomingRequestsUiState.NotFound -> {
                EmptyState(
                    icon = Icons.Outlined.Inventory2,
                    title = stringResource(R.string.gift_detail_not_found_title),
                    subtitle = stringResource(R.string.gift_detail_not_found_subtitle),
                    modifier = Modifier.padding(innerPadding),
                )
            }

            is IncomingRequestsUiState.Error -> {
                ErrorState(
                    message = stringResource(uiState.error.toStringRes()),
                    onRetry = onRetry,
                    modifier = Modifier.padding(innerPadding),
                )
            }

            is IncomingRequestsUiState.Loaded -> {
                val item = uiState.item
                val totalActiveCount = uiState.pendingRequests.size + if (uiState.selectedRequest != null) 1 else 0

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            horizontal = UpaharDimens.ScreenHorizontalPadding,
                            vertical = UpaharDimens.Space16,
                        ),
                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space16),
                        modifier = Modifier
                            .widthIn(max = UpaharDimens.MaxContentWidth)
                            .fillMaxSize()
                            .navigationBarsPadding(),
                    ) {
                        // 1. Gift Summary Card
                        item(key = "gift_summary") {
                            UpaharCard(
                                contentPadding = PaddingValues(UpaharDimens.Space16),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    UpaharListingImage(
                                        model = item.primaryPhotoUrl,
                                        contentDescription = stringResource(R.string.gift_photo_cd, item.title),
                                        placeholderIconSize = 24.dp,
                                        modifier = Modifier
                                            .size(72.dp)
                                            .clip(CardShape)
                                            .border(UpaharDimens.BrutalBorderWidth, BrutalBorder, CardShape),
                                    )
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space4),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        UpaharStatusChip(
                                            label = stringResource(item.status.labelRes()),
                                            tone = item.status.chipTone(),
                                            icon = item.status.chipIcon(),
                                        )
                                        Text(
                                            text = when (totalActiveCount) {
                                                0 -> stringResource(R.string.activity_no_requests_yet)
                                                1 -> stringResource(R.string.requests_received_count_single)
                                                else -> stringResource(
                                                    R.string.requests_received_count_plural,
                                                    totalActiveCount,
                                                )
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        // Action error banner (non-clickable: 2dp error border, zero shadow)
                        if (actionState.actionError != null) {
                            item(key = "action_error") {
                                UpaharCard(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    border = BorderStroke(UpaharDimens.BrutalBorderWidth, MaterialTheme.colorScheme.error),
                                    contentPadding = PaddingValues(UpaharDimens.Space16),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(18.dp),
                                        )
                                        Text(
                                            text = stringResource(actionState.actionError.toStringRes()),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }

                        // 2. Policy Notice when Available (non-clickable: 2dp ink border, zero shadow)
                        if (item.status == ItemStatus.AVAILABLE) {
                            item(key = "policy_notice") {
                                UpaharCard(
                                    containerColor = WarningContainerLight,
                                    contentPadding = PaddingValues(UpaharDimens.Space16),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = SurfaceWhite,
                                            modifier = Modifier.size(34.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Info,
                                                    contentDescription = null,
                                                    tint = Warning,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = stringResource(
                                                R.string.requests_received_policy_notice,
                                                AppConfig.RESERVATION_EXPIRY_HOURS,
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = InkOnWarm,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }

                        // 3. Selected Recipient Card (when Reserved or Given)
                        val selectedReq = uiState.selectedRequest
                        if (selectedReq != null) {
                            item(key = "selected_header") {
                                Text(
                                    text = stringResource(R.string.requests_received_selected_header),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(top = UpaharDimens.Space8),
                                )
                            }
                            item(key = "selected_${selectedReq.id}") {
                                SelectedRecipientCard(
                                    request = selectedReq,
                                    itemStatus = item.status,
                                    reservationExpiresAtEpochMillis = item.reservationExpiresAtEpochMillis,
                                    isOwner = uiState.isOwner,
                                    isBusy = actionState.busyRequestId == selectedReq.id && actionState.isSubmittingAction,
                                    anyActionBusy = actionState.isSubmittingAction,
                                    onOpenContactExchangeClick = {
                                        onOpenContactExchange(selectedReq.id, item.id)
                                    },
                                    onConfirmHandoffClick = {
                                        pendingDialog = PendingOwnerDialog(OwnerDialogType.HANDOFF, selectedReq)
                                    },
                                    onReleaseClick = {
                                        pendingDialog = PendingOwnerDialog(OwnerDialogType.RELEASE, selectedReq)
                                    },
                                    onReportClick = { requestToReport = selectedReq },
                                    onBlockClick = { requestToBlock = selectedReq },
                                )
                            }
                        }

                        // 4. Pending Requests List (when Available)
                        if (uiState.pendingRequests.isNotEmpty()) {
                            items(
                                items = uiState.pendingRequests,
                                key = { "pending_${it.id}" },
                            ) { req ->
                                PendingRequestCard(
                                    request = req,
                                    canAct = uiState.isOwner && item.status == ItemStatus.AVAILABLE,
                                    isBusy = actionState.busyRequestId == req.id && actionState.isSubmittingAction,
                                    anyActionBusy = actionState.isSubmittingAction,
                                    onSelectClick = {
                                        pendingDialog = PendingOwnerDialog(OwnerDialogType.SELECT, req)
                                    },
                                    onDeclineClick = {
                                        pendingDialog = PendingOwnerDialog(OwnerDialogType.DECLINE, req)
                                    },
                                    onReportClick = { requestToReport = req },
                                    onBlockClick = { requestToBlock = req },
                                )
                            }
                        } else if (selectedReq == null && uiState.pastRequests.isEmpty()) {
                            item(key = "empty_requests") {
                                EmptyState(
                                    icon = Icons.Outlined.Inbox,
                                    title = stringResource(R.string.requests_received_empty_title),
                                    subtitle = stringResource(R.string.requests_received_empty_subtitle),
                                )
                            }
                        }

                        // 5. Past Requests (Declined / Cancelled / Expired)
                        if (uiState.pastRequests.isNotEmpty()) {
                            item(key = "past_header") {
                                Text(
                                    text = stringResource(R.string.requests_received_other_header),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = UpaharDimens.Space8),
                                )
                            }
                            items(
                                items = uiState.pastRequests,
                                key = { "past_${it.id}" },
                            ) { req ->
                                PastRequestCard(request = req)
                            }
                        }

                        item(key = "bottom_spacer") {
                            Spacer(modifier = Modifier.height(UpaharDimens.Space16))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingRequestCard(
    request: GiftRequest,
    canAct: Boolean,
    isBusy: Boolean,
    anyActionBusy: Boolean,
    onSelectClick: () -> Unit,
    onDeclineClick: () -> Unit,
    onReportClick: () -> Unit,
    onBlockClick: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    UpaharCard(
        contentPadding = PaddingValues(UpaharDimens.CardPadding),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("incoming_request_card_${request.id}"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space2),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = request.requesterName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = formatRelativeTime(request.createdAtEpochMillis),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                UpaharStatusChip(
                    label = stringResource(request.status.labelRes()),
                    tone = request.status.chipTone(),
                    icon = request.status.chipIcon(),
                )

                RequesterSafetyMenu(
                    requestId = request.id,
                    expanded = menuExpanded,
                    enabled = !anyActionBusy,
                    onOpen = { menuExpanded = true },
                    onDismiss = { menuExpanded = false },
                    onReportClick = {
                        menuExpanded = false
                        onReportClick()
                    },
                    onBlockClick = {
                        menuExpanded = false
                        onBlockClick()
                    },
                )
            }

            Surface(
                shape = CardShape,
                color = SurfaceAlt,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "\"${request.message}\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(UpaharDimens.Space16),
                )
            }

            if (canAct) {
                Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space4)) {
                    UpaharButtonPrimary(
                        text = stringResource(R.string.requests_received_select_button),
                        onClick = onSelectClick,
                        enabled = !anyActionBusy,
                        isLoading = isBusy,
                        modifier = Modifier.testTag("select_recipient_button_${request.id}"),
                    )
                    UpaharTextButton(
                        text = stringResource(R.string.requests_received_decline_button),
                        onClick = onDeclineClick,
                        enabled = !anyActionBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("decline_request_button_${request.id}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectedRecipientCard(
    request: GiftRequest,
    itemStatus: ItemStatus,
    reservationExpiresAtEpochMillis: Long?,
    isOwner: Boolean,
    isBusy: Boolean,
    anyActionBusy: Boolean,
    onOpenContactExchangeClick: () -> Unit,
    onConfirmHandoffClick: () -> Unit,
    onReleaseClick: () -> Unit,
    onReportClick: () -> Unit,
    onBlockClick: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val nowMillis = remember(reservationExpiresAtEpochMillis) { System.currentTimeMillis() }
    val remainingLabel = reservationExpiresAtEpochMillis?.let {
        RequestRules.formatReservationRemaining(it, nowMillis)
    }

    UpaharCard(
        contentPadding = PaddingValues(UpaharDimens.CardPadding),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("selected_recipient_card_${request.id}"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = request.requesterName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                UpaharStatusChip(
                    label = stringResource(request.status.labelRes()),
                    tone = request.status.chipTone(),
                    icon = request.status.chipIcon(),
                )
                RequesterSafetyMenu(
                    requestId = request.id,
                    expanded = menuExpanded,
                    enabled = !anyActionBusy,
                    onOpen = { menuExpanded = true },
                    onDismiss = { menuExpanded = false },
                    onReportClick = {
                        menuExpanded = false
                        onReportClick()
                    },
                    onBlockClick = {
                        menuExpanded = false
                        onBlockClick()
                    },
                )
            }

            if (itemStatus == ItemStatus.RESERVED && reservationExpiresAtEpochMillis != null) {
                Surface(
                    shape = CardShape,
                    color = WarningContainerLight,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                        modifier = Modifier.padding(
                            horizontal = UpaharDimens.Space12,
                            vertical = UpaharDimens.Space8,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = Warning,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (remainingLabel != null) {
                                stringResource(R.string.gift_detail_reservation_expires, remainingLabel)
                            } else {
                                stringResource(R.string.gift_detail_reservation_expired_pending)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Warning,
                        )
                    }
                }
            }

            Surface(
                shape = CardShape,
                color = SurfaceAlt,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "\"${request.message}\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(UpaharDimens.Space16),
                )
            }

            if (isOwner && itemStatus == ItemStatus.RESERVED) {
                Surface(
                    shape = CardShape,
                    color = SoftGreen,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.requests_received_contact_m4_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandGreenDark,
                        modifier = Modifier.padding(UpaharDimens.Space12),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                    UpaharButtonPrimary(
                        text = stringResource(R.string.contact_exchange_cta_open),
                        onClick = onOpenContactExchangeClick,
                        enabled = !anyActionBusy,
                        modifier = Modifier.testTag("open_contact_sharing_button_${request.id}"),
                    )
                    UpaharButtonSecondary(
                        text = stringResource(R.string.gift_detail_confirm_handoff_button),
                        onClick = onConfirmHandoffClick,
                        enabled = !anyActionBusy,
                        isLoading = isBusy,
                        modifier = Modifier.testTag("confirm_handoff_button_${request.id}"),
                    )
                    Spacer(modifier = Modifier.height(UpaharDimens.Space4))
                    UpaharTextButton(
                        text = stringResource(R.string.requests_received_release_button),
                        onClick = onReleaseClick,
                        enabled = !anyActionBusy,
                        isDestructive = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("release_reservation_button_${request.id}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun PastRequestCard(request: GiftRequest) {
    UpaharCard(
        contentPadding = PaddingValues(UpaharDimens.Space16),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = request.requesterName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                UpaharStatusChip(
                    label = stringResource(request.status.labelRes()),
                    tone = request.status.chipTone(),
                    icon = request.status.chipIcon(),
                )
            }
            Text(
                text = "\"${request.message}\"",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RequesterSafetyMenu(
    requestId: String,
    expanded: Boolean,
    enabled: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onReportClick: () -> Unit,
    onBlockClick: () -> Unit,
) {
    Box {
        IconButton(
            onClick = onOpen,
            enabled = enabled,
            modifier = Modifier.testTag("request_safety_menu_$requestId"),
        ) {
            Icon(
                imageVector = Icons.Outlined.MoreVert,
                contentDescription = stringResource(R.string.safety_menu_cd),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            shape = CardShape,
            containerColor = SurfaceWhite,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(UpaharDimens.BrutalBorderWidth, BrutalBorder),
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.safety_action_report_neighbor)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Flag,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                },
                onClick = onReportClick,
                modifier = Modifier.testTag("request_report_menu_item_$requestId"),
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.safety_action_block_neighbor)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Block,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                },
                onClick = onBlockClick,
                modifier = Modifier.testTag("request_block_menu_item_$requestId"),
            )
        }
    }
}

@Composable
private fun formatRelativeTime(createdAtEpochMillis: Long?): String {
    if (createdAtEpochMillis == null) return stringResource(R.string.requests_received_just_now)
    val diffMillis = (System.currentTimeMillis() - createdAtEpochMillis).coerceAtLeast(0L)
    val minutes = diffMillis / 60_000L
    val hours = minutes / 60L
    val days = hours / 24L
    return when {
        minutes < 2L -> stringResource(R.string.requests_received_just_now)
        minutes < 60L -> stringResource(R.string.requests_received_minutes_ago, minutes.toInt())
        hours < 24L -> stringResource(R.string.requests_received_hours_ago, hours.toInt())
        else -> stringResource(R.string.requests_received_days_ago, days.toInt())
    }
}
