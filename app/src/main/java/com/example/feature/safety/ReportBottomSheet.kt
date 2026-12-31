package com.example.feature.safety

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ReportDraft
import com.example.domain.model.ReportReason
import com.example.domain.model.ReportTargetType
import com.example.domain.model.SafetyRules
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharSheet
import com.example.ui.components.UpaharSheetHeader
import com.example.ui.components.UpaharTextField
import com.example.ui.components.upaharBrutalShadow
import com.example.ui.theme.BrutalBorder
import com.example.ui.theme.CardShape
import com.example.ui.theme.DisabledBorder
import com.example.ui.theme.DisabledSurface
import com.example.ui.theme.Ink
import com.example.ui.theme.InkOnWarm
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.WarmYellow
import com.example.ui.theme.WarningContainerLight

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

    UpaharSheet(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        sheetState = sheetState,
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
            UpaharSheetHeader(
                title = sheetTitle,
                subtitle = targetTitle?.takeIf { it.isNotBlank() },
                trailing = {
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
                },
            )

            Spacer(modifier = Modifier.height(UpaharDimens.Space8))
            Text(
                text = stringResource(R.string.report_sheet_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(UpaharDimens.Space20))
            Text(
                text = stringResource(R.string.report_sheet_reason_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(UpaharDimens.ItemSpacing))

            Column(
                verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
            ) {
                ReportReason.entries.forEach { reason ->
                    val isSelected = selectedReason == reason
                    val interactionSource = remember { MutableInteractionSource() }
                    val rowEnabled = !isSubmitting
                    Surface(
                        shape = CardShape,
                        color = when {
                            !rowEnabled -> DisabledSurface
                            isSelected -> WarmYellow
                            else -> SurfaceWhite
                        },
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        border = BorderStroke(
                            UpaharDimens.BrutalBorderWidth,
                            if (rowEnabled) BrutalBorder else DisabledBorder,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .upaharBrutalShadow(
                                shape = CardShape,
                                shadowOffset = UpaharDimens.BrutalShadowOffsetSmall,
                                enabled = rowEnabled,
                                interactionSource = interactionSource,
                            )
                            .defaultMinSize(minHeight = 52.dp)
                            .selectable(
                                selected = isSelected,
                                enabled = rowEnabled,
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.RadioButton,
                                onClick = { selectedReason = reason },
                            )
                            .testTag("report_reason_${reason.wireValue}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(
                                horizontal = UpaharDimens.Space12,
                                vertical = UpaharDimens.Space12,
                            ),
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = null,
                                enabled = rowEnabled,
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = InkOnWarm,
                                    unselectedColor = Ink,
                                ),
                            )
                            Spacer(modifier = Modifier.width(UpaharDimens.Space12))
                            Text(
                                text = reason.displayLabel(),
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isSelected) {
                                    InkOnWarm
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(UpaharDimens.Space20))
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
                Spacer(modifier = Modifier.height(UpaharDimens.Space16))
                val alsoBlockLabel = if (!neighborNameForBlock.isNullOrBlank()) {
                    stringResource(R.string.report_sheet_also_block, neighborNameForBlock)
                } else {
                    stringResource(R.string.report_sheet_also_block_generic)
                }
                val blockInteractionSource = remember { MutableInteractionSource() }
                val blockEnabled = !isSubmitting
                Surface(
                    shape = CardShape,
                    color = when {
                        !blockEnabled -> DisabledSurface
                        alsoBlock -> WarmYellow
                        else -> WarningContainerLight
                    },
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    border = BorderStroke(
                        UpaharDimens.BrutalBorderWidth,
                        if (blockEnabled) BrutalBorder else DisabledBorder,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .upaharBrutalShadow(
                            shape = CardShape,
                            shadowOffset = UpaharDimens.BrutalShadowOffsetSmall,
                            enabled = blockEnabled,
                            interactionSource = blockInteractionSource,
                        ),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .toggleable(
                                value = alsoBlock,
                                enabled = blockEnabled,
                                interactionSource = blockInteractionSource,
                                indication = null,
                                role = Role.Checkbox,
                                onValueChange = { alsoBlock = it },
                            )
                            .padding(horizontal = UpaharDimens.Space12, vertical = UpaharDimens.Space8)
                            .testTag("report_also_block_checkbox"),
                    ) {
                        Checkbox(
                            checked = alsoBlock,
                            onCheckedChange = null,
                            enabled = blockEnabled,
                            colors = CheckboxDefaults.colors(
                                checkedColor = InkOnWarm,
                                checkmarkColor = SurfaceWhite,
                                uncheckedColor = InkOnWarm,
                            ),
                        )
                        Spacer(modifier = Modifier.width(UpaharDimens.Space8))
                        Text(
                            text = alsoBlockLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = InkOnWarm,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(UpaharDimens.Space24))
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
                isDestructive = true,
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
