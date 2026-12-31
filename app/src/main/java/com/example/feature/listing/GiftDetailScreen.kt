package com.example.feature.listing

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Person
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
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
import com.example.ui.components.PhotoStatusBadgeRules
import com.example.ui.components.StatusChipTone
import com.example.ui.components.UpaharBottomActionBar
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharButtonSecondary
import com.example.ui.components.UpaharCard
import com.example.ui.components.UpaharConfirmDialog
import com.example.ui.components.UpaharDetailSkeleton
import com.example.ui.components.UpaharListingImage
import com.example.ui.components.UpaharPhotoStatusBadge
import com.example.ui.components.UpaharStatusChip
import com.example.ui.components.UpaharTextButton
import com.example.ui.components.UpaharTopBar
import com.example.ui.components.chipIcon
import com.example.ui.components.chipTone
import com.example.ui.components.labelRes
import com.example.ui.components.rememberAnimationsEnabled
import com.example.ui.components.upaharColorSpec
import com.example.ui.components.upaharStateContentTransform
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.BrandGreenDark
import com.example.ui.theme.BrutalBorder
import com.example.ui.theme.CardShape
import com.example.ui.theme.Ink
import com.example.ui.theme.InkMuted
import com.example.ui.theme.PillShape
import com.example.ui.theme.ReservedPhotoDim
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SurfaceAlt
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.WarmYellow
import com.example.ui.theme.Warning
import com.example.ui.theme.WarningContainerLight

@OptIn(ExperimentalLayoutApi::class)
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
    nowEpochMillis: Long = System.currentTimeMillis(),
) {
    var showRemoveDialog by remember { mutableStateOf(false) }
    var requestToCancel by remember { mutableStateOf<GiftRequest?>(null) }
    var requestToConfirmHandoff by remember { mutableStateOf<GiftRequest?>(null) }
    var showSafetyMenu by remember { mutableStateOf(false) }
    var showReportSheet by remember { mutableStateOf(false) }
    var showBlockOwnerDialog by remember { mutableStateOf(false) }

    val loaded = uiState as? GiftDetailUiState.Loaded
    val animationsEnabled = rememberAnimationsEnabled()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            UpaharTopBar(
                title = stringResource(R.string.gift_detail_title),
                onNavigateBack = onNavigateBack,
                backTestTag = "gift_detail_back_button",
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
                                shape = CardShape,
                                containerColor = SurfaceWhite,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                border = BorderStroke(UpaharDimens.BrutalBorderWidth, BrutalBorder),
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
            )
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
        AnimatedContent(
            targetState = uiState,
            transitionSpec = { upaharStateContentTransform(animationsEnabled) },
            contentKey = { state ->
                when (state) {
                    GiftDetailUiState.Loading -> "loading"
                    GiftDetailUiState.NotFound -> "not_found"
                    is GiftDetailUiState.Error -> "error"
                    is GiftDetailUiState.Loaded -> "loaded"
                }
            },
            label = "gift_detail_state",
        ) { targetState ->
            when (targetState) {
                GiftDetailUiState.Loading -> {
                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        UpaharDetailSkeleton()
                    }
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
                        message = stringResource(targetState.error.toStringRes()),
                        onRetry = onRetry,
                        modifier = Modifier.padding(innerPadding),
                    )
                }

                is GiftDetailUiState.Loaded -> {
                    val item = targetState.item
                    val pagerState = rememberPagerState(pageCount = { item.photoUrls.size.coerceAtLeast(1) })
                    val photoBadge = PhotoStatusBadgeRules.resolve(
                        status = item.status,
                        createdAtEpochMillis = item.createdAtEpochMillis,
                        nowEpochMillis = nowEpochMillis,
                    )
                    val isReserved = item.status == ItemStatus.RESERVED
                    val showBelowStatusChip = PhotoStatusBadgeRules.shouldShowBelowPhotoStatusChip(photoBadge)
                    val locationLine = buildString {
                        if (targetState.distanceKm != null) {
                            append(GeohashUtils.formatApproxDistance(targetState.distanceKm))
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
                    // 1. Edge-to-Edge Photo Pager with 2dp bottom ink seam and Page Dots
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                            .aspectRatio(4f / 3f)
                            .background(SurfaceAlt)
                            .drawWithContent {
                                drawContent()
                                val strokePx = UpaharDimens.BrutalBorderWidth.toPx()
                                drawLine(
                                    color = BrutalBorder,
                                    start = Offset(0f, size.height - strokePx / 2f),
                                    end = Offset(size.width, size.height - strokePx / 2f),
                                    strokeWidth = strokePx,
                                )
                            },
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

                        if (isReserved) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(ReservedPhotoDim)
                                    .testTag("gift_detail_reserved_dim"),
                            )
                        }

                        if (photoBadge != null) {
                            UpaharPhotoStatusBadge(
                                kind = photoBadge,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(UpaharDimens.Space16)
                                    .testTag("gift_detail_photo_status_badge"),
                            )
                        }

                        if (item.photoUrls.size > 1) {
                            val pageIndicatorCd = stringResource(
                                R.string.gift_detail_page_indicator_cd,
                                pagerState.currentPage + 1,
                                item.photoUrls.size,
                            )
                            // Centered page dots pill
                            Surface(
                                shape = PillShape,
                                color = Ink,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                border = BorderStroke(UpaharDimens.BrutalBorderWidth, BrutalBorder),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = UpaharDimens.Space16)
                                    .semantics { contentDescription = pageIndicatorCd },
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(
                                        horizontal = UpaharDimens.Space12,
                                        vertical = 6.dp,
                                    ),
                                ) {
                                    repeat(item.photoUrls.size) { index ->
                                        val isCurrent = pagerState.currentPage == index
                                        val dotWidth by animateDpAsState(
                                            targetValue = if (isCurrent) 18.dp else 6.dp,
                                            animationSpec = upaharColorSpec(animationsEnabled),
                                            label = "pagerDotWidth",
                                        )
                                        val dotColor by animateColorAsState(
                                            targetValue = if (isCurrent) {
                                                WarmYellow
                                            } else {
                                                SurfaceWhite.copy(alpha = 0.45f)
                                            },
                                            animationSpec = upaharColorSpec(animationsEnabled),
                                            label = "pagerDotColor",
                                        )
                                        Box(
                                            modifier = Modifier
                                                .height(6.dp)
                                                .width(dotWidth)
                                                .clip(PillShape)
                                                .background(dotColor),
                                        )
                                    }
                                }
                            }

                            // Compact photo counter pill at bottom-end
                            Surface(
                                shape = PillShape,
                                color = SurfaceWhite,
                                contentColor = Ink,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                border = BorderStroke(UpaharDimens.BrutalBorderWidth, BrutalBorder),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(UpaharDimens.Space16),
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.gift_detail_photo_counter,
                                        pagerState.currentPage + 1,
                                        item.photoUrls.size,
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Ink,
                                    modifier = Modifier.padding(
                                        horizontal = UpaharDimens.Space12,
                                        vertical = 4.dp,
                                    ),
                                )
                            }
                        }
                    }

                    // 2. Detail Content Column
                    Column(
                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.SectionSpacing),
                        modifier = Modifier
                            .widthIn(max = UpaharDimens.MaxContentWidth)
                            .fillMaxWidth()
                            .padding(
                                horizontal = UpaharDimens.ScreenHorizontalPadding,
                                vertical = UpaharDimens.Space20,
                            ),
                    ) {
                        // Title, Status Chip, and Scannable Info Row
                        Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing)) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = if (showBelowStatusChip) UpaharDimens.ItemSpacing else 0.dp),
                                )
                                if (showBelowStatusChip) {
                                    UpaharStatusChip(
                                        label = stringResource(item.status.labelRes()),
                                        tone = item.status.chipTone(),
                                        icon = item.status.chipIcon(),
                                        modifier = Modifier.testTag("gift_detail_below_status_chip"),
                                    )
                                }
                            }

                            // Info Row (Location, Condition, Category)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                                verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                DetailInfoPill(
                                    icon = Icons.Outlined.LocationOn,
                                    text = locationLine,
                                    accentIcon = true,
                                )
                                DetailInfoPill(
                                    icon = Icons.Outlined.CheckCircle,
                                    text = stringResource(item.condition.labelRes()),
                                )
                                DetailInfoPill(
                                    icon = Icons.Outlined.Category,
                                    text = targetState.categoryName,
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
                                UpaharCard(
                                    containerColor = WarningContainerLight,
                                    contentPadding = PaddingValues(
                                        horizontal = UpaharDimens.Space16,
                                        vertical = UpaharDimens.Space12,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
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
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Warning,
                                        )
                                    }
                                }
                            }
                        }

                        // 3. Description Card
                        UpaharCard(
                            contentPadding = PaddingValues(UpaharDimens.CardPadding),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                                Text(
                                    text = stringResource(R.string.gift_detail_about_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        // 4. Giver Public Card (ZERO PII — displayName, public avatar, area, givenCount only)
                        val ownerDisplayName = targetState.ownerProfile?.displayName ?: item.ownerName
                        val ownerPhoto = targetState.ownerProfile?.photoUrl ?: item.ownerPhotoUrl
                        val ownerArea = targetState.ownerProfile?.areaLabel?.takeIf { it.isNotBlank() } ?: item.areaLabel
                        val ownerGivenCount = targetState.ownerProfile?.givenCount ?: 0

                        UpaharCard(
                            contentPadding = PaddingValues(UpaharDimens.CardPadding),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(SoftGreen)
                                        .border(UpaharDimens.BrutalBorderWidth, BrutalBorder, CircleShape),
                                ) {
                                    if (ownerPhoto != null) {
                                        val context = LocalContext.current
                                        val request = remember(ownerPhoto, context) {
                                            ImageRequest.Builder(context)
                                                .data(ownerPhoto)
                                                .crossfade(true)
                                                .build()
                                        }
                                        AsyncImage(
                                            model = request,
                                            contentDescription = stringResource(R.string.profile_avatar_cd, ownerDisplayName),
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Person,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(26.dp),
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
                                        if (targetState.isOwner) R.string.gift_detail_owner_badge else R.string.gift_detail_neighbor_badge
                                    ),
                                    tone = if (targetState.isOwner) StatusChipTone.POSITIVE else StatusChipTone.NEUTRAL,
                                )
                            }
                        }

                        // 5. Privacy Note Banner (non-clickable: 2dp border, zero shadow)
                        UpaharCard(
                            containerColor = SoftGreen,
                            contentPadding = PaddingValues(UpaharDimens.CardPadding),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = SurfaceWhite,
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = stringResource(R.string.gift_detail_privacy_banner),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BrandGreenDark,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        if (actionState.actionError != null) {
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
                                            .size(20.dp),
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

                        Spacer(modifier = Modifier.height(UpaharDimens.Space8))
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
private fun DetailInfoPill(
    icon: ImageVector,
    text: String,
    accentIcon: Boolean = false,
) {
    Surface(
        shape = PillShape,
        color = SurfaceWhite,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        border = BorderStroke(UpaharDimens.BrutalBorderWidth, BrutalBorder),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(
                horizontal = UpaharDimens.Space12,
                vertical = UpaharDimens.Space8,
            ),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (accentIcon) {
                    MaterialTheme.colorScheme.primary
                } else {
                    Ink
                },
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = Ink,
            )
        }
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

    UpaharBottomActionBar {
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
                UpaharTextButton(
                    text = stringResource(R.string.gift_detail_manage_reservation_button),
                    onClick = onReviewRequestsClick,
                    enabled = !actionState.isAnyBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gift_detail_manage_reservation_button"),
                )
            }

            !uiState.isOwner && uiState.isOwnerBlocked -> {
                Surface(
                    shape = CardShape,
                    color = SurfaceAlt,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    border = BorderStroke(UpaharDimens.BrutalBorderWidth, BrutalBorder),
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
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = UpaharDimens.Space8),
                    )
                    UpaharStatusChip(
                        label = stringResource(userReq.status.labelRes()),
                        tone = userReq.status.chipTone(),
                        icon = userReq.status.chipIcon(),
                    )
                }
                if (userReq.status == RequestStatus.SELECTED) {
                    Surface(
                        shape = CardShape,
                        color = SoftGreen,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        border = BorderStroke(UpaharDimens.BrutalBorderWidth, BrutalBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.gift_detail_selected_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = BrandGreenDark,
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
                    shape = CardShape,
                    color = SurfaceAlt,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    border = BorderStroke(UpaharDimens.BrutalBorderWidth, BrutalBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gift_detail_unavailable_notice"),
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
