package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.R
import com.example.core.AppConfig
import com.example.data.location.LocationFailureReason
import com.example.data.preferences.AreaCatalog
import com.example.data.preferences.AreaPreset
import com.example.ui.theme.BrandGreenDark
import com.example.ui.theme.PillShape
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SurfaceAlt
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.UpaharShapes

internal fun resolvePermissionDenialReason(canAskAgain: Boolean): LocationFailureReason {
    return if (canAskAgain) {
        LocationFailureReason.PERMISSION_DENIED
    } else {
        LocationFailureReason.PERMISSION_PERMANENTLY_DENIED
    }
}

internal fun buildAppSettingsIntent(packageName: String): Intent {
    return Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", packageName, null),
    )
}

internal fun buildLocationSettingsIntent(): Intent {
    return Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun Context.hasCoarseLocationPermission(): Boolean {
    return ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
}

private const val SETTINGS_RETRY_APP = "APP"
private const val SETTINGS_RETRY_LOCATION = "LOCATION"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AreaPickerBottomSheet(
    currentAreaLabel: String,
    currentRadiusKm: Int?,
    showRadiusPicker: Boolean,
    isLocating: Boolean,
    locationFailureReason: LocationFailureReason?,
    onDismiss: () -> Unit,
    onRequestCurrentLocation: () -> Unit,
    onPermissionDenied: () -> Unit,
    onSelectPreset: (AreaPreset) -> Unit,
    onSelectRadius: (Int?) -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var customLabel by remember(currentAreaLabel) { mutableStateOf(currentAreaLabel) }
    var selectedPreset by remember {
        mutableStateOf(
            AreaCatalog.presets.firstOrNull { it.label.equals(currentAreaLabel, ignoreCase = true) },
        )
    }
    var localPermissionFailureName by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingSettingsRetry by rememberSaveable { mutableStateOf<String?>(null) }

    val localPermissionFailure = localPermissionFailureName?.let { name ->
        runCatching { LocationFailureReason.valueOf(name) }.getOrNull()
    }
    val activeFailureReason: LocationFailureReason? = if (isLocating) {
        null
    } else {
        localPermissionFailure ?: locationFailureReason
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            localPermissionFailureName = null
            onRequestCurrentLocation()
        } else {
            val activity = context.findActivity()
            val canAskAgain = activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(
                    it,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                )
            } ?: true
            val reason = resolvePermissionDenialReason(canAskAgain = canAskAgain)
            localPermissionFailureName = reason.name
            if (BuildConfig.DEBUG) {
                runCatching {
                    Log.w(
                        "AreaPickerSheet",
                        "Approximate location failed: reason=$reason, canAskAgain=$canAskAgain",
                    )
                }
            }
            onPermissionDenied()
        }
    }

    val latestRequestCurrentLocation by rememberUpdatedState(onRequestCurrentLocation)

    // Automatically retry location lookup when returning from App Settings or Location Settings
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val pending = pendingSettingsRetry ?: return@LifecycleEventObserver
                pendingSettingsRetry = null
                when (pending) {
                    SETTINGS_RETRY_APP -> {
                        if (context.hasCoarseLocationPermission()) {
                            localPermissionFailureName = null
                            latestRequestCurrentLocation()
                        }
                    }
                    SETTINGS_RETRY_LOCATION -> {
                        if (context.hasCoarseLocationPermission()) {
                            localPermissionFailureName = null
                            latestRequestCurrentLocation()
                        } else {
                            permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val requestLocationAction: () -> Unit = {
        if (context.hasCoarseLocationPermission()) {
            localPermissionFailureName = null
            onRequestCurrentLocation()
        } else {
            permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    val openAppSettings: () -> Unit = {
        pendingSettingsRetry = SETTINGS_RETRY_APP
        runCatching {
            context.startActivity(buildAppSettingsIntent(context.packageName))
        }.onFailure {
            pendingSettingsRetry = null
        }
    }

    val openLocationSettings: () -> Unit = {
        pendingSettingsRetry = SETTINGS_RETRY_LOCATION
        runCatching {
            context.startActivity(buildLocationSettingsIntent())
        }.onFailure {
            pendingSettingsRetry = null
        }
    }

    UpaharSheet(onDismissRequest = onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space16),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = UpaharDimens.ScreenHorizontalPadding)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = UpaharDimens.Space24),
        ) {
            UpaharSheetHeader(
                title = stringResource(R.string.area_picker_title),
            )

            // Current approximate location action on top
            UpaharButtonSecondary(
                text = stringResource(
                    if (isLocating) R.string.area_picker_locating else R.string.area_picker_use_current,
                ),
                onClick = {
                    if (
                        activeFailureReason == LocationFailureReason.PERMISSION_PERMANENTLY_DENIED &&
                        !context.hasCoarseLocationPermission()
                    ) {
                        openAppSettings()
                    } else {
                        requestLocationAction()
                    }
                },
                enabled = !isLocating,
                isLoading = isLocating,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.MyLocation,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                modifier = Modifier.testTag("area_picker_use_current_button"),
            )

            if (activeFailureReason != null) {
                LocationFailureBanner(
                    reason = activeFailureReason,
                    onAskAgain = requestLocationAction,
                    onOpenAppSettings = openAppSettings,
                    onOpenLocationSettings = openLocationSettings,
                    onRetry = requestLocationAction,
                )
            }

            // Privacy disclosure preserved clearly
            Surface(
                shape = UpaharShapes.medium,
                color = SoftGreen,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(UpaharDimens.Space12),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = BrandGreenDark,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.area_picker_privacy_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandGreenDark,
                    )
                }
            }

            if (showRadiusPicker) {
                Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space12)) {
                    Text(
                        text = stringResource(R.string.area_picker_radius_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                    ) {
                        AppConfig.RADIUS_OPTIONS_KM.forEach { km ->
                            UpaharSelectableChip(
                                label = stringResource(R.string.home_radius_badge, km),
                                selected = currentRadiusKm == km,
                                onClick = { onSelectRadius(km) },
                                onCard = true,
                                modifier = Modifier.testTag("area_sheet_radius_$km"),
                            )
                        }
                        UpaharSelectableChip(
                            label = stringResource(R.string.home_radius_entire_area),
                            selected = currentRadiusKm == null,
                            onClick = { onSelectRadius(null) },
                            onCard = true,
                            modifier = Modifier.testTag("area_sheet_radius_entire"),
                        )
                    }
                }
            }

            // Large tappable area preset rows with clear selected state
            Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                Text(
                    text = stringResource(R.string.area_picker_presets_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(UpaharDimens.Space4))
                AreaCatalog.presets.forEach { preset ->
                    val isSelected = selectedPreset?.label == preset.label ||
                        currentAreaLabel.equals(preset.label, ignoreCase = true)
                    Surface(
                        onClick = {
                            selectedPreset = preset
                            customLabel = preset.label
                            localPermissionFailureName = null
                            onSelectPreset(preset)
                        },
                        shape = UpaharShapes.medium,
                        color = if (isSelected) SoftGreen else SurfaceAlt,
                        border = if (isSelected) {
                            BorderStroke(
                                width = UpaharDimens.SelectionBorderWidth,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .testTag("area_preset_${preset.label.lowercase().replace(' ', '_')}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = UpaharDimens.Space16,
                                    vertical = UpaharDimens.Space16,
                                ),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Place,
                                contentDescription = null,
                                tint = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = if (isSelected) {
                                    BrandGreenDark
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (!showRadiusPicker && selectedPreset != null) {
                Spacer(modifier = Modifier.height(UpaharDimens.Space4))
                UpaharTextField(
                    label = stringResource(R.string.area_picker_custom_label),
                    value = customLabel,
                    onValueChange = { customLabel = it },
                    placeholder = stringResource(R.string.area_picker_custom_hint),
                    modifier = Modifier.testTag("area_picker_custom_input"),
                )
                UpaharButtonPrimary(
                    text = stringResource(R.string.area_picker_apply_custom),
                    onClick = {
                        val base = selectedPreset ?: AreaCatalog.presets.first()
                        val cleaned = customLabel.trim().takeIf { it.length >= 2 } ?: base.label
                        localPermissionFailureName = null
                        onSelectPreset(base.copy(label = cleaned))
                    },
                    modifier = Modifier.testTag("area_picker_apply_custom_button"),
                )
            }
        }
    }
}

@Composable
private fun LocationFailureBanner(
    reason: LocationFailureReason,
    onAskAgain: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onRetry: () -> Unit,
) {
    val messageRes = when (reason) {
        LocationFailureReason.PERMISSION_DENIED -> R.string.area_picker_permission_denied
        LocationFailureReason.PERMISSION_PERMANENTLY_DENIED -> R.string.area_picker_permission_permanently_denied
        LocationFailureReason.LOCATION_SERVICES_OFF -> R.string.area_picker_location_services_off
        LocationFailureReason.TIMEOUT -> R.string.area_picker_location_timeout
        LocationFailureReason.NO_FIX -> R.string.area_picker_location_failed
    }
    val actionLabelRes = when (reason) {
        LocationFailureReason.PERMISSION_DENIED -> R.string.area_picker_action_ask_again
        LocationFailureReason.PERMISSION_PERMANENTLY_DENIED -> R.string.area_picker_action_open_app_settings
        LocationFailureReason.LOCATION_SERVICES_OFF -> R.string.area_picker_action_open_location_settings
        LocationFailureReason.TIMEOUT,
        LocationFailureReason.NO_FIX -> R.string.area_picker_action_retry
    }
    val actionTestTag = when (reason) {
        LocationFailureReason.PERMISSION_DENIED -> "area_picker_action_ask_again"
        LocationFailureReason.PERMISSION_PERMANENTLY_DENIED -> "area_picker_action_open_app_settings"
        LocationFailureReason.LOCATION_SERVICES_OFF -> "area_picker_action_open_location_settings"
        LocationFailureReason.TIMEOUT,
        LocationFailureReason.NO_FIX -> "area_picker_action_retry"
    }
    val onActionClick: () -> Unit = when (reason) {
        LocationFailureReason.PERMISSION_DENIED -> onAskAgain
        LocationFailureReason.PERMISSION_PERMANENTLY_DENIED -> onOpenAppSettings
        LocationFailureReason.LOCATION_SERVICES_OFF -> onOpenLocationSettings
        LocationFailureReason.TIMEOUT,
        LocationFailureReason.NO_FIX -> onRetry
    }
    val leadingIcon = if (reason == LocationFailureReason.LOCATION_SERVICES_OFF) {
        Icons.Outlined.LocationOff
    } else {
        Icons.Outlined.ErrorOutline
    }

    Surface(
        shape = UpaharShapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("area_picker_error_card"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
            modifier = Modifier
                .fillMaxWidth()
                .padding(UpaharDimens.Space12),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(18.dp),
                )
                Text(
                    text = stringResource(messageRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedButton(
                onClick = onActionClick,
                shape = PillShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.45f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag(actionTestTag),
            ) {
                Text(
                    text = stringResource(actionLabelRes),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
