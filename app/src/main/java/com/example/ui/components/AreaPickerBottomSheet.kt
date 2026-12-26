package com.example.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppConfig
import com.example.data.preferences.AreaCatalog
import com.example.data.preferences.AreaPreset
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.UpaharShapes

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AreaPickerBottomSheet(
    currentAreaLabel: String,
    currentRadiusKm: Int?,
    showRadiusPicker: Boolean,
    isLocating: Boolean,
    locationErrorRes: Int?,
    onDismiss: () -> Unit,
    onRequestCurrentLocation: () -> Unit,
    onPermissionDenied: () -> Unit,
    onSelectPreset: (AreaPreset) -> Unit,
    onSelectRadius: (Int?) -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var customLabel by remember(currentAreaLabel) { mutableStateOf(currentAreaLabel) }
    var selectedPreset by remember {
        mutableStateOf(
            AreaCatalog.presets.firstOrNull { it.label.equals(currentAreaLabel, ignoreCase = true) }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onRequestCurrentLocation()
        } else {
            onPermissionDenied()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = UpaharShapes.large,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space16),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = UpaharDimens.ScreenHorizontalPadding)
                .navigationBarsPadding()
                .padding(bottom = UpaharDimens.Space24),
        ) {
            Text(
                text = stringResource(R.string.area_picker_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Surface(
                shape = UpaharShapes.small,
                color = SoftGreen,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(UpaharDimens.Space12),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.area_picker_privacy_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (showRadiusPicker) {
                Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                    Text(
                        text = stringResource(R.string.area_picker_radius_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                    ) {
                        AppConfig.RADIUS_OPTIONS_KM.forEach { km ->
                            val selected = currentRadiusKm == km
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectRadius(km) },
                                label = { Text(stringResource(R.string.home_radius_badge, km)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SoftGreen,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.testTag("area_sheet_radius_$km"),
                            )
                        }
                        val entireSelected = currentRadiusKm == null
                        FilterChip(
                            selected = entireSelected,
                            onClick = { onSelectRadius(null) },
                            label = { Text(stringResource(R.string.home_radius_entire_area)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SoftGreen,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("area_sheet_radius_entire"),
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }

            UpaharButtonSecondary(
                text = stringResource(
                    if (isLocating) R.string.area_picker_locating else R.string.area_picker_use_current
                ),
                onClick = {
                    permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                },
                enabled = !isLocating,
                leadingIcon = {
                    if (isLocating) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.MyLocation,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
                modifier = Modifier.testTag("area_picker_use_current_button"),
            )

            if (locationErrorRes != null) {
                Text(
                    text = stringResource(locationErrorRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                Text(
                    text = stringResource(R.string.area_picker_presets_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                AreaCatalog.presets.forEach { preset ->
                    val isSelected = selectedPreset?.label == preset.label ||
                        currentAreaLabel.equals(preset.label, ignoreCase = true)
                    Surface(
                        onClick = {
                            selectedPreset = preset
                            customLabel = preset.label
                            onSelectPreset(preset)
                        },
                        shape = UpaharShapes.small,
                        color = if (isSelected) SoftGreen else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = UpaharDimens.CardBorderWidth,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("area_preset_${preset.label.lowercase().replace(' ', '_')}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = UpaharDimens.Space16, vertical = UpaharDimens.Space12),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Place,
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            if (!showRadiusPicker && selectedPreset != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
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
                        onSelectPreset(base.copy(label = cleaned))
                    },
                    modifier = Modifier.testTag("area_picker_apply_custom_button"),
                )
            }

            Spacer(modifier = Modifier.height(UpaharDimens.Space8))
        }
    }
}
