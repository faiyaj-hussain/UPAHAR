package com.example.feature.safety

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.example.R
import com.example.domain.model.ReportDraft
import com.example.domain.model.ReportReason
import com.example.domain.model.ReportTargetType
import com.example.domain.model.SafetyRules
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharTextField
import com.example.ui.theme.SoftOrange
import com.example.ui.theme.UpaharDimens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportBottomSheet(
    targetType: ReportTargetType,
    targetId: String,
    targetOwnerId: String? = null,
    targetTitle: String? = null,
    neighborNameForBlock: String? = null,
    showAlsoBlockOption: Boolean = true,
    isSubmitting: Boolean = false,
    onDismiss: () -> Unit,
    onSubmit: (draft: ReportDraft, alsoBlock: Boolean) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedReason by rememberSaveable { mutableStateOf(ReportReason.MONEY_OR_SELLING) }
    var details by rememberSaveable { mutableStateOf("") }
    var alsoBlock by rememberSaveable { mutableStateOf(false) }

    val isDetailsValid = SafetyRules.isReportDetailsValid(details)
    val sheetTitle = if (targetType == ReportTargetType.ITEM) {
        stringResource(R.string.report_sheet_title_listing)
    } else {
        stringResource(R.string.report_sheet_title_neighbor)
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = UpaharDimens.ScreenHorizontalPadding)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = UpaharDimens.Space24),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Flag,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        text = sheetTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    enabled = !isSubmitting,
                    modifier = Modifier.testTag("report_sheet_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.action_close),
                    )
                }
            }

            if (!targetTitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(UpaharDimens.Space4))
                Text(
                    text = targetTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(UpaharDimens.Space8))
            Text(
                text = stringResource(R.string.report_sheet_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(UpaharDimens.Space16))
            Text(
                text = stringResource(R.string.report_sheet_reason_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(UpaharDimens.Space8))

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(UpaharDimens.CardBorderWidth, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.selectableGroup()) {
                    ReportReason.entries.forEachIndexed { index, reason ->
                        val isSelected = selectedReason == reason
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = UpaharDimens.MinTouchTarget)
                                .selectable(
                                    selected = isSelected,
                                    enabled = !isSubmitting,
                                    role = Role.RadioButton,
                                    onClick = { selectedReason = reason },
                                )
                                .padding(horizontal = UpaharDimens.Space12, vertical = UpaharDimens.Space8)
                                .testTag("report_reason_${reason.wireValue}"),
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = null,
                                enabled = !isSubmitting,
                            )
                            Spacer(modifier = Modifier.width(UpaharDimens.Space12))
                            Text(
                                text = reason.displayLabel(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (index < ReportReason.entries.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(UpaharDimens.Space16))
            UpaharTextField(
                label = stringResource(R.string.report_sheet_details_label),
                value = details,
                onValueChange = { details = it },
                placeholder = stringResource(R.string.report_sheet_details_hint),
                supportingText = "${details.trim().length} / ${SafetyRules.REPORT_DETAILS_MAX_LENGTH}",
                errorText = if (!isDetailsValid) stringResource(R.string.report_sheet_details_error) else null,
                enabled = !isSubmitting,
                singleLine = false,
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.testTag("report_details_input"),
            )

            if (showAlsoBlockOption) {
                Spacer(modifier = Modifier.height(UpaharDimens.Space12))
                val alsoBlockLabel = if (!neighborNameForBlock.isNullOrBlank()) {
                    stringResource(R.string.report_sheet_also_block, neighborNameForBlock)
                } else {
                    stringResource(R.string.report_sheet_also_block_generic)
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = SoftOrange,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = UpaharDimens.MinTouchTarget)
                            .toggleable(
                                value = alsoBlock,
                                enabled = !isSubmitting,
                                role = Role.Checkbox,
                                onValueChange = { alsoBlock = it },
                            )
                            .padding(horizontal = UpaharDimens.Space12, vertical = UpaharDimens.Space8)
                            .testTag("report_also_block_checkbox"),
                    ) {
                        Checkbox(
                            checked = alsoBlock,
                            onCheckedChange = null,
                            enabled = !isSubmitting,
                        )
                        Spacer(modifier = Modifier.width(UpaharDimens.Space8))
                        Text(
                            text = alsoBlockLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(UpaharDimens.Space20))
            UpaharButtonPrimary(
                text = stringResource(R.string.report_sheet_submit_button),
                onClick = {
                    onSubmit(
                        ReportDraft(
                            targetType = targetType,
                            targetId = targetId,
                            targetOwnerId = targetOwnerId,
                            targetTitle = targetTitle,
                            reason = selectedReason,
                            details = details.trim(),
                        ),
                        alsoBlock && showAlsoBlockOption,
                    )
                },
                enabled = isDetailsValid && !isSubmitting,
                isLoading = isSubmitting,
                modifier = Modifier.testTag("report_submit_button"),
            )
        }
    }
}

@Composable
private fun ReportReason.displayLabel(): String = when (this) {
    ReportReason.MONEY_OR_SELLING -> stringResource(R.string.report_reason_money)
    ReportReason.PROHIBITED_ITEM -> stringResource(R.string.report_reason_prohibited)
    ReportReason.HARASSMENT_OR_SAFETY -> stringResource(R.string.report_reason_harassment)
    ReportReason.SPAM_OR_FAKE -> stringResource(R.string.report_reason_spam)
    ReportReason.NO_SHOW_OR_MISLEADING -> stringResource(R.string.report_reason_no_show)
    ReportReason.OTHER -> stringResource(R.string.report_reason_other)
}
