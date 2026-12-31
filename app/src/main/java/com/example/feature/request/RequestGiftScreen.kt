package com.example.feature.request

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppConfig
import com.example.core.GeohashUtils
import com.example.core.toStringRes
import com.example.domain.model.ItemStatus
import com.example.domain.model.RequestNoteValidation
import com.example.ui.components.EmptyState
import com.example.ui.components.ErrorState
import com.example.ui.components.LoadingState
import com.example.ui.components.UpaharBottomActionBar
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharCard
import com.example.ui.components.UpaharListingImage
import com.example.ui.components.UpaharTextField
import com.example.ui.components.UpaharTopBar
import com.example.ui.theme.BrandGreenDark
import com.example.ui.theme.BrutalBorder
import com.example.ui.theme.CardShape
import com.example.ui.theme.PillShape
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SurfaceAlt
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.UpaharDimens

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
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            UpaharTopBar(
                title = stringResource(R.string.request_gift_title),
                onNavigateBack = onNavigateBack,
                backEnabled = !formState.isSubmitting,
                backTestTag = "request_gift_back_button",
            )
        },
        bottomBar = {
            if (loaded != null) {
                UpaharBottomActionBar {
                    UpaharButtonPrimary(
                        text = stringResource(R.string.request_gift_submit_button),
                        onClick = onSubmit,
                        enabled = canSubmit,
                        isLoading = formState.isSubmitting,
                        modifier = Modifier.testTag("request_gift_submit_button"),
                    )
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
                        // 1. Compact Gift Summary Card
                        UpaharCard(
                            contentPadding = PaddingValues(UpaharDimens.Space16),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                UpaharListingImage(
                                    model = item.primaryPhotoUrl,
                                    contentDescription = stringResource(R.string.gift_photo_cd, item.title),
                                    placeholderIconSize = 24.dp,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CardShape)
                                        .border(UpaharDimens.BrutalBorderWidth, BrutalBorder, CardShape),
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
                                    Text(
                                        text = stringResource(
                                            R.string.request_gift_shared_by,
                                            item.ownerName,
                                            locationSubtitle,
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        // 2. Request Note Form or Availability Notice
                        if (loadState.existingRequest != null) {
                            UpaharCard(
                                containerColor = SoftGreen,
                                contentPadding = PaddingValues(UpaharDimens.CardPadding),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = SurfaceWhite,
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = stringResource(R.string.request_gift_already_requested),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = BrandGreenDark,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        } else if (item.status != ItemStatus.AVAILABLE) {
                            UpaharCard(
                                containerColor = SurfaceAlt,
                                contentPadding = PaddingValues(UpaharDimens.CardPadding),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.request_gift_unavailable),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            // Roomy Note Card with live character count badge
                            val trimmedLength = formState.note.trim().length
                            val errorText = when (formState.noteValidationError) {
                                RequestNoteValidation.TOO_SHORT -> stringResource(R.string.request_gift_note_error_short)
                                RequestNoteValidation.TOO_LONG -> stringResource(R.string.request_gift_note_error_long)
                                RequestNoteValidation.VALID, null -> null
                            }
                            val counterBg = when {
                                errorText != null -> MaterialTheme.colorScheme.errorContainer
                                trimmedLength >= AppConfig.REQUEST_NOTE_MIN_LENGTH -> SoftGreen
                                else -> SurfaceAlt
                            }
                            val counterFg = when {
                                errorText != null -> MaterialTheme.colorScheme.onErrorContainer
                                trimmedLength >= AppConfig.REQUEST_NOTE_MIN_LENGTH -> BrandGreenDark
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }

                            UpaharCard(
                                contentPadding = PaddingValues(UpaharDimens.CardPadding),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing)) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.request_gift_note_label),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Surface(
                                            shape = PillShape,
                                            color = counterBg,
                                        ) {
                                            Text(
                                                text = "$trimmedLength / ${AppConfig.REQUEST_NOTE_MAX_LENGTH}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = counterFg,
                                                modifier = Modifier.padding(
                                                    horizontal = UpaharDimens.Space12,
                                                    vertical = UpaharDimens.Space4,
                                                ),
                                            )
                                        }
                                    }

                                    UpaharTextField(
                                        label = "",
                                        value = formState.note,
                                        onValueChange = onNoteChange,
                                        placeholder = stringResource(R.string.request_gift_note_hint),
                                        supportingText = stringResource(R.string.request_gift_note_privacy),
                                        errorText = errorText,
                                        enabled = !formState.isSubmitting,
                                        singleLine = false,
                                        minLines = 5,
                                        maxLines = 8,
                                        modifier = Modifier.testTag("request_gift_note_input"),
                                    )
                                }
                            }

                            // 3. Short Explanation of Selection (non-clickable: 2dp border, zero shadow)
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
                                                imageVector = Icons.Outlined.Info,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space4),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.request_gift_how_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = BrandGreenDark,
                                        )
                                        Text(
                                            text = stringResource(R.string.request_gift_how_body, item.ownerName),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = BrandGreenDark,
                                        )
                                    }
                                }
                            }
                        }

                        if (formState.submissionError != null) {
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
                                        text = stringResource(formState.submissionError.toStringRes()),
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
