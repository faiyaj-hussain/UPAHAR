package com.example.feature.request

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.CenterAlignedTopAppBar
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.R
import com.example.core.AppConfig
import com.example.core.GeohashUtils
import com.example.core.toStringRes
import com.example.domain.model.ItemStatus
import com.example.domain.model.RequestNoteValidation
import com.example.ui.components.EmptyState
import com.example.ui.components.ErrorState
import com.example.ui.components.LoadingState
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharTextField
import com.example.ui.theme.InkMuted
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SurfaceAlt
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.UpaharShapes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequestGiftScreen(
    loadState: RequestGiftLoadState,
    formState: RequestGiftFormState,
    onNoteChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onRetry: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loaded = loadState as? RequestGiftLoadState.Loaded
    val canSubmit = loaded != null &&
        !loaded.isOwnListing &&
        loaded.existingRequest == null &&
        loaded.item.status == ItemStatus.AVAILABLE

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = stringResource(R.string.request_gift_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onNavigateBack,
                                enabled = !formState.isSubmitting,
                                modifier = Modifier.testTag("request_gift_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.action_back),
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
            if (loaded != null) {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(
                                    horizontal = UpaharDimens.ScreenHorizontalPadding,
                                    vertical = UpaharDimens.Space12,
                                ),
                        ) {
                            UpaharButtonPrimary(
                                text = stringResource(R.string.request_gift_submit_button),
                                onClick = onSubmit,
                                enabled = canSubmit,
                                isLoading = formState.isSubmitting,
                                modifier = Modifier.testTag("request_gift_submit_button"),
                            )
                        }
                    }
                }
            }
        },
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        when (loadState) {
            RequestGiftLoadState.Loading -> {
                LoadingState(modifier = Modifier.padding(innerPadding))
            }
            RequestGiftLoadState.NotFound -> {
                EmptyState(
                    icon = Icons.Outlined.Inventory2,
                    title = stringResource(R.string.gift_detail_not_found_title),
                    subtitle = stringResource(R.string.gift_detail_not_found_subtitle),
                    modifier = Modifier.padding(innerPadding),
                )
            }
            is RequestGiftLoadState.Error -> {
                ErrorState(
                    message = stringResource(loadState.error.toStringRes()),
                    onRetry = onRetry,
                    modifier = Modifier.padding(innerPadding),
                )
            }
            is RequestGiftLoadState.Loaded -> {
                val item = loadState.item
                val locationSubtitle = loadState.distanceKm?.let {
                    GeohashUtils.formatApproxDistance(it)
                } ?: item.areaLabel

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
                            .widthIn(max = UpaharDimens.MaxContentWidth)
                            .fillMaxWidth()
                            .padding(
                                horizontal = UpaharDimens.ScreenHorizontalPadding,
                                vertical = UpaharDimens.Space20,
                            ),
                    ) {
                        // Compact Gift Summary Card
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
                                    if (item.primaryPhotoUrl != null) {
                                        AsyncImage(
                                            model = item.primaryPhotoUrl,
                                            contentDescription = stringResource(R.string.gift_photo_cd, item.title),
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Inventory2,
                                            contentDescription = null,
                                            tint = InkMuted,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }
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
                                    Text(
                                        text = stringResource(
                                            R.string.request_gift_shared_by,
                                            item.ownerName,
                                            locationSubtitle,
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        if (loadState.existingRequest != null) {
                            Surface(
                                shape = UpaharShapes.small,
                                color = SoftGreen,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.request_gift_already_requested),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(UpaharDimens.Space16),
                                )
                            }
                        } else if (item.status != ItemStatus.AVAILABLE) {
                            Surface(
                                shape = UpaharShapes.small,
                                color = SurfaceAlt,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.request_gift_unavailable),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(UpaharDimens.Space16),
                                )
                            }
                        } else {
                            // Required 10-300 char note field (per PRD F5 & Product Owner Decision)
                            val errorText = when (formState.noteValidationError) {
                                RequestNoteValidation.TOO_SHORT -> stringResource(R.string.request_gift_note_error_short)
                                RequestNoteValidation.TOO_LONG -> stringResource(R.string.request_gift_note_error_long)
                                RequestNoteValidation.VALID, null -> null
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space4)) {
                                UpaharTextField(
                                    label = stringResource(R.string.request_gift_note_label),
                                    value = formState.note,
                                    onValueChange = onNoteChange,
                                    placeholder = stringResource(R.string.request_gift_note_hint),
                                    supportingText = "${formState.note.trim().length} / ${AppConfig.REQUEST_NOTE_MAX_LENGTH} · ${stringResource(R.string.request_gift_note_privacy)}",
                                    errorText = errorText,
                                    enabled = !formState.isSubmitting,
                                    singleLine = false,
                                    minLines = 4,
                                    maxLines = 7,
                                    modifier = Modifier.testTag("request_gift_note_input"),
                                )
                            }

                            // SoftGreen "How selection works" Explainer Card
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
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(20.dp),
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space4)) {
                                        Text(
                                            text = stringResource(R.string.request_gift_how_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = stringResource(R.string.request_gift_how_body, item.ownerName),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }

                        if (formState.submissionError != null) {
                            Surface(
                                shape = UpaharShapes.small,
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(formState.submissionError.toStringRes()),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(UpaharDimens.Space12),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(UpaharDimens.Space8))
                    }
                }
            }
        }
    }
}
