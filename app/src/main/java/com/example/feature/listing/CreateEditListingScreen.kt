package com.example.feature.listing

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppConfig
import com.example.core.toStringRes
import com.example.data.preferences.AreaPreset
import com.example.domain.model.GiftCategory
import com.example.domain.model.ItemCondition
import com.example.domain.model.ListingPhotoInput
import com.example.ui.components.AreaPickerBottomSheet
import com.example.ui.components.LoadingState
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharListingImage
import com.example.ui.components.UpaharTextField
import com.example.ui.components.labelRes
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SurfaceAlt
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.UpaharShapes

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateEditListingScreen(
    uiState: CreateEditListingUiState,
    categories: List<GiftCategory>,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onCategorySelect: (String) -> Unit,
    onConditionSelect: (ItemCondition) -> Unit,
    onPhotosPicked: (List<android.net.Uri>) -> Unit,
    onRemovePhoto: (Int) -> Unit,
    onOpenAreaSheet: () -> Unit,
    onDismissAreaSheet: () -> Unit,
    onRequestCurrentLocation: () -> Unit,
    onLocationPermissionDenied: () -> Unit,
    onSelectAreaPreset: (AreaPreset) -> Unit,
    onSubmit: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Zero-permission Android Photo Picker (single or multi depending on remaining slots)
    val multiPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = AppConfig.MAX_LISTING_PHOTOS),
    ) { uris ->
        if (uris.isNotEmpty()) onPhotosPicked(uris)
    }

    val singlePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onPhotosPicked(listOf(uri))
    }

    val launchPhotoPicker: () -> Unit = {
        val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        if (uiState.remainingPhotoSlots > 1) {
            multiPhotoLauncher.launch(request)
        } else if (uiState.remainingPhotoSlots == 1) {
            singlePhotoLauncher.launch(request)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = stringResource(
                                    if (uiState.isEditMode) R.string.edit_listing_title else R.string.create_listing_title
                                ),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onNavigateBack,
                                enabled = !uiState.isSubmitting,
                                modifier = Modifier.testTag("create_listing_close_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.action_close),
                                )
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
                        if (uiState.isSubmitting) {
                            val progress = uiState.uploadProgress
                            Text(
                                text = if (progress != null) {
                                    stringResource(
                                        R.string.listing_uploading_progress,
                                        progress.currentIndex,
                                        progress.totalCount,
                                    )
                                } else {
                                    stringResource(R.string.listing_saving_progress)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (progress != null) {
                                LinearProgressIndicator(
                                    progress = { progress.currentFileFraction },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }
                        UpaharButtonPrimary(
                            text = stringResource(
                                if (uiState.isEditMode) R.string.listing_save_button else R.string.listing_publish_button
                            ),
                            onClick = onSubmit,
                            isLoading = uiState.isSubmitting,
                            enabled = !uiState.isLoadingExisting,
                            modifier = Modifier.testTag("create_listing_publish_button"),
                        )
                    }
                }
            }
        },
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        if (uiState.isLoadingExisting) {
            LoadingState(modifier = Modifier.padding(innerPadding))
            return@Scaffold
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space20),
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(
                        horizontal = UpaharDimens.ScreenHorizontalPadding,
                        vertical = UpaharDimens.Space20,
                    ),
            ) {
                // 1. Photos Section (1–5)
                Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.listing_photos_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = stringResource(R.string.listing_photos_count, uiState.photos.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
                        contentPadding = PaddingValues(vertical = UpaharDimens.Space4),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        itemsIndexed(
                            items = uiState.photos,
                            key = { index, item ->
                                when (item) {
                                    is ListingPhotoInput.ExistingUrl -> "url_${item.url}_$index"
                                    is ListingPhotoInput.LocalUri -> "uri_${item.uriString}_$index"
                                }
                            },
                        ) { index, photo ->
                            val model: Any = when (photo) {
                                is ListingPhotoInput.ExistingUrl -> photo.url
                                is ListingPhotoInput.LocalUri -> photo.uriString
                            }
                            Box(
                                modifier = Modifier
                                    .size(104.dp)
                                    .clip(UpaharShapes.medium)
                                    .background(SurfaceAlt),
                            ) {
                                UpaharListingImage(
                                    model = model,
                                    contentDescription = stringResource(R.string.gift_photo_cd, uiState.title.ifBlank { "item" }),
                                    placeholderIconSize = 24.dp,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                IconButton(
                                    onClick = { onRemovePhoto(index) },
                                    enabled = !uiState.isSubmitting,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .testTag("listing_remove_photo_$index"),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                        modifier = Modifier.size(26.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.Close,
                                                contentDescription = stringResource(R.string.listing_remove_photo_cd),
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (uiState.remainingPhotoSlots > 0) {
                            item(key = "add_photo_tile") {
                                Surface(
                                    onClick = launchPhotoPicker,
                                    enabled = !uiState.isSubmitting,
                                    shape = UpaharShapes.medium,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        width = 1.5.dp,
                                        color = if (uiState.photosError) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                    ),
                                    modifier = Modifier
                                        .size(104.dp)
                                        .testTag("listing_add_photo_button"),
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(UpaharDimens.Space8),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AddAPhoto,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(26.dp),
                                        )
                                        Spacer(modifier = Modifier.height(UpaharDimens.Space4))
                                        Text(
                                            text = stringResource(R.string.listing_add_photo),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (uiState.photosError) {
                        Text(
                            text = stringResource(R.string.listing_photos_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                // 2. Title
                UpaharTextField(
                    label = stringResource(R.string.listing_title_label),
                    value = uiState.title,
                    onValueChange = { if (it.length <= AppConfig.LISTING_TITLE_MAX_LENGTH) onTitleChange(it) },
                    placeholder = stringResource(R.string.listing_title_hint),
                    supportingText = "${uiState.title.trim().length} / ${AppConfig.LISTING_TITLE_MAX_LENGTH}",
                    errorText = if (uiState.titleError) stringResource(R.string.listing_title_error) else null,
                    enabled = !uiState.isSubmitting,
                    modifier = Modifier.testTag("listing_title_input"),
                )

                // 3. Category (8 PRD Categories)
                Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                    Text(
                        text = stringResource(R.string.listing_category_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = uiState.categoryId == cat.id,
                                onClick = { onCategorySelect(cat.id) },
                                enabled = !uiState.isSubmitting,
                                label = { Text(cat.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SoftGreen,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.testTag("listing_category_${cat.id}"),
                            )
                        }
                    }
                }

                // 4. Condition (All 5 PRD Options)
                Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                    Text(
                        text = stringResource(R.string.listing_condition_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                    ) {
                        ItemCondition.entries.forEach { cond ->
                            FilterChip(
                                selected = uiState.condition == cond,
                                onClick = { onConditionSelect(cond) },
                                enabled = !uiState.isSubmitting,
                                label = { Text(stringResource(cond.labelRes())) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SoftGreen,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.testTag("listing_condition_${cond.wireValue}"),
                            )
                        }
                    }
                }

                // 5. Description
                UpaharTextField(
                    label = stringResource(R.string.listing_description_label),
                    value = uiState.description,
                    onValueChange = { if (it.length <= AppConfig.LISTING_DESCRIPTION_MAX_LENGTH) onDescriptionChange(it) },
                    placeholder = stringResource(R.string.listing_description_hint),
                    supportingText = "${uiState.description.trim().length} / ${AppConfig.LISTING_DESCRIPTION_MAX_LENGTH}",
                    errorText = if (uiState.descriptionError) stringResource(R.string.listing_description_error) else null,
                    singleLine = false,
                    minLines = 4,
                    maxLines = 8,
                    enabled = !uiState.isSubmitting,
                    modifier = Modifier.testTag("listing_description_input"),
                )

                // 6. Approximate Area Card
                Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                    Surface(
                        onClick = onOpenAreaSheet,
                        enabled = !uiState.isSubmitting,
                        shape = UpaharShapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = UpaharDimens.CardBorderWidth,
                            color = if (uiState.areaError) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.outline
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("listing_area_card"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(UpaharDimens.Space16),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Place,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Column(
                                verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space2),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = stringResource(R.string.listing_area_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (uiState.areaLabel.isNotBlank()) {
                                        stringResource(R.string.listing_area_privacy_sub, uiState.areaLabel)
                                    } else {
                                        stringResource(R.string.listing_area_placeholder)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            TextButton(
                                onClick = onOpenAreaSheet,
                                enabled = !uiState.isSubmitting,
                                modifier = Modifier.testTag("listing_area_change_button"),
                            ) {
                                Text(stringResource(R.string.action_change))
                            }
                        }
                    }

                    if (uiState.areaError) {
                        Text(
                            text = stringResource(R.string.listing_area_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                // 100% Free Gifting Reminder
                Surface(
                    shape = UpaharShapes.small,
                    color = SoftGreen,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(UpaharDimens.Space12),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VolunteerActivism,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.listing_free_reminder),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                // Error Banners (Upload or Firestore)
                if (uiState.uploadErrorBanner) {
                    Text(
                        text = stringResource(R.string.listing_upload_error),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (uiState.submissionError != null) {
                    Text(
                        text = stringResource(uiState.submissionError.toStringRes()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Spacer(modifier = Modifier.height(UpaharDimens.Space16))
            }
        }
    }

    if (uiState.showAreaSheet) {
        AreaPickerBottomSheet(
            currentAreaLabel = uiState.areaLabel,
            currentRadiusKm = null,
            showRadiusPicker = false,
            isLocating = uiState.isLocating,
            locationErrorRes = uiState.locationErrorRes,
            onDismiss = onDismissAreaSheet,
            onRequestCurrentLocation = onRequestCurrentLocation,
            onPermissionDenied = onLocationPermissionDenied,
            onSelectPreset = onSelectAreaPreset,
        )
    }
}
