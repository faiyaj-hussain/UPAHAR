package com.example.feature.listing

import android.content.ActivityNotFoundException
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppConfig
import com.example.core.toStringRes
import com.example.data.media.CameraCaptureOutcome
import com.example.data.media.ListingCameraCaptureHelper
import com.example.data.preferences.AreaPreset
import com.example.domain.model.GiftCategory
import com.example.domain.model.ItemCondition
import com.example.domain.model.ListingPhotoInput
import com.example.domain.model.PhotoUploadProgress
import com.example.ui.components.AreaPickerBottomSheet
import com.example.ui.components.UpaharBottomActionBar
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharCard
import com.example.ui.components.UpaharDetailSkeleton
import com.example.ui.components.UpaharListingImage
import com.example.ui.components.UpaharSelectableChip
import com.example.ui.components.UpaharTextButton
import com.example.ui.components.UpaharTextField
import com.example.ui.components.UpaharTopBar
import com.example.ui.components.labelRes
import com.example.ui.theme.BrandGreenDark
import com.example.ui.theme.CardShape
import com.example.ui.theme.PillShape
import com.example.ui.theme.ScrimDark
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SurfaceAlt
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.UpaharShapes

@OptIn(ExperimentalLayoutApi::class)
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
    val context = LocalContext.current
    var showPhotoSourceSheet by rememberSaveable { mutableStateOf(false) }
    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var cameraErrorRes by rememberSaveable { mutableStateOf<Int?>(null) }

    // Zero-permission Android Photo Picker (single or multi depending on remaining slots)
    val multiPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = AppConfig.MAX_LISTING_PHOTOS),
    ) { uris ->
        if (uris.isNotEmpty()) {
            cameraErrorRes = null
            onPhotosPicked(uris)
        }
    }

    val singlePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            cameraErrorRes = null
            onPhotosPicked(listOf(uri))
        }
    }

    // Zero-permission system camera handoff backed by scoped FileProvider cache subfolder
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { taken ->
        val pending = pendingCameraUriString
        pendingCameraUriString = null
        when (
            val outcome = ListingCameraCaptureHelper.handleCaptureResult(
                context = context,
                captured = taken,
                pendingUriString = pending,
            )
        ) {
            is CameraCaptureOutcome.Success -> {
                cameraErrorRes = null
                onPhotosPicked(listOf(outcome.uri))
            }
            CameraCaptureOutcome.Cancelled -> Unit
            CameraCaptureOutcome.Failed -> {
                cameraErrorRes = R.string.listing_camera_capture_failed
            }
        }
    }

    val openPhotoSourceSheet: () -> Unit = {
        if (uiState.remainingPhotoSlots > 0 && !uiState.isSubmitting) {
            cameraErrorRes = null
            showPhotoSourceSheet = true
        }
    }

    val launchGalleryPicker: () -> Unit = {
        showPhotoSourceSheet = false
        cameraErrorRes = null
        val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        if (uiState.remainingPhotoSlots > 1) {
            multiPhotoLauncher.launch(request)
        } else if (uiState.remainingPhotoSlots == 1) {
            singlePhotoLauncher.launch(request)
        }
    }

    val launchCameraCapture: () -> Unit = {
        showPhotoSourceSheet = false
        cameraErrorRes = null
        if (uiState.remainingPhotoSlots > 0) {
            if (!ListingCameraCaptureHelper.hasCameraApp(context)) {
                cameraErrorRes = R.string.listing_camera_unavailable
            } else {
                val uri = ListingCameraCaptureHelper.createCaptureUri(context)
                if (uri == null) {
                    cameraErrorRes = R.string.listing_camera_capture_failed
                } else {
                    pendingCameraUriString = uri.toString()
                    try {
                        takePictureLauncher.launch(uri)
                    } catch (_: ActivityNotFoundException) {
                        pendingCameraUriString = null
                        ListingCameraCaptureHelper.deleteTempFileForUri(context, uri)
                        cameraErrorRes = R.string.listing_camera_unavailable
                    } catch (_: SecurityException) {
                        pendingCameraUriString = null
                        ListingCameraCaptureHelper.deleteTempFileForUri(context, uri)
                        cameraErrorRes = R.string.listing_camera_capture_failed
                    }
                }
            }
        }
    }

    // Map each photo's list index to its 1-based upload order among LocalUri photos
    val localOrderByIndex = remember(uiState.photos) {
        var order = 0
        buildMap<Int, Int> {
            uiState.photos.forEachIndexed { idx, photo ->
                if (photo is ListingPhotoInput.LocalUri) {
                    order += 1
                    put(idx, order)
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            UpaharTopBar(
                title = stringResource(
                    if (uiState.isEditMode) R.string.edit_listing_title else R.string.create_listing_title,
                ),
                onNavigateBack = onNavigateBack,
                backEnabled = !uiState.isSubmitting,
                backTestTag = "create_listing_close_button",
                navigationIcon = Icons.Outlined.Close,
                navigationContentDescription = stringResource(R.string.action_close),
            )
        },
        bottomBar = {
            UpaharBottomActionBar {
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
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress.currentFileFraction.coerceIn(0f, 1f) },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = SoftGreen,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(PillShape),
                        )
                    } else {
                        LinearProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = SoftGreen,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(PillShape),
                        )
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
        },
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        if (uiState.isLoadingExisting) {
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                UpaharDetailSkeleton()
            }
            return@Scaffold
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(UpaharDimens.SectionSpacing),
                modifier = Modifier
                    .widthIn(max = UpaharDimens.MaxContentWidth)
                    .fillMaxWidth()
                    .padding(
                        horizontal = UpaharDimens.ScreenHorizontalPadding,
                        vertical = UpaharDimens.Space16,
                    ),
            ) {
                // 1. Photos Card — First & Largest Hero Section
                UpaharCard(
                    contentPadding = PaddingValues(UpaharDimens.CardPadding),
                    border = if (uiState.photosError) {
                        BorderStroke(UpaharDimens.SelectionBorderWidth, MaterialTheme.colorScheme.error)
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.listing_photos_label),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Surface(
                                shape = PillShape,
                                color = if (uiState.photos.isNotEmpty()) SoftGreen else SurfaceAlt,
                            ) {
                                Text(
                                    text = stringResource(R.string.listing_photos_count, uiState.photos.size),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (uiState.photos.isNotEmpty()) {
                                        BrandGreenDark
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(
                                        horizontal = UpaharDimens.Space12,
                                        vertical = UpaharDimens.Space4,
                                    ),
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.listing_photos_helper),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (uiState.photos.isEmpty()) {
                            // Large inviting dropzone when no photos have been selected yet
                            Surface(
                                onClick = openPhotoSourceSheet,
                                enabled = !uiState.isSubmitting,
                                shape = UpaharShapes.medium,
                                color = if (uiState.photosError) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    SoftGreen
                                },
                                border = BorderStroke(
                                    width = UpaharDimens.SelectionBorderWidth,
                                    color = if (uiState.photosError) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                    },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(172.dp)
                                    .testTag("listing_add_photo_button"),
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(UpaharDimens.Space20),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = SurfaceWhite,
                                        modifier = Modifier.size(56.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.AddAPhoto,
                                                contentDescription = null,
                                                tint = if (uiState.photosError) {
                                                    MaterialTheme.colorScheme.error
                                                } else {
                                                    MaterialTheme.colorScheme.primary
                                                },
                                                modifier = Modifier.size(26.dp),
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(UpaharDimens.Space12))
                                    Text(
                                        text = stringResource(R.string.listing_add_photo),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (uiState.photosError) {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        } else {
                                            BrandGreenDark
                                        },
                                    )
                                    Spacer(modifier = Modifier.height(UpaharDimens.Space4))
                                    Text(
                                        text = stringResource(R.string.listing_photos_empty_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        } else {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing),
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
                                    ListingPhotoTile(
                                        photo = photo,
                                        isCover = index == 0,
                                        itemTitle = uiState.title,
                                        isSubmitting = uiState.isSubmitting,
                                        localOrder = localOrderByIndex[index],
                                        uploadProgress = uiState.uploadProgress,
                                        removeTestTag = "listing_remove_photo_$index",
                                        onRemove = { onRemovePhoto(index) },
                                    )
                                }

                                if (uiState.remainingPhotoSlots > 0) {
                                    item(key = "add_photo_tile") {
                                        Surface(
                                            onClick = openPhotoSourceSheet,
                                            enabled = !uiState.isSubmitting,
                                            shape = UpaharShapes.medium,
                                            color = SoftGreen,
                                            border = BorderStroke(
                                                width = UpaharDimens.SelectionBorderWidth,
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                            ),
                                            modifier = Modifier
                                                .size(132.dp)
                                                .testTag("listing_add_photo_button"),
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(UpaharDimens.Space12),
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = SurfaceWhite,
                                                    modifier = Modifier.size(44.dp),
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.AddAPhoto,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(22.dp),
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(UpaharDimens.Space8))
                                                Text(
                                                    text = stringResource(R.string.listing_add_photo),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = BrandGreenDark,
                                                    textAlign = TextAlign.Center,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (cameraErrorRes != null) {
                            Text(
                                text = stringResource(cameraErrorRes!!),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("listing_camera_error_text"),
                            )
                        }

                        if (uiState.photosError) {
                            Text(
                                text = stringResource(R.string.listing_photos_error),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }

                // 2. Details Card (Title + Description)
                UpaharCard(
                    contentPadding = PaddingValues(UpaharDimens.CardPadding),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space16)) {
                        Text(
                            text = stringResource(R.string.listing_section_details),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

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

                        UpaharTextField(
                            label = stringResource(R.string.listing_description_label),
                            value = uiState.description,
                            onValueChange = {
                                if (it.length <= AppConfig.LISTING_DESCRIPTION_MAX_LENGTH) onDescriptionChange(it)
                            },
                            placeholder = stringResource(R.string.listing_description_hint),
                            supportingText = "${uiState.description.trim().length} / ${AppConfig.LISTING_DESCRIPTION_MAX_LENGTH}",
                            errorText = if (uiState.descriptionError) {
                                stringResource(R.string.listing_description_error)
                            } else {
                                null
                            },
                            singleLine = false,
                            minLines = 4,
                            maxLines = 8,
                            enabled = !uiState.isSubmitting,
                            modifier = Modifier.testTag("listing_description_input"),
                        )
                    }
                }

                // 3. Category & Condition Card (Pill Selectable Chips)
                UpaharCard(
                    contentPadding = PaddingValues(UpaharDimens.CardPadding),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space20)) {
                        Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                            Text(
                                text = stringResource(R.string.listing_category_label),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                                verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space4),
                            ) {
                                categories.forEach { cat ->
                                    UpaharSelectableChip(
                                        label = cat.name,
                                        selected = uiState.categoryId == cat.id,
                                        onClick = { onCategorySelect(cat.id) },
                                        enabled = !uiState.isSubmitting,
                                        onCard = true,
                                        modifier = Modifier.testTag("listing_category_${cat.id}"),
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                            Text(
                                text = stringResource(R.string.listing_condition_label),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                                verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space4),
                            ) {
                                ItemCondition.entries.forEach { cond ->
                                    UpaharSelectableChip(
                                        label = stringResource(cond.labelRes()),
                                        selected = uiState.condition == cond,
                                        onClick = { onConditionSelect(cond) },
                                        enabled = !uiState.isSubmitting,
                                        onCard = true,
                                        modifier = Modifier.testTag("listing_condition_${cond.wireValue}"),
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Approximate Area Card
                Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                    UpaharCard(
                        onClick = onOpenAreaSheet,
                        enabled = !uiState.isSubmitting,
                        contentPadding = PaddingValues(UpaharDimens.CardPadding),
                        border = if (uiState.areaError) {
                            BorderStroke(UpaharDimens.SelectionBorderWidth, MaterialTheme.colorScheme.error)
                        } else {
                            null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("listing_area_card"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = SoftGreen,
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Place,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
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
                            UpaharTextButton(
                                text = stringResource(R.string.action_change),
                                onClick = onOpenAreaSheet,
                                enabled = !uiState.isSubmitting,
                                modifier = Modifier.testTag("listing_area_change_button"),
                            )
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

                // 5. 100% Free Gifting Reminder Banner
                Surface(
                    shape = CardShape,
                    color = SoftGreen,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(UpaharDimens.CardPadding),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = SurfaceWhite,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.VolunteerActivism,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.listing_free_reminder),
                            style = MaterialTheme.typography.bodySmall,
                            color = BrandGreenDark,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // 6. Error Banner (Upload or Firestore)
                val errorMessage = when (val uploadError = uiState.uploadError) {
                    ListingUploadError.NotConfigured -> stringResource(R.string.listing_upload_error_not_configured)
                    ListingUploadError.Unauthenticated -> stringResource(R.string.listing_upload_error_auth)
                    ListingUploadError.AccessDenied -> stringResource(R.string.listing_upload_error_access_denied)
                    is ListingUploadError.HttpError -> stringResource(R.string.listing_upload_error_http, uploadError.statusCode)
                    ListingUploadError.Network -> stringResource(R.string.listing_upload_error_network)
                    ListingUploadError.ImageProcessing -> stringResource(R.string.listing_upload_error_image_processing)
                    ListingUploadError.Generic -> stringResource(R.string.listing_upload_error)
                    null -> uiState.submissionError?.let { stringResource(it.toStringRes()) }
                }
                if (errorMessage != null) {
                    Surface(
                        shape = UpaharShapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing),
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.padding(UpaharDimens.Space16),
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
                                text = errorMessage,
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

    if (showPhotoSourceSheet && uiState.remainingPhotoSlots > 0) {
        PhotoSourceBottomSheet(
            onDismiss = { showPhotoSourceSheet = false },
            onTakePhoto = launchCameraCapture,
            onChooseFromGallery = launchGalleryPicker,
        )
    }

    if (uiState.showAreaSheet) {
        AreaPickerBottomSheet(
            currentAreaLabel = uiState.areaLabel,
            currentRadiusKm = null,
            showRadiusPicker = false,
            isLocating = uiState.isLocating,
            locationFailureReason = uiState.locationFailureReason,
            onDismiss = onDismissAreaSheet,
            onRequestCurrentLocation = onRequestCurrentLocation,
            onPermissionDenied = onLocationPermissionDenied,
            onSelectPreset = onSelectAreaPreset,
        )
    }
}

@Composable
private fun ListingPhotoTile(
    photo: ListingPhotoInput,
    isCover: Boolean,
    itemTitle: String,
    isSubmitting: Boolean,
    localOrder: Int?,
    uploadProgress: PhotoUploadProgress?,
    removeTestTag: String,
    onRemove: () -> Unit,
) {
    val model: Any = when (photo) {
        is ListingPhotoInput.ExistingUrl -> photo.url
        is ListingPhotoInput.LocalUri -> photo.uriString
    }

    val isUploadingThisPhoto = isSubmitting &&
        localOrder != null &&
        uploadProgress != null &&
        uploadProgress.currentIndex == localOrder
    val isUploadedAlready = isSubmitting && (
        photo is ListingPhotoInput.ExistingUrl ||
            (localOrder != null && uploadProgress != null && localOrder < uploadProgress.currentIndex)
        )
    val isQueuedForUpload = isSubmitting &&
        localOrder != null &&
        (uploadProgress == null || localOrder > uploadProgress.currentIndex)

    Box(
        modifier = Modifier
            .size(132.dp)
            .clip(UpaharShapes.medium)
            .background(SurfaceAlt),
    ) {
        UpaharListingImage(
            model = model,
            contentDescription = stringResource(R.string.gift_photo_cd, itemTitle.ifBlank { "item" }),
            placeholderIconSize = 28.dp,
            modifier = Modifier.fillMaxSize(),
        )

        // Cover photo pill on the first image
        if (isCover) {
            Surface(
                shape = PillShape,
                color = SurfaceWhite.copy(alpha = 0.92f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(UpaharDimens.Space8),
            ) {
                Text(
                    text = stringResource(R.string.listing_photo_cover_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(
                        horizontal = UpaharDimens.Space8,
                        vertical = 3.dp,
                    ),
                )
            }
        }

        // Per-photo upload status overlay while submitting
        when {
            isUploadingThisPhoto -> {
                val fraction = uploadProgress.currentFileFraction.coerceIn(0f, 1f)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ScrimDark),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space4),
                    ) {
                        CircularProgressIndicator(
                            progress = { fraction },
                            color = SurfaceWhite,
                            trackColor = SurfaceWhite.copy(alpha = 0.30f),
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = "${(fraction * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = SurfaceWhite,
                        )
                    }
                }
            }

            isUploadedAlready -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ScrimDark.copy(alpha = 0.25f)),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = stringResource(R.string.listing_photo_uploaded_cd),
                                tint = SurfaceWhite,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            isQueuedForUpload -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ScrimDark.copy(alpha = 0.42f)),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = stringResource(R.string.listing_photo_uploading_cd),
                        tint = SurfaceWhite,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        // Remove button (full 48dp touch target) when not submitting
        if (!isSubmitting) {
            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .testTag(removeTestTag),
            ) {
                Surface(
                    shape = CircleShape,
                    color = SurfaceWhite.copy(alpha = 0.94f),
                    shadowElevation = 2.dp,
                    modifier = Modifier.size(28.dp),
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
}
