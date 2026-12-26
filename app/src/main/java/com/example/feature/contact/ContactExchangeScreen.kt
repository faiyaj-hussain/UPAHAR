package com.example.feature.contact

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.Message
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.example.R
import com.example.core.ContactIntentLauncher
import com.example.domain.model.AuthorizedContact
import com.example.domain.model.ContactExchangeRules
import com.example.domain.model.ContactMethod
import com.example.domain.model.ContactShare
import com.example.domain.model.ContactShareStatus
import com.example.domain.model.GiftItem
import com.example.domain.model.ReportTargetType
import com.example.domain.model.RequestRules
import com.example.feature.safety.ReportBottomSheet
import com.example.ui.components.EmptyState
import com.example.ui.components.LoadingState
import com.example.ui.components.StatusChipTone
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharButtonSecondary
import com.example.ui.components.UpaharConfirmDialog
import com.example.ui.components.UpaharStatusChip
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.InkMuted
import com.example.ui.theme.PillShape
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SoftOrange
import com.example.ui.theme.Success
import com.example.ui.theme.SurfaceAlt
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.UpaharShapes
import com.example.ui.theme.Warning
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactExchangeScreen(
    onBack: () -> Unit,
    onOpenPrivateContactSettings: () -> Unit,
    onUserBlocked: () -> Unit = {},
    viewModel: ContactExchangeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val resources = LocalResources.current

    var showWithdrawDialog by remember { mutableStateOf(false) }
    var showHandoffDialog by remember { mutableStateOf(false) }
    var showSafetyMenu by remember { mutableStateOf(false) }
    var showReportSheet by remember { mutableStateOf(false) }
    var showBlockDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                ContactExchangeEvent.ConsentWaiting ->
                    snackbarHostState.showSnackbar(
                        resources.getString(R.string.contact_exchange_consent_confirmed_snackbar),
                    )
                ContactExchangeEvent.ConsentUnlocked ->
                    snackbarHostState.showSnackbar(
                        resources.getString(R.string.contact_exchange_consent_ready_snackbar),
                    )
                ContactExchangeEvent.ConsentWithdrawn ->
                    snackbarHostState.showSnackbar(
                        resources.getString(R.string.contact_exchange_consent_withdrawn_snackbar),
                    )
                ContactExchangeEvent.HandoffCompleted ->
                    snackbarHostState.showSnackbar(
                        resources.getString(R.string.snackbar_handoff_completed),
                    )
                ContactExchangeEvent.ReportSubmitted ->
                    snackbarHostState.showSnackbar(
                        resources.getString(R.string.snackbar_report_submitted),
                    )
                ContactExchangeEvent.UserBlocked -> {
                    onUserBlocked()
                }
                is ContactExchangeEvent.ErrorMessage ->
                    snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    val share = uiState.contactShare
    val otherUid = share?.let {
        if (it.isOwner(uiState.currentUid)) it.requesterId else it.ownerId
    }.orEmpty()
    val otherName = share?.otherParticipantName(uiState.currentUid).orEmpty()

    if (showWithdrawDialog) {
        UpaharConfirmDialog(
            title = stringResource(R.string.dialog_withdraw_consent_title),
            message = stringResource(R.string.dialog_withdraw_consent_message),
            confirmLabel = stringResource(R.string.dialog_withdraw_consent_confirm),
            onConfirm = {
                showWithdrawDialog = false
                viewModel.onWithdrawConsent()
            },
            onDismiss = { showWithdrawDialog = false },
            isDestructive = false,
        )
    }

    if (showHandoffDialog) {
        UpaharConfirmDialog(
            title = stringResource(R.string.dialog_handoff_title),
            message = stringResource(R.string.dialog_handoff_message),
            confirmLabel = stringResource(R.string.dialog_handoff_confirm),
            onConfirm = {
                showHandoffDialog = false
                viewModel.onConfirmHandoff()
            },
            onDismiss = { showHandoffDialog = false },
            isDestructive = false,
        )
    }

    if (showReportSheet && share != null && otherUid.isNotBlank()) {
        ReportBottomSheet(
            targetType = ReportTargetType.USER,
            targetId = otherUid,
            targetOwnerId = otherUid,
            targetTitle = otherName,
            neighborNameForBlock = otherName,
            showAlsoBlockOption = true,
            isSubmitting = uiState.isSubmittingAction,
            onDismiss = { showReportSheet = false },
            onSubmit = { draft, alsoBlock ->
                showReportSheet = false
                viewModel.onSubmitReport(draft, alsoBlock)
            },
        )
    }

    if (showBlockDialog && share != null && otherUid.isNotBlank()) {
        UpaharConfirmDialog(
            title = if (otherName.isNotBlank()) {
                stringResource(R.string.dialog_block_title, otherName)
            } else {
                stringResource(R.string.dialog_block_title_generic)
            },
            message = stringResource(R.string.dialog_block_message),
            confirmLabel = stringResource(R.string.dialog_block_confirm),
            isDestructive = true,
            onConfirm = {
                showBlockDialog = false
                viewModel.onBlockOtherParticipant()
            },
            onDismiss = { showBlockDialog = false },
        )
    }

    val showStickyHandoffBar = share != null &&
        share.status == ContactShareStatus.READY &&
        uiState.isOwner

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("contact_exchange_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.contact_exchange_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("contact_exchange_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    if (share != null && otherUid.isNotBlank()) {
                        Box {
                            IconButton(
                                onClick = { showSafetyMenu = true },
                                enabled = !uiState.isSubmittingAction,
                                modifier = Modifier.testTag("contact_exchange_safety_menu_button"),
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
                                    text = { Text(stringResource(R.string.safety_action_report_neighbor)) },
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
                                    modifier = Modifier.testTag("contact_exchange_report_menu_item"),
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
                                    onClick = {
                                        showSafetyMenu = false
                                        showBlockDialog = true
                                    },
                                    modifier = Modifier.testTag("contact_exchange_block_menu_item"),
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            if (showStickyHandoffBar) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(UpaharDimens.CardBorderWidth, MaterialTheme.colorScheme.outline),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(
                                horizontal = UpaharDimens.ScreenHorizontalPadding,
                                vertical = UpaharDimens.Space12,
                            ),
                    ) {
                        UpaharButtonPrimary(
                            text = stringResource(R.string.gift_detail_confirm_handoff_button),
                            onClick = { showHandoffDialog = true },
                            isLoading = uiState.isSubmittingAction,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Handshake,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                            },
                            modifier = Modifier
                                .widthIn(max = UpaharDimens.MaxContentWidth)
                                .testTag("contact_confirm_handoff_button"),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                uiState.isLoading -> {
                    LoadingState(modifier = Modifier.fillMaxSize())
                }
                share == null -> {
                    EmptyState(
                        icon = Icons.Outlined.Lock,
                        title = stringResource(R.string.contact_exchange_not_found_title),
                        subtitle = uiState.errorMessage
                            ?: stringResource(R.string.contact_exchange_not_found_body),
                        actionLabel = stringResource(R.string.action_back),
                        onActionClick = onBack,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                else -> {
                    ContactExchangeContent(
                        share = share,
                        item = uiState.item,
                        currentUid = uiState.currentUid,
                        hasPrivateContact = uiState.hasPrivateContactConfigured,
                        showMissingBanner = uiState.showMissingContactBanner ||
                            (!uiState.hasPrivateContactConfigured && !share.status.isTerminal && share.status != ContactShareStatus.READY),
                        authorizedContact = uiState.authorizedContact,
                        isLoadingContact = uiState.isLoadingAuthorizedContact,
                        contactError = uiState.authorizedContactError,
                        isSubmitting = uiState.isSubmittingAction,
                        onOpenPrivateContactSettings = onOpenPrivateContactSettings,
                        onConfirmConsent = viewModel::onConfirmConsent,
                        onWithdrawConsent = { showWithdrawDialog = true },
                        onRetryLoadContact = viewModel::retryFetchAuthorizedContact,
                        onLaunchWhatsApp = { contact ->
                            val prefill = resources.getString(
                                R.string.contact_exchange_whatsapp_prefill,
                                contact.participantName,
                                share.itemTitle.ifBlank { uiState.item?.title.orEmpty() },
                            )
                            val ok = ContactIntentLauncher.launchWhatsApp(context, contact.phoneE164, prefill)
                            if (!ok) {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        resources.getString(R.string.contact_exchange_whatsapp_unavailable)
                                    )
                                }
                            }
                        },
                        onLaunchDialer = { contact ->
                            val ok = ContactIntentLauncher.launchDialer(context, contact.phoneE164)
                            if (!ok) {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        resources.getString(R.string.contact_exchange_dialer_unavailable)
                                    )
                                }
                            }
                        },
                        onLaunchSms = { contact ->
                            val prefill = resources.getString(
                                R.string.contact_exchange_whatsapp_prefill,
                                contact.participantName,
                                share.itemTitle.ifBlank { uiState.item?.title.orEmpty() },
                            )
                            val ok = ContactIntentLauncher.launchSms(context, contact.phoneE164, prefill)
                            if (!ok) {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        resources.getString(R.string.contact_exchange_sms_unavailable)
                                    )
                                }
                            }
                        },
                        onCopyNumber = { contact ->
                            if (ContactIntentLauncher.copyPhoneToClipboard(
                                    context = context,
                                    label = contact.participantName,
                                    phoneE164 = contact.phoneE164,
                                )
                            ) {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        resources.getString(R.string.contact_exchange_copied_snackbar)
                                    )
                                }
                            }
                        },
                        onBack = onBack,
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactExchangeContent(
    share: ContactShare,
    item: GiftItem?,
    currentUid: String,
    hasPrivateContact: Boolean,
    showMissingBanner: Boolean,
    authorizedContact: AuthorizedContact?,
    isLoadingContact: Boolean,
    contactError: String?,
    isSubmitting: Boolean,
    onOpenPrivateContactSettings: () -> Unit,
    onConfirmConsent: () -> Unit,
    onWithdrawConsent: () -> Unit,
    onRetryLoadContact: () -> Unit,
    onLaunchWhatsApp: (AuthorizedContact) -> Unit,
    onLaunchDialer: (AuthorizedContact) -> Unit,
    onLaunchSms: (AuthorizedContact) -> Unit,
    onCopyNumber: (AuthorizedContact) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space16),
        modifier = Modifier
            .widthIn(max = UpaharDimens.MaxContentWidth)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(
                horizontal = UpaharDimens.ScreenHorizontalPadding,
                vertical = UpaharDimens.Space12,
            )
            .navigationBarsPadding(),
    ) {
        GiftContextCard(share = share, item = item)

        if (showMissingBanner) {
            MissingPrivateContactCard(onOpenPrivateContactSettings = onOpenPrivateContactSettings)
        }

        if (share.status.isTerminal) {
            TerminalShareCard(status = share.status, onBack = onBack)
        } else {
            MutualConsentStatusCard(share = share, currentUid = currentUid)

            when (share.status) {
                ContactShareStatus.NOT_STARTED,
                ContactShareStatus.WAITING_FOR_CONSENT -> {
                    PendingConsentActionSection(
                        share = share,
                        currentUid = currentUid,
                        hasPrivateContact = hasPrivateContact,
                        isSubmitting = isSubmitting,
                        onConfirmConsent = onConfirmConsent,
                        onWithdrawConsent = onWithdrawConsent,
                    )
                }
                ContactShareStatus.READY -> {
                    AuthorizedContactCard(
                        authorizedContact = authorizedContact,
                        isLoading = isLoadingContact,
                        errorMessage = contactError,
                        onRetry = onRetryLoadContact,
                        onLaunchWhatsApp = onLaunchWhatsApp,
                        onLaunchDialer = onLaunchDialer,
                        onLaunchSms = onLaunchSms,
                        onCopyNumber = onCopyNumber,
                    )
                    SafePickupReminderCard()
                }
                ContactShareStatus.CLOSED,
                ContactShareStatus.REVOKED -> Unit
            }
        }

        Spacer(modifier = Modifier.height(UpaharDimens.Space16))
    }
}

@Composable
private fun GiftContextCard(
    share: ContactShare,
    item: GiftItem?,
) {
    val photoUrl = share.itemPhotoUrl ?: item?.primaryPhotoUrl
    val title = share.itemTitle.ifBlank { item?.title.orEmpty() }
    val areaLabel = item?.areaLabel.orEmpty()
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(item?.reservationExpiresAtEpochMillis, share.status) {
        if (item?.reservationExpiresAtEpochMillis != null && !share.status.isTerminal) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                delay(60_000L)
            }
        }
    }
    val countdown = item?.reservationExpiresAtEpochMillis?.let {
        RequestRules.formatReservationRemaining(it, nowMillis)
    }

    Surface(
        shape = UpaharShapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(UpaharDimens.CardBorderWidth, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
            modifier = Modifier.padding(UpaharDimens.Space12),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .clip(UpaharShapes.small)
                    .background(SurfaceAlt),
            ) {
                if (photoUrl != null) {
                    AsyncImage(
                        model = photoUrl,
                        contentDescription = stringResource(R.string.gift_photo_cd, title),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Inventory2,
                        contentDescription = null,
                        tint = InkMuted,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space4),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (areaLabel.isNotBlank()) {
                    Text(
                        text = areaLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                ) {
                    UpaharStatusChip(
                        label = stringResource(share.status.labelRes()),
                        tone = share.status.chipTone(),
                        icon = share.status.chipIcon(),
                    )
                    if (countdown != null && !share.status.isTerminal) {
                        Text(
                            text = countdown,
                            style = MaterialTheme.typography.labelMedium,
                            color = Warning,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MissingPrivateContactCard(
    onOpenPrivateContactSettings: () -> Unit,
) {
    Surface(
        shape = UpaharShapes.medium,
        color = SoftOrange,
        border = BorderStroke(UpaharDimens.CardBorderWidth, Warning.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("missing_private_contact_card"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
            modifier = Modifier.padding(UpaharDimens.Space16),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
            ) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = Warning,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.contact_exchange_missing_contact_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = stringResource(R.string.contact_exchange_missing_contact_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            UpaharButtonPrimary(
                text = stringResource(R.string.contact_exchange_add_contact_button),
                onClick = onOpenPrivateContactSettings,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Phone,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                modifier = Modifier.testTag("add_private_contact_cta"),
            )
        }
    }
}

@Composable
private fun MutualConsentStatusCard(
    share: ContactShare,
    currentUid: String,
) {
    Surface(
        shape = UpaharShapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(UpaharDimens.CardBorderWidth, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mutual_consent_status_card"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
            modifier = Modifier.padding(UpaharDimens.Space16),
        ) {
            Text(
                text = stringResource(R.string.contact_exchange_consent_header),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            ParticipantConsentRow(
                name = share.ownerName.ifBlank { stringResource(R.string.contact_exchange_owner_role) },
                role = stringResource(R.string.contact_exchange_owner_role),
                isCurrentUser = share.isOwner(currentUid),
                hasConsented = share.ownerConsent,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            ParticipantConsentRow(
                name = share.requesterName.ifBlank { stringResource(R.string.contact_exchange_recipient_role) },
                role = stringResource(R.string.contact_exchange_recipient_role),
                isCurrentUser = share.isRequester(currentUid),
                hasConsented = share.requesterConsent,
            )

            Surface(
                shape = UpaharShapes.small,
                color = SurfaceAlt,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                    modifier = Modifier.padding(UpaharDimens.Space12),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.contact_exchange_privacy_disclosure),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ParticipantConsentRow(
    name: String,
    role: String,
    isCurrentUser: Boolean,
    hasConsented: Boolean,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = if (isCurrentUser) "$name (You)" else name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = role,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(UpaharDimens.Space8))
        UpaharStatusChip(
            label = stringResource(
                if (hasConsented) R.string.contact_exchange_consented_badge
                else R.string.contact_exchange_pending_badge
            ),
            tone = if (hasConsented) StatusChipTone.POSITIVE else StatusChipTone.NEUTRAL,
            icon = if (hasConsented) Icons.Outlined.CheckCircle else Icons.Outlined.Schedule,
        )
    }
}

@Composable
private fun PendingConsentActionSection(
    share: ContactShare,
    currentUid: String,
    hasPrivateContact: Boolean,
    isSubmitting: Boolean,
    onConfirmConsent: () -> Unit,
    onWithdrawConsent: () -> Unit,
) {
    val canGiveConsent = ContactExchangeRules.canGiveConsent(share, currentUid)
    val canWithdraw = ContactExchangeRules.canWithdrawConsent(share, currentUid)
    val otherName = share.otherParticipantName(currentUid)

    Column(
        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = if (canWithdraw) {
                stringResource(R.string.contact_exchange_waiting_other, otherName)
            } else {
                stringResource(R.string.contact_exchange_waiting_self, otherName)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (canGiveConsent) {
            UpaharButtonPrimary(
                text = stringResource(R.string.contact_exchange_cta_confirm),
                onClick = onConfirmConsent,
                enabled = hasPrivateContact,
                isLoading = isSubmitting,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.LockOpen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                modifier = Modifier.testTag("confirm_contact_share_button"),
            )
        }

        if (canWithdraw) {
            UpaharButtonSecondary(
                text = stringResource(R.string.contact_exchange_cta_withdraw),
                onClick = onWithdrawConsent,
                isLoading = isSubmitting,
                modifier = Modifier.testTag("withdraw_consent_button"),
            )
        }
    }
}

@Composable
private fun AuthorizedContactCard(
    authorizedContact: AuthorizedContact?,
    isLoading: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onLaunchWhatsApp: (AuthorizedContact) -> Unit,
    onLaunchDialer: (AuthorizedContact) -> Unit,
    onLaunchSms: (AuthorizedContact) -> Unit,
    onCopyNumber: (AuthorizedContact) -> Unit,
) {
    Surface(
        shape = UpaharShapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, BrandGreen),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("authorized_contact_card"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space16),
            modifier = Modifier.padding(UpaharDimens.Space16),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LockOpen,
                    contentDescription = null,
                    tint = Success,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.contact_exchange_ready_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            when {
                isLoading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
                        modifier = Modifier.padding(vertical = UpaharDimens.Space12),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = BrandGreen,
                        )
                        Text(
                            text = stringResource(R.string.contact_exchange_loading_contact),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                authorizedContact == null -> {
                    Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space12)) {
                        Text(
                            text = errorMessage ?: stringResource(R.string.contact_exchange_load_contact_error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                        UpaharButtonSecondary(
                            text = stringResource(R.string.action_retry),
                            onClick = onRetry,
                            modifier = Modifier.testTag("retry_load_contact_button"),
                        )
                    }
                }
                else -> {
                    Surface(
                        shape = UpaharShapes.medium,
                        color = SoftGreen,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space4),
                            modifier = Modifier.padding(UpaharDimens.Space16),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = authorizedContact.participantName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                UpaharStatusChip(
                                    label = stringResource(
                                        R.string.contact_exchange_preferred_method,
                                        stringResource(authorizedContact.preferredMethod.labelRes()),
                                    ),
                                    tone = StatusChipTone.POSITIVE,
                                )
                            }
                            Text(
                                text = ContactExchangeRules.formatDisplayPhone(authorizedContact.phoneE164),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandGreen,
                                modifier = Modifier.testTag("authorized_phone_number"),
                            )
                        }
                    }

                    // 2x2 zero-permission action grid with guaranteed 48dp touch targets
                    Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            ContactActionButton(
                                label = stringResource(R.string.contact_exchange_action_whatsapp),
                                icon = Icons.AutoMirrored.Outlined.Chat,
                                highlighted = authorizedContact.preferredMethod == ContactMethod.WHATSAPP,
                                onClick = { onLaunchWhatsApp(authorizedContact) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("contact_action_whatsapp"),
                            )
                            ContactActionButton(
                                label = stringResource(R.string.contact_exchange_action_call),
                                icon = Icons.Outlined.Call,
                                highlighted = authorizedContact.preferredMethod == ContactMethod.CALL,
                                onClick = { onLaunchDialer(authorizedContact) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("contact_action_call"),
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            ContactActionButton(
                                label = stringResource(R.string.contact_exchange_action_sms),
                                icon = Icons.AutoMirrored.Outlined.Message,
                                highlighted = authorizedContact.preferredMethod == ContactMethod.SMS,
                                onClick = { onLaunchSms(authorizedContact) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("contact_action_sms"),
                            )
                            ContactActionButton(
                                label = stringResource(R.string.contact_exchange_action_copy),
                                icon = Icons.Outlined.ContentCopy,
                                highlighted = false,
                                onClick = { onCopyNumber(authorizedContact) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("contact_action_copy"),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactActionButton(
    label: String,
    icon: ImageVector,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (highlighted) {
        Button(
            onClick = onClick,
            shape = PillShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = BrandGreen,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            contentPadding = PaddingValues(horizontal = UpaharDimens.Space12, vertical = UpaharDimens.Space12),
            modifier = modifier.defaultMinSize(minHeight = UpaharDimens.MinTouchTarget),
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(UpaharDimens.Space8))
            Text(text = label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            shape = PillShape,
            border = BorderStroke(UpaharDimens.CardBorderWidth, MaterialTheme.colorScheme.outlineVariant),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            contentPadding = PaddingValues(horizontal = UpaharDimens.Space12, vertical = UpaharDimens.Space12),
            modifier = modifier.defaultMinSize(minHeight = UpaharDimens.MinTouchTarget),
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(UpaharDimens.Space8))
            Text(text = label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
private fun SafePickupReminderCard() {
    Surface(
        shape = UpaharShapes.medium,
        color = SurfaceAlt,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
            modifier = Modifier.padding(UpaharDimens.Space16),
        ) {
            Icon(
                imageVector = Icons.Outlined.Shield,
                contentDescription = null,
                tint = BrandGreen,
                modifier = Modifier.size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space4)) {
                Text(
                    text = stringResource(R.string.contact_exchange_safe_pickup_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.contact_exchange_safe_pickup_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TerminalShareCard(
    status: ContactShareStatus,
    onBack: () -> Unit,
) {
    Surface(
        shape = UpaharShapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(UpaharDimens.CardBorderWidth, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("contact_share_terminal_card"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
            modifier = Modifier.padding(UpaharDimens.Space16),
        ) {
            Text(
                text = stringResource(
                    if (status == ContactShareStatus.REVOKED) R.string.contact_exchange_revoked_title
                    else R.string.contact_exchange_closed_title
                ),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(
                    if (status == ContactShareStatus.REVOKED) R.string.contact_exchange_revoked_body
                    else R.string.contact_exchange_closed_body
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            UpaharButtonSecondary(
                text = stringResource(R.string.action_back),
                onClick = onBack,
            )
        }
    }
}

private fun ContactShareStatus.labelRes(): Int = when (this) {
    ContactShareStatus.NOT_STARTED -> R.string.contact_exchange_status_not_started
    ContactShareStatus.WAITING_FOR_CONSENT -> R.string.contact_exchange_status_waiting
    ContactShareStatus.READY -> R.string.contact_exchange_status_ready
    ContactShareStatus.CLOSED -> R.string.contact_exchange_status_closed
    ContactShareStatus.REVOKED -> R.string.contact_exchange_status_revoked
}

private fun ContactShareStatus.chipTone(): StatusChipTone = when (this) {
    ContactShareStatus.NOT_STARTED -> StatusChipTone.NEUTRAL
    ContactShareStatus.WAITING_FOR_CONSENT -> StatusChipTone.WARNING
    ContactShareStatus.READY -> StatusChipTone.POSITIVE
    ContactShareStatus.CLOSED -> StatusChipTone.NEUTRAL
    ContactShareStatus.REVOKED -> StatusChipTone.ERROR
}

private fun ContactShareStatus.chipIcon(): ImageVector = when (this) {
    ContactShareStatus.NOT_STARTED,
    ContactShareStatus.WAITING_FOR_CONSENT -> Icons.Outlined.Schedule
    ContactShareStatus.READY -> Icons.Outlined.LockOpen
    ContactShareStatus.CLOSED,
    ContactShareStatus.REVOKED -> Icons.Outlined.Lock
}

private fun ContactMethod.labelRes(): Int = when (this) {
    ContactMethod.WHATSAPP -> R.string.contact_exchange_action_whatsapp
    ContactMethod.CALL -> R.string.contact_exchange_action_call
    ContactMethod.SMS -> R.string.contact_exchange_action_sms
}
