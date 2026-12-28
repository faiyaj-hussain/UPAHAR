package com.example.feature.listing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.R
import com.example.core.GeohashUtils
import com.example.core.toStringRes
import com.example.domain.model.GiftRequest
import com.example.domain.model.ItemStatus
import com.example.domain.model.ReportDraft
import com.example.domain.model.ReportTargetType
import com.example.domain.model.RequestRules
import com.example.domain.model.RequestStatus
import com.example.feature.safety.ReportBottomSheet
import com.example.ui.components.EmptyState
import com.example.ui.components.ErrorState
import com.example.ui.components.LoadingState
import com.example.ui.components.StatusChipTone
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharButtonSecondary
import com.example.ui.components.UpaharConfirmDialog
import com.example.ui.components.UpaharListingImage
import com.example.ui.components.UpaharStatusChip
import com.example.ui.components.chipIcon
import com.example.ui.components.chipTone
import com.example.ui.components.labelRes
import com.example.ui.theme.InkMuted
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SurfaceAlt
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.UpaharShapes
import com.example.ui.theme.Warning

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GiftDetailScreen(
    uiState: GiftDetailUiState,
    actionState: GiftDetailActionState,
    onRetry: () -> Unit,
    onEditClick: (String) -> Unit,
    onConfirmSoftRemove: () -> Unit,
    onRequestGiftClick: (String) -> Unit,
    onReviewRequestsClick: (String) -> Unit,
    onOpenContactExchange: (requestId: String, itemId: String) -> Unit,
    onCancelOwnRequest: (GiftRequest) -> Unit,
    onConfirmHandoff: (GiftRequest) -> Unit,
    onSubmitReport: (draft: ReportDraft, alsoBlockOwner: Boolean) -> Unit,
    onBlockOwner: (ownerUid: String, ownerName: String?) -> Unit,
    onOpenBlockedUsers: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showRemoveDialog by remember { mutableStateOf(false) }
    var requestToCancel by remember { mutableStateOf<GiftRequest?>(null) }
    var requestToConfirmHandoff by remember { mutableStateOf<GiftRequest?>(null) }
    var showSafetyMenu by remember { mutableStateOf(false) }
    var showReportSheet by remember { mutableStateOf(false) }
    var showBlockOwnerDialog by remember { mutableStateOf(false) }

    val loaded = uiState as? GiftDetailUiState.Loaded

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = stringResource(R.string.gift_detail_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onNavigateBack,
                                modifier = Modifier.testTag("gift_detail_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.action_back),
                                )
                            }
                        },
                        actions = {
                            if (loaded != null && loaded.isOwner && loaded.item.isEditableByOwner) {
                                IconButton(
                                    onClick = { onEditClick(loaded.item.id) },
                                    enabled = !actionState.isAnyBusy,
                                    modifier = Modifier.testTag("gift_detail_edit_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = stringResource(R.string.gift_detail_action_edit),
                                    )
                                }
                                IconButton(
                                    onClick = { showRemoveDialog = true },
                                    enabled = !actionState.isAnyBusy,
                                    modifier = Modifier.testTag("gift_detail_remove_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = stringResource(R.string.gift_detail_action_remove),
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            } else if (loaded != null && !loaded.isOwner) {
                                Box {
                                    IconButton(
                                        onClick = { showSafetyMenu = true },
                                        enabled = !actionState.isAnyBusy,
                                        modifier = Modifier.testTag("gift_detail_safety_menu_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.MoreVert,
                                            contentDescription = stringResource(R.string.safety_menu_cd),
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showSafetyMenu,
                                        onDismissRequest = { showSafetyMenu = false },
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.safety_action_report_listing)) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Outlined.Flag,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error,
                                                )
                                            },
                                            onClick = {
                                                showSafetyMenu = false
                                                showReportSheet = true
                                            },
                                            modifier = Modifier.testTag("gift_detail_report_menu_item"),
                                        )
                                        if (!loaded.isOwnerBlocked) {
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.safety_action_block_neighbor)) },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Block,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.error,
                                                    )
                                                },
                                                onClick = {
                                                    showSafetyMenu = false
                                                    showBlockOwnerDialog = true
                                                },
                                                modifier = Modifier.testTag("gift_detail_block_menu_item"),
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }
        },
        bottomBar = {
            if (loaded != null) {
                GiftDetailBottomBar(
                    uiState = loaded,
                    actionState = actionState,
                    onRequestGiftClick = { onRequestGiftClick(loaded.item.id) },
                    onReviewRequestsClick = { onReviewRequestsClick(loaded.item.id) },
                    onOpenContactExchange = { req -> onOpenContactExchange(req.id, loaded.item.id) },
                    onCancelRequestClick = { req -> requestToCancel = req },
                    onConfirmHandoffClick = { req -> requestToConfirmHandoff = req },
                    onOpenBlockedUsers = onOpenBlockedUsers,
                )
            }
        },
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        when (uiState) {
            GiftDetailUiState.Loading -> {
                LoadingState(modifier = Modifier.padding(innerPadding))
            }
            GiftDetailUiState.NotFound -> {
                EmptyState(
                    icon = Icons.Outlined.Inventory2,
                    title = stringResource(R.string.gift_detail_not_found_title),
                    subtitle = stringResource(R.string.gift_detail_not_found_subtitle),
                    modifier = Modifier.padding(innerPadding),
                )
            }
            is GiftDetailUiState.Error -> {
                ErrorState(
                    message = stringResource(uiState.error.toStringRes()),
                    onRetry = onRetry,
                    modifier = Modifier.padding(innerPadding),
                )
            }
            is GiftDetailUiState.Loaded -> {
                val item = uiState.item
                val pagerState = rememberPagerState(pageCount = { item.photoUrls.size.coerceAtLeast(1) })
                val locationLine = buildString {
                    if (uiState.distanceKm != null) {
                        append(GeohashUtils.formatApproxDistance(uiState.distanceKm))
                        append(" · ")
                    }
                    append(item.areaLabel)
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth(),
                    ) {
                        // 1. 4:3 Photo Gallery
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(4f / 3f)
                                .background(SurfaceAlt),
                        ) {
                            if (item.photoUrls.isNotEmpty()) {
                                HorizontalPager(
                                    state = pagerState,
                                    modifier = Modifier.fillMaxSize(),
                                ) { page ->
                                    UpaharListingImage(
                                        model = item.photoUrls[page],
                                        contentDescription = stringResource(R.string.gift_photo_cd, item.title),
                                        placeholderIconSize = 48.dp,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                if (item.photoUrls.size > 1) {
                                    Surface(
                                        shape = UpaharShapes.extraLarge,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f),
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(UpaharDimens.Space12),
                                    ) {
                                        Text(
                                            text = stringResource(
                                                R.string.gift_detail_photo_counter,
                                                pagerState.currentPage + 1,
                                                item.photoUrls.size,
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier.padding(
                                                horizontal = UpaharDimens.Space12,
                                                vertical = UpaharDimens.Space4,
                                            ),
                                        )
                                    }
                                }
                            } else {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Inventory2,
                                        contentDescription = null,
                                        tint = InkMuted,
                                        modifier = Modifier.size(48.dp),
                                    )
                                }
                            }
                        }

                        // Details Content
                        Column(
                            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space16),
                            modifier = Modifier.padding(
                                horizontal = UpaharDimens.ScreenHorizontalPadding,
                                vertical = UpaharDimens.Space16,
                            ),
                        ) {
                            // Title + Status Chip
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = UpaharDimens.Space12),
                                )
                                UpaharStatusChip(
                                    label = stringResource(item.status.labelRes()),
                                    tone = item.status.chipTone(),
                                    icon = item.status.chipIcon(),
                                )
                            }

                            // Location + Condition + Category metadata
                            Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space4)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LocationOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = locationLine,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = "${stringResource(R.string.gift_detail_condition_prefix, stringResource(item.condition.labelRes()))}  ·  ${stringResource(R.string.gift_detail_category_prefix, uiState.categoryName)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }

                            // Reservation expiry callout when reserved
                            if (item.status == ItemStatus.RESERVED && item.reservationExpiresAtEpochMillis != null) {
                                val nowMillis = remember(item.reservationExpiresAtEpochMillis) {
                                    System.currentTimeMillis()
                                }
                                val remainingLabel = RequestRules.formatReservationRemaining(
                                    item.reservationExpiresAtEpochMillis,
                                    nowMillis,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Schedule,
                                        contentDescription = null,
                                        tint = Warning,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = if (remainingLabel != null) {
                                            stringResource(R.string.gift_detail_reservation_expires, remainingLabel)
                                        } else {
                                            stringResource(R.string.gift_detail_reservation_expired_pending)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Warning,
                                    )
                                }
                            }

                            // About this gift card
                            Surface(
                                shape = UpaharShapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(UpaharDimens.CardBorderWidth, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                                    modifier = Modifier.padding(UpaharDimens.Space16),
                                ) {
                                    Text(
                                        text = stringResource(R.string.gift_detail_about_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = item.description,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            // Owner Public Card (ZERO PII — displayName, public avatar, area, givenCount only)
                            val ownerDisplayName = uiState.ownerProfile?.displayName ?: item.ownerName
                            val ownerPhoto = uiState.ownerProfile?.photoUrl ?: item.ownerPhotoUrl
                            val ownerArea = uiState.ownerProfile?.areaLabel?.takeIf { it.isNotBlank() } ?: item.areaLabel
                            val ownerGivenCount = uiState.ownerProfile?.givenCount ?: 0

                            Surface(
                                shape = UpaharShapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(UpaharDimens.CardBorderWidth, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(UpaharDimens.Space16),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(SoftGreen),
                                    ) {
                                        if (ownerPhoto != null) {
                                            AsyncImage(
                                                model = ownerPhoto,
                                                contentDescription = stringResource(R.string.profile_avatar_cd, ownerDisplayName),
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Outlined.Person,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }

                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space2),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(
                                            text = ownerDisplayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "$ownerArea · ${stringResource(R.string.gift_detail_gifts_shared, ownerGivenCount)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }

                                    UpaharStatusChip(
                                        label = stringResource(
                                            if (uiState.isOwner) R.string.gift_detail_owner_badge else R.string.gift_detail_neighbor_badge
                                        ),
                                        tone = if (uiState.isOwner) StatusChipTone.POSITIVE else StatusChipTone.NEUTRAL,
                                    )
                                }
                            }

                            // Privacy Boundary Banner
                            Surface(
                                shape = UpaharShapes.medium,
                                color = SoftGreen,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
                                    verticalAlignment = Alignment.Top,
                                    modifier = Modifier.padding(UpaharDimens.Space16),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.gift_detail_privacy_banner),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }

                            if (actionState.actionError != null) {
                                Surface(
                                    shape = UpaharShapes.small,
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = stringResource(actionState.actionError.toStringRes()),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(UpaharDimens.Space12),
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(UpaharDimens.Space16))
                        }
                    }
                }
            }
        }
    }

    if (showRemoveDialog) {
        UpaharConfirmDialog(
            title = stringResource(R.string.gift_detail_remove_dialog_title),
            message = stringResource(R.string.gift_detail_remove_dialog_body),
            confirmLabel = stringResource(R.string.gift_detail_remove_confirm),
            onConfirm = {
                showRemoveDialog = false
                onConfirmSoftRemove()
            },
            onDismiss = { showRemoveDialog = false },
            isDestructive = true,
        )
    }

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
                onCancelOwnRequest(req)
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

    if (showReportSheet && loaded != null && !loaded.isOwner) {
        val ownerName = loaded.ownerProfile?.displayName ?: loaded.item.ownerName
        ReportBottomSheet(
            targetType = ReportTargetType.ITEM,
            targetId = loaded.item.id,
            targetOwnerId = loaded.item.ownerId,
            targetTitle = loaded.item.title,
            neighborNameForBlock = ownerName,
            showAlsoBlockOption = !loaded.isOwnerBlocked,
            isSubmitting = actionState.isAnyBusy,
            onDismiss = { showReportSheet = false },
            onSubmit = { draft, alsoBlock ->
                showReportSheet = false
                onSubmitReport(draft, alsoBlock)
            },
        )
    }

    if (showBlockOwnerDialog && loaded != null && !loaded.isOwner) {
        val ownerName = loaded.ownerProfile?.displayName ?: loaded.item.ownerName
        UpaharConfirmDialog(
            title = if (ownerName.isNotBlank()) {
                stringResource(R.string.dialog_block_title, ownerName)
            } else {
                stringResource(R.string.dialog_block_title_generic)
            },
            message = stringResource(R.string.dialog_block_message),
            confirmLabel = stringResource(R.string.dialog_block_confirm),
            isDestructive = true,
            onConfirm = {
                showBlockOwnerDialog = false
                onBlockOwner(loaded.item.ownerId, ownerName)
            },
            onDismiss = { showBlockOwnerDialog = false },
        )
    }
}

@Composable
private fun GiftDetailBottomBar(
    uiState: GiftDetailUiState.Loaded,
    actionState: GiftDetailActionState,
    onRequestGiftClick: () -> Unit,
    onReviewRequestsClick: () -> Unit,
    onOpenContactExchange: (GiftRequest) -> Unit,
    onCancelRequestClick: (GiftRequest) -> Unit,
    onConfirmHandoffClick: (GiftRequest) -> Unit,
    onOpenBlockedUsers: () -> Unit,
) {
    val item = uiState.item
    val userReq = uiState.userRequest

    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Column(
                verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(
                        horizontal = UpaharDimens.ScreenHorizontalPadding,
                        vertical = UpaharDimens.Space12,
                    ),
            ) {
                when {
                    uiState.isOwner && item.status == ItemStatus.AVAILABLE -> {
                        UpaharButtonPrimary(
                            text = stringResource(
                                R.string.gift_detail_review_requests_button,
                                uiState.pendingRequestCount,
                            ),
                            onClick = onReviewRequestsClick,
                            enabled = !actionState.isAnyBusy,
                            modifier = Modifier.testTag("gift_detail_review_requests_button"),
                        )
                    }

                    uiState.isOwner && item.status == ItemStatus.RESERVED -> {
                        uiState.selectedRequest?.let { selected ->
                            UpaharButtonPrimary(
                                text = stringResource(R.string.contact_exchange_cta_open),
                                onClick = { onOpenContactExchange(selected) },
                                enabled = !actionState.isAnyBusy,
                                modifier = Modifier.testTag("gift_detail_contact_sharing_button"),
                            )
                            UpaharButtonSecondary(
                                text = stringResource(R.string.gift_detail_confirm_handoff_button),
                                onClick = { onConfirmHandoffClick(selected) },
                                enabled = !actionState.isAnyBusy,
                                isLoading = actionState.isProcessingRequestAction,
                                modifier = Modifier.testTag("gift_detail_confirm_handoff_button"),
                            )
                        }
                        UpaharButtonSecondary(
                            text = stringResource(R.string.gift_detail_manage_reservation_button),
                            onClick = onReviewRequestsClick,
                            enabled = !actionState.isAnyBusy,
                            modifier = Modifier.testTag("gift_detail_manage_reservation_button"),
                        )
                    }

                    !uiState.isOwner && uiState.isOwnerBlocked -> {
                        Surface(
                            shape = UpaharShapes.small,
                            color = SurfaceAlt,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.gift_detail_owner_blocked_notice),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(UpaharDimens.Space12),
                            )
                        }
                        UpaharButtonSecondary(
                            text = stringResource(R.string.gift_detail_manage_blocked_button),
                            onClick = onOpenBlockedUsers,
                            modifier = Modifier.testTag("gift_detail_manage_blocked_button"),
                        )
                    }

                    !uiState.isOwner && item.status == ItemStatus.AVAILABLE && userReq == null -> {
                        UpaharButtonPrimary(
                            text = stringResource(R.string.gift_detail_request_button),
                            onClick = onRequestGiftClick,
                            enabled = !actionState.isAnyBusy,
                            modifier = Modifier.testTag("gift_detail_request_button"),
                        )
                    }

                    !uiState.isOwner && userReq != null -> {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.gift_detail_your_request_status,
                                    stringResource(userReq.status.labelRes()),
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            UpaharStatusChip(
                                label = stringResource(userReq.status.labelRes()),
                                tone = userReq.status.chipTone(),
                                icon = userReq.status.chipIcon(),
                            )
                        }
                        if (userReq.status == RequestStatus.SELECTED) {
                            Surface(
                                shape = UpaharShapes.small,
                                color = SoftGreen,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.gift_detail_selected_banner),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(UpaharDimens.Space12),
                                )
                            }
                            UpaharButtonPrimary(
                                text = stringResource(R.string.contact_exchange_cta_confirm),
                                onClick = { onOpenContactExchange(userReq) },
                                enabled = !actionState.isAnyBusy,
                                modifier = Modifier.testTag("gift_detail_requester_contact_sharing_button"),
                            )
                        }
                        if (userReq.isCancellableByRequester) {
                            UpaharButtonSecondary(
                                text = stringResource(R.string.gift_detail_cancel_request_button),
                                onClick = { onCancelRequestClick(userReq) },
                                enabled = !actionState.isAnyBusy,
                                isDestructive = true,
                                modifier = Modifier.testTag("gift_detail_cancel_request_button"),
                            )
                        }
                    }

                    else -> {
                        Surface(
                            shape = UpaharShapes.small,
                            color = SurfaceAlt,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.gift_detail_unavailable_notice,
                                    stringResource(item.status.labelRes()).lowercase(),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(UpaharDimens.Space12),
                            )
                        }
                    }
                }
            }
        }
    }
}
