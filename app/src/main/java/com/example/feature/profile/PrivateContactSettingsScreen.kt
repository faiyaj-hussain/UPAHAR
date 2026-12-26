package com.example.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.toStringRes
import com.example.domain.model.ContactMethod
import com.example.domain.model.PrivateContact
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharButtonSecondary
import com.example.ui.components.UpaharConfirmDialog
import com.example.ui.components.UpaharTextField
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.UpaharDimens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateContactSettingsScreen(
    privateContact: PrivateContact?,
    formState: ProfileFormState,
    onSaveContact: (rawPhone: String, preferredMethod: ContactMethod) -> Unit,
    onRemoveContact: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var phoneInput by rememberSaveable { mutableStateOf(privateContact?.phoneE164.orEmpty()) }
    var selectedMethodName by rememberSaveable {
        mutableStateOf((privateContact?.preferredMethod ?: ContactMethod.WHATSAPP).name)
    }
    var initializedFromData by rememberSaveable { mutableStateOf(privateContact != null) }
    var showRemoveDialog by remember { mutableStateOf(false) }

    LaunchedEffect(privateContact) {
        if (!initializedFromData && privateContact != null) {
            phoneInput = privateContact.phoneE164
            selectedMethodName = privateContact.preferredMethod.name
            initializedFromData = true
        }
    }

    val selectedMethod = ContactMethod.entries.firstOrNull { it.name == selectedMethodName }
        ?: ContactMethod.WHATSAPP

    if (showRemoveDialog) {
        UpaharConfirmDialog(
            title = stringResource(R.string.contact_settings_remove_title),
            message = stringResource(R.string.contact_settings_remove_message),
            confirmLabel = stringResource(R.string.contact_settings_remove_button),
            isDestructive = true,
            onConfirm = {
                showRemoveDialog = false
                onRemoveContact()
            },
            onDismiss = { showRemoveDialog = false },
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Box {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = stringResource(R.string.contact_settings_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onNavigateBack,
                                modifier = Modifier.testTag("contact_settings_back_button"),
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
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        },
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = UpaharDimens.MaxContentWidth)
                    .verticalScroll(rememberScrollState())
                    .padding(UpaharDimens.ScreenHorizontalPadding),
            ) {
                // Explicit privacy disclosure before saving (PRD F2.5)
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = SoftGreen,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.padding(UpaharDimens.Space16),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(UpaharDimens.Space12))
                        Column {
                            Text(
                                text = stringResource(R.string.contact_settings_disclosure_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Spacer(modifier = Modifier.height(UpaharDimens.Space4))
                            Text(
                                text = stringResource(R.string.contact_settings_disclosure_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(UpaharDimens.Space20))

                if (formState.submissionError != null) {
                    val errorMsg = stringResource(formState.submissionError.toStringRes())
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = UpaharDimens.Space16),
                    ) {
                        Text(
                            text = errorMsg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(UpaharDimens.Space12),
                        )
                    }
                }

                UpaharTextField(
                    label = stringResource(R.string.contact_settings_phone_label),
                    value = phoneInput,
                    onValueChange = { phoneInput = it },
                    placeholder = stringResource(R.string.contact_settings_phone_hint),
                    supportingText = stringResource(R.string.contact_settings_phone_helper),
                    errorText = if (formState.phoneError) {
                        stringResource(R.string.contact_phone_error_invalid)
                    } else null,
                    enabled = !formState.isSubmitting,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.testTag("private_phone_input"),
                )

                Spacer(modifier = Modifier.height(UpaharDimens.Space20))

                Text(
                    text = stringResource(R.string.contact_settings_method_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Spacer(modifier = Modifier.height(UpaharDimens.Space8))

                Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                    ContactMethod.entries.forEach { method ->
                        val label = when (method) {
                            ContactMethod.WHATSAPP -> stringResource(R.string.contact_method_whatsapp)
                            ContactMethod.CALL -> stringResource(R.string.contact_method_call)
                            ContactMethod.SMS -> stringResource(R.string.contact_method_sms)
                        }
                        val isSelected = selectedMethod == method
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (isSelected) SoftGreen else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = UpaharDimens.CardBorderWidth,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = UpaharDimens.MinTouchTarget)
                                .clickable(enabled = !formState.isSubmitting) {
                                    selectedMethodName = method.name
                                }
                                .testTag("contact_method_${method.wireValue}"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(
                                    horizontal = UpaharDimens.Space12,
                                    vertical = UpaharDimens.Space8,
                                ),
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = null,
                                    enabled = !formState.isSubmitting,
                                )
                                Spacer(modifier = Modifier.width(UpaharDimens.Space8))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(UpaharDimens.Space24))

                UpaharButtonPrimary(
                    text = stringResource(R.string.contact_settings_save_button),
                    onClick = { onSaveContact(phoneInput, selectedMethod) },
                    isLoading = formState.isSubmitting,
                    modifier = Modifier.testTag("save_contact_button"),
                )

                if (privateContact != null) {
                    Spacer(modifier = Modifier.height(UpaharDimens.Space12))
                    UpaharButtonSecondary(
                        text = stringResource(R.string.contact_settings_remove_button),
                        onClick = { showRemoveDialog = true },
                        enabled = !formState.isSubmitting,
                        isDestructive = true,
                        modifier = Modifier.testTag("remove_contact_button"),
                    )
                }

                Spacer(modifier = Modifier.height(UpaharDimens.Space24))
            }
        }
    }
}
