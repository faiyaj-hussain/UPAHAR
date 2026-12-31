package com.example.feature.activity

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.toStringRes
import com.example.domain.model.GiftRequest
import com.example.domain.model.ItemStatus
import com.example.domain.model.RequestRules
import com.example.domain.model.RequestStatus
import com.example.ui.components.EmptyState
import com.example.ui.components.ErrorState
import com.example.ui.components.LoadingState
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharButtonSecondary
import com.example.ui.components.UpaharCard
import com.example.ui.components.UpaharConfirmDialog
import com.example.ui.components.UpaharListingImage
import com.example.ui.components.UpaharStatusBarAppearance
import com.example.ui.components.UpaharStatusChip
import com.example.ui.components.UpaharTextButton
import com.example.ui.components.chipIcon
import com.example.ui.components.chipTone
import com.example.ui.components.labelRes
import com.example.ui.components.rememberAnimationsEnabled
import com.example.ui.components.upaharColorSpec
import com.example.ui.components.upaharStateContentTransform
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrutalBorder
import com.example.ui.theme.CardShape
import com.example.ui.theme.Ink
import com.example.ui.theme.InkOnWarm
import com.example.ui.theme.PillShape
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.WarmYellow
import com.example.ui.theme.Warning
import com.example.ui.theme.WarningContainerLight

@Composable
fun ActivityScreen(
    uiState: ActivityUiState,
    actionState: ActivityActionState,
    onRetry: () -> Unit,
    onOpenGiftDetail: (String) -> Unit,
    onReviewRequests: (String) -> Unit,
    onOpenContactExchange: (requestId: String, itemId: String) -> Unit,
    onConfirmHandoff: (GiftRequest) -> Unit,
    onCancelMyRequest: (GiftRequest) -> Unit,
    onGiveItemClick: () -> Unit,
    onExploreGiftsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedSegment by rememberSaveable { mutableIntStateOf(0) }
    var requestToCancel by remember { mutableStateOf<GiftRequest?>(null) }
    var requestToConfirmHandoff by remember { mutableStateOf<GiftRequest?>(null) }

    // Light status bar icons over Activity's compact BrandGreen header
    UpaharStatusBarAppearance(lightIcons = true)

    requestToCancel?.let { req ->
        val isSelected = req.status == RequestStatus.SELECTED
        UpaharConfirmDialog(
            title = stringResource(
                if (isSelected) R.string.dialog_cancel_selected_title else R.string.dialog_cancel_pending_title
            ),
            message = stringResource(
                if (isSelected) R.string.dialog_cancel_selected_message else R.string.dialog_cancel_pending_message
            ),
            confirmLabel = stringResource(R.string.dialog_cancel_confirm),
            onConfirm = {
                requestToCancel = null
                onCancelMyRequest(req)
            },
            onDismiss = { requestToCancel = null },
            isDestructive = true,
        )
    }

    requestToConfirmHandoff?.let { req ->
        UpaharConfirmDialog(
            title = stringResource(R.string.dialog_handoff_title),
            message = stringResource(R.string.dialog_handoff_message),
            confirmLabel = stringResource(R.string.dialog_handoff_confirm),
            onConfirm = {
                requestToConfirmHandoff = null
                onConfirmHandoff(req)
            },
            onDismiss = { requestToConfirmHandoff = null },
        )
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Compact flat BrandGreen Tab Header with 2dp bottom ink seam (no gradient)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .background(BrandGreen)
                .drawWithContent {
                    drawContent()
                    val strokePx = UpaharDimens.BrutalBorderWidth.toPx()
                    drawLine(
                        color = BrutalBorder,
                        start = Offset(0f, size.height - strokePx / 2f),
                        end = Offset(size.width, size.height - strokePx / 2f),
                        strokeWidth = strokePx,
                    )
                }
                .statusBarsPadding()
                .padding(
                    start = UpaharDimens.ScreenHorizontalPadding,
                    end = UpaharDimens.ScreenHorizontalPadding,
                    top = UpaharDimens.Space16,
                    bottom = UpaharDimens.Space20,
                ),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space16),
                modifier = Modifier
                    .widthIn(max = UpaharDimens.MaxContentWidth)
                    .fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.activity_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = SurfaceWhite,
                )

                ActivitySegmentSwitch(
                    selectedSegment = selectedSegment,
                    onSelectSegment = { selectedSegment = it },
                )
            }
        }

        if (actionState.actionError != null) {
            UpaharCard(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(UpaharDimens.BrutalBorderWidth, MaterialTheme.colorScheme.error),
                contentPadding = PaddingValues(UpaharDimens.Space16),
                modifier = Modifier
                    .widthIn(max = UpaharDimens.MaxContentWidth)
                    .fillMaxWidth()
                    .padding(
                        start = UpaharDimens.ScreenHorizontalPadding,
                        end = UpaharDimens.ScreenHorizontalPadding,
                        top = UpaharDimens.Space12,
                    ),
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

        val animationsEnabled = rememberAnimationsEnabled()
        val contentKey = when (uiState) {
            ActivityUiState.Loading -> "loading"
            is ActivityUiState.Error -> "error"
            is ActivityUiState.Loaded -> "loaded_$selectedSegment"
        }

        AnimatedContent(
            targetState = contentKey,
            transitionSpec = { upaharStateContentTransform(animationsEnabled) },
            label = "activityContentTransition",
            modifier = Modifier.weight(1f),
        ) { stateKey ->
            when {
                stateKey == "loading" || uiState is ActivityUiState.Loading -> {
                    LoadingState(modifier = Modifier.fillMaxSize())
                }

                uiState is ActivityUiState.Error -> {
                    ErrorState(
                        message = stringResource(uiState.error.toStringRes()),
                        onRetry = onRetry,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                uiState is ActivityUiState.Loaded -> {
                    if (stateKey == "loaded_0") {
                    if (uiState.myGifts.isEmpty()) {
                        EmptyState(
                            icon = Icons.Outlined.CardGiftcard,
                            title = stringResource(R.string.activity_my_gifts_empty_title),
                            subtitle = stringResource(R.string.activity_my_gifts_empty_subtitle),
                            actionLabel = stringResource(R.string.home_fab_give),
                            onActionClick = onGiveItemClick,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                horizontal = UpaharDimens.ScreenHorizontalPadding,
                                vertical = UpaharDimens.Space20,
                            ),
                            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space16),
                            modifier = Modifier
                                .widthIn(max = UpaharDimens.MaxContentWidth)
                                .fillMaxSize()
                                .testTag("activity_my_gifts_list"),
                        ) {
                            items(uiState.myGifts, key = { it.item.id }) { row ->
                                MyGiftActivityCard(
                                    row = row,
                                    isBusy = actionState.isSubmittingAction &&
                                        actionState.busyRequestId == row.selectedRequest?.id,
                                    anyActionBusy = actionState.isSubmittingAction,
                                    onOpenGiftDetail = { onOpenGiftDetail(row.item.id) },
                                    onReviewRequests = { onReviewRequests(row.item.id) },
                                    onOpenContactExchange = { req ->
                                        onOpenContactExchange(req.id, row.item.id)
                                    },
                                    onConfirmHandoffClick = { req -> requestToConfirmHandoff = req },
                                )
                            }
                            item(key = "my_gifts_bottom_spacer") {
                                Spacer(modifier = Modifier.height(UpaharDimens.Space8))
                            }
                        }
                    }
                } else {
                    if (uiState.myRequests.isEmpty()) {
                        EmptyState(
                            icon = Icons.Outlined.CheckBox,
                            title = stringResource(R.string.activity_my_requests_empty_title),
                            subtitle = stringResource(R.string.activity_my_requests_empty_subtitle),
                            actionLabel = stringResource(R.string.activity_my_requests_explore_cta),
                            onActionClick = onExploreGiftsClick,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                horizontal = UpaharDimens.ScreenHorizontalPadding,
                                vertical = UpaharDimens.Space20,
                            ),
                            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space16),
                            modifier = Modifier
                                .widthIn(max = UpaharDimens.MaxContentWidth)
                                .fillMaxSize()
                                .testTag("activity_my_requests_list"),
                        ) {
                            items(uiState.myRequests, key = { it.id }) { req ->
                                MyRequestActivityCard(
                                    request = req,
                                    isBusy = actionState.isSubmittingAction &&
                                        actionState.busyRequestId == req.id,
                                    anyActionBusy = actionState.isSubmittingAction,
                                    onOpenGiftDetail = { onOpenGiftDetail(req.itemId) },
                                    onOpenContactExchange = {
                                        onOpenContactExchange(req.id, req.itemId)
                                    },
                                    onCancelClick = { requestToCancel = req },
                                )
                            }
                            item(key = "my_requests_bottom_spacer") {
                                Spacer(modifier = Modifier.height(UpaharDimens.Space8))
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivitySegmentSwitch(
    selectedSegment: Int,
    onSelectSegment: (Int) -> Unit,
) {
    Surface(
        shape = PillShape,
        color = SurfaceWhite,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(UpaharDimens.BrutalBorderWidth, BrutalBorder),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = UpaharDimens.MinTouchTarget),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ActivitySegmentTab(
                label = stringResource(R.string.activity_tab_my_gifts),
                selected = selectedSegment == 0,
                onClick = { onSelectSegment(0) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("activity_segment_my_gifts"),
            )
            ActivitySegmentTab(
                label = stringResource(R.string.activity_tab_my_requests),
                selected = selectedSegment == 1,
                onClick = { onSelectSegment(1) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("activity_segment_my_requests"),
            )
        }
    }
}

@Composable
private fun ActivitySegmentTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val containerColor by animateColorAsState(
        targetValue = if (selected) WarmYellow else Color.Transparent,
        animationSpec = upaharColorSpec(animationsEnabled),
        label = "activitySegmentBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) InkOnWarm else Ink,
        animationSpec = upaharColorSpec(animationsEnabled),
        label = "activitySegmentFg",
    )

    Surface(
        shape = PillShape,
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .clip(PillShape)
            .semantics { this.selected = selected }
            .clickable(role = Role.Tab, onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = UpaharDimens.Space12, vertical = UpaharDimens.Space8),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MyGiftActivityCard(
    row: MyGiftActivityItem,
    isBusy: Boolean,
    anyActionBusy: Boolean,
    onOpenGiftDetail: () -> Unit,
    onReviewRequests: () -> Unit,
    onOpenContactExchange: (GiftRequest) -> Unit,
    onConfirmHandoffClick: (GiftRequest) -> Unit,
) {
    val item = row.item
    val selectedReq = row.selectedRequest

    UpaharCard(
        contentPadding = PaddingValues(UpaharDimens.CardPadding),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("activity_my_gift_${item.id}"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .clickable(onClick = onOpenGiftDetail),
            ) {
                GiftThumbnail(
                    photoUrl = item.primaryPhotoUrl,
                    title = item.title,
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
                    val subtitleText = when {
                        item.status == ItemStatus.RESERVED && selectedReq != null ->
                            stringResource(R.string.activity_selected_recipient_line, selectedReq.requesterName)
                        item.status == ItemStatus.AVAILABLE && row.pendingRequestCount == 1 ->
                            stringResource(R.string.activity_requests_count_single)
                        item.status == ItemStatus.AVAILABLE && row.pendingRequestCount > 1 ->
                            stringResource(R.string.activity_requests_count_plural, row.pendingRequestCount)
                        item.status == ItemStatus.AVAILABLE ->
                            stringResource(R.string.activity_no_requests_yet)
                        else -> item.areaLabel
                    }
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (item.status == ItemStatus.RESERVED && item.reservationExpiresAtEpochMillis != null) {
                val nowMillis = remember(item.reservationExpiresAtEpochMillis) { System.currentTimeMillis() }
                val remaining = RequestRules.formatReservationRemaining(
                    item.reservationExpiresAtEpochMillis,
                    nowMillis,
                )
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
                            text = if (remaining != null) {
                                stringResource(R.string.gift_detail_reservation_expires, remaining)
                            } else {
                                stringResource(R.string.gift_detail_reservation_expired_pending)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Warning,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                when (item.status) {
                    ItemStatus.AVAILABLE -> {
                        if (row.pendingRequestCount > 0) {
                            UpaharButtonPrimary(
                                text = stringResource(
                                    R.string.gift_detail_review_requests_button,
                                    row.pendingRequestCount,
                                ),
                                onClick = onReviewRequests,
                                enabled = !anyActionBusy,
                                modifier = Modifier.testTag("activity_review_requests_${item.id}"),
                            )
                        } else {
                            UpaharButtonSecondary(
                                text = stringResource(R.string.activity_view_details),
                                onClick = onOpenGiftDetail,
                                modifier = Modifier.testTag("activity_view_gift_${item.id}"),
                            )
                        }
                    }

                    ItemStatus.RESERVED -> {
                        if (selectedReq != null) {
                            UpaharButtonPrimary(
                                text = stringResource(R.string.contact_exchange_cta_open),
                                onClick = { onOpenContactExchange(selectedReq) },
                                enabled = !anyActionBusy,
                                modifier = Modifier.testTag("activity_contact_sharing_${item.id}"),
                            )
                            UpaharButtonSecondary(
                                text = stringResource(R.string.gift_detail_confirm_handoff_button),
                                onClick = { onConfirmHandoffClick(selectedReq) },
                                enabled = !anyActionBusy,
                                isLoading = isBusy,
                                modifier = Modifier.testTag("activity_confirm_handoff_${item.id}"),
                            )
                        }
                        UpaharTextButton(
                            text = stringResource(R.string.activity_manage_reservation),
                            onClick = onReviewRequests,
                            enabled = !anyActionBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("activity_manage_reservation_${item.id}"),
                        )
                    }

                    ItemStatus.GIVEN, ItemStatus.REMOVED -> {
                        UpaharButtonSecondary(
                            text = stringResource(R.string.activity_view_details),
                            onClick = onOpenGiftDetail,
                            modifier = Modifier.testTag("activity_view_gift_${item.id}"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MyRequestActivityCard(
    request: GiftRequest,
    isBusy: Boolean,
    anyActionBusy: Boolean,
    onOpenGiftDetail: () -> Unit,
    onOpenContactExchange: () -> Unit,
    onCancelClick: () -> Unit,
) {
    UpaharCard(
        contentPadding = PaddingValues(UpaharDimens.CardPadding),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("activity_my_request_${request.id}"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .clickable(onClick = onOpenGiftDetail),
            ) {
                GiftThumbnail(
                    photoUrl = request.itemPhotoUrl,
                    title = request.itemTitle,
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space4),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = request.itemTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    UpaharStatusChip(
                        label = stringResource(request.status.labelRes()),
                        tone = request.status.chipTone(),
                        icon = request.status.chipIcon(),
                    )
                    Text(
                        text = stringResource(
                            when (request.status) {
                                RequestStatus.PENDING -> R.string.activity_request_waiting_owner
                                RequestStatus.SELECTED -> R.string.activity_request_selected_note
                                RequestStatus.DECLINED -> R.string.activity_request_declined_note
                                RequestStatus.CANCELLED -> R.string.activity_request_cancelled_note
                                RequestStatus.EXPIRED -> R.string.activity_request_expired_note
                                RequestStatus.COMPLETED -> R.string.activity_request_completed_note
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                if (request.status == RequestStatus.SELECTED) {
                    UpaharButtonPrimary(
                        text = stringResource(R.string.contact_exchange_cta_confirm),
                        onClick = onOpenContactExchange,
                        enabled = !anyActionBusy,
                        modifier = Modifier.testTag("activity_request_contact_sharing_${request.id}"),
                    )
                }

                if (request.isCancellableByRequester) {
                    UpaharButtonSecondary(
                        text = stringResource(R.string.gift_detail_cancel_request_button),
                        onClick = onCancelClick,
                        enabled = !anyActionBusy,
                        isLoading = isBusy,
                        isDestructive = true,
                        modifier = Modifier.testTag("activity_cancel_request_${request.id}"),
                    )
                } else {
                    UpaharButtonSecondary(
                        text = stringResource(R.string.activity_view_details),
                        onClick = onOpenGiftDetail,
                        modifier = Modifier.testTag("activity_view_requested_gift_${request.id}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun GiftThumbnail(
    photoUrl: String?,
    title: String,
) {
    UpaharListingImage(
        model = photoUrl,
        contentDescription = stringResource(R.string.gift_photo_cd, title),
        placeholderIconSize = 24.dp,
        modifier = Modifier
            .size(72.dp)
            .clip(CardShape)
            .border(UpaharDimens.BrutalBorderWidth, BrutalBorder, CardShape),
    )
}
