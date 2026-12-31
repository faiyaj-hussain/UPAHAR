package com.example.feature.notifications

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.ContactIntentLauncher
import com.example.data.notifications.UpaharNotificationManager
import com.example.ui.components.LoadingState
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharButtonSecondary
import com.example.ui.components.UpaharCard
import com.example.ui.components.UpaharTopBar
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrutalBorder
import com.example.ui.theme.Ink
import com.example.ui.theme.InkOnWarm
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.Success
import com.example.ui.theme.SurfaceAlt
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.Warning
import com.example.ui.theme.WarningContainerLight

@Composable
fun NotificationSettingsScreen(
    onBack: () -> Unit,
    viewModel: NotificationSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val resources = LocalResources.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var systemNotificationsEnabled by remember {
        mutableStateOf(UpaharNotificationManager.hasNotificationPermission(context))
    }
    var hasPromptedRuntimePermission by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                systemNotificationsEnabled = UpaharNotificationManager.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        systemNotificationsEnabled = granted || UpaharNotificationManager.hasNotificationPermission(context)
        if (granted) {
            viewModel.syncDeviceTokenAfterPermissionGranted()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                NotificationSettingsEvent.Saved -> {
                    snackbarHostState.showSnackbar(
                        resources.getString(R.string.notifications_saved_snackbar)
                    )
                }
                is NotificationSettingsEvent.Error -> {
                    snackbarHostState.showSnackbar(event.message)
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("notification_settings_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            UpaharTopBar(
                title = stringResource(R.string.notifications_settings_title),
                onNavigateBack = onBack,
                backTestTag = "notification_settings_back_button",
            )
        },
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (uiState.isLoading) {
                LoadingState(modifier = Modifier.fillMaxSize())
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space16),
                    modifier = Modifier
                        .widthIn(max = UpaharDimens.MaxContentWidth)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            horizontal = UpaharDimens.ScreenHorizontalPadding,
                            vertical = UpaharDimens.Space16,
                        )
                        .navigationBarsPadding(),
                ) {
                    // System notification permission status banner
                    val bannerBackground = if (systemNotificationsEnabled) SoftGreen else WarningContainerLight
                    val bannerTextColor = if (systemNotificationsEnabled) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        InkOnWarm
                    }

                    UpaharCard(
                        containerColor = bannerBackground,
                        contentPadding = PaddingValues(UpaharDimens.CardPaddingLarge),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notification_system_status_card"),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = SurfaceWhite,
                                    tonalElevation = 0.dp,
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (systemNotificationsEnabled) {
                                                Icons.Outlined.NotificationsActive
                                            } else {
                                                Icons.Outlined.NotificationsOff
                                            },
                                            contentDescription = null,
                                            tint = if (systemNotificationsEnabled) Success else Warning,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = stringResource(R.string.notifications_system_status_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = bannerTextColor,
                                )
                            }

                            Text(
                                text = stringResource(
                                    if (systemNotificationsEnabled) R.string.notifications_system_enabled
                                    else R.string.notifications_system_disabled
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = bannerTextColor.copy(alpha = 0.88f),
                            )

                            if (!systemNotificationsEnabled) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPromptedRuntimePermission) {
                                    UpaharButtonPrimary(
                                        text = stringResource(R.string.notifications_enable_button),
                                        onClick = {
                                            hasPromptedRuntimePermission = true
                                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        },
                                        modifier = Modifier.testTag("notifications_request_permission_button"),
                                    )
                                } else {
                                    UpaharButtonSecondary(
                                        text = stringResource(R.string.notifications_open_system_settings),
                                        onClick = { ContactIntentLauncher.openAppNotificationSettings(context) },
                                        modifier = Modifier.testTag("notifications_open_settings_button"),
                                    )
                                }
                            }
                        }
                    }

                    // Preference toggles card
                    UpaharCard(
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        NotificationToggleRow(
                            title = stringResource(R.string.notifications_pref_requests_title),
                            subtitle = stringResource(R.string.notifications_pref_requests_subtitle),
                            checked = uiState.preferences.newGiftRequestsEnabled,
                            enabled = !uiState.isSaving,
                            onCheckedChange = viewModel::onToggleNewGiftRequests,
                            switchTestTag = "toggle_new_gift_requests",
                        )
                        HorizontalDivider(
                            thickness = 1.5.dp,
                            color = BrutalBorder.copy(alpha = 0.20f),
                            modifier = Modifier.padding(horizontal = UpaharDimens.Space16),
                        )
                        NotificationToggleRow(
                            title = stringResource(R.string.notifications_pref_contact_title),
                            subtitle = stringResource(R.string.notifications_pref_contact_subtitle),
                            checked = uiState.preferences.contactConsentUpdatesEnabled,
                            enabled = !uiState.isSaving,
                            onCheckedChange = viewModel::onToggleContactConsentUpdates,
                            switchTestTag = "toggle_contact_consent_updates",
                        )
                    }

                    // Privacy note
                    UpaharCard(
                        containerColor = SurfaceAlt,
                        contentPadding = PaddingValues(UpaharDimens.Space16),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.notifications_privacy_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .padding(UpaharDimens.Space16),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space4),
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
        Spacer(modifier = Modifier.width(UpaharDimens.Space12))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedTrackColor = BrandGreen,
                checkedThumbColor = SurfaceWhite,
                checkedBorderColor = BrutalBorder,
                uncheckedTrackColor = SurfaceAlt,
                uncheckedThumbColor = Ink,
                uncheckedBorderColor = BrutalBorder,
            ),
            modifier = Modifier.testTag(switchTestTag),
        )
    }
}
