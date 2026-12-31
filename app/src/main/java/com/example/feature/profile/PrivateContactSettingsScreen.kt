package com.example.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.ui.components.UpaharBottomActionBar
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharButtonSecondary
import com.example.ui.components.UpaharCard
import com.example.ui.components.UpaharConfirmDialog
import com.example.ui.components.UpaharTextField
import com.example.ui.components.UpaharTopBar
import com.example.ui.theme.CardShape
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.InkOnWarm
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SurfaceAlt
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.WarmYellow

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
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            UpaharTopBar(
                title = stringResource(R.string.contact_settings_title),
                onNavigateBack = onNavigateBack,
                backTestTag = "contact_settings_back_button",
            )
        },
        bottomBar = {
            UpaharBottomActionBar {
                UpaharButtonPrimary(
                    text = stringResource(R.string.contact_settings_save_button),
                    onClick = { onSaveContact(phoneInput, selectedMethod) },
                    isLoading = formState.isSubmitting,
                    modifier = Modifier.testTag("save_contact_button"),
                )
            }
        },
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space16),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = UpaharDimens.MaxContentWidth)
                    .verticalScroll(rememberScrollState())
                    .padding(
                        horizontal = UpaharDimens.ScreenHorizontalPadding,
                        vertical = UpaharDimens.Space16,
                    ),
            ) {
                // Explicit privacy disclosure before saving (PRD F2.5)
                UpaharCard(
                    containerColor = SoftGreen,
                    contentPadding = PaddingValues(UpaharDimens.Space16),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Surface(
                            shape = CircleShape,
                            color = SurfaceWhite,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(UpaharDimens.Space12))
                        Column(modifier = Modifier.weight(1f)) {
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

                if (formState.submissionError != null) {
                    val errorMsg = stringResource(formState.submissionError.toStringRes())
                    UpaharCard(
                        containerColor = ErrorContainerLight,
                        border = BorderStroke(
                            UpaharDimens.BrutalBorderWidth,
                            MaterialTheme.colorScheme.error,
                        ),
                        contentPadding = PaddingValues(UpaharDimens.Space16),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = errorMsg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }

                UpaharCard(
                    contentPadding = PaddingValues(UpaharDimens.CardPaddingLarge),
                    modifier = Modifier.fillMaxWidth(),
                ) {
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

                    Spacer(modifier = Modifier.height(UpaharDimens.SectionSpacing))

                    Text(
                        text = stringResource(R.string.contact_settings_method_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    Spacer(modifier = Modifier.height(UpaharDimens.ItemSpacing))

                    Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                        ContactMethod.entries.forEach { method ->
                            val label = when (method) {
                                ContactMethod.WHATSAPP -> stringResource(R.string.contact_method_whatsapp)
                                ContactMethod.CALL -> stringResource(R.string.contact_method_call)
                                ContactMethod.SMS -> stringResource(R.string.contact_method_sms)
                            }
                            val isSelected = selectedMethod == method
                            Surface(
                                shape = CardShape,
                                color = if (isSelected) WarmYellow else SurfaceAlt,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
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
                                        colors = RadioButtonDefaults.colors(
                                            selectedColor = InkOnWarm,
                                            unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        ),
                                    )
                                    Spacer(modifier = Modifier.width(UpaharDimens.Space8))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isSelected) {
                                            InkOnWarm
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                if (privateContact != null) {
                    Spacer(modifier = Modifier.height(UpaharDimens.Space8))
                    UpaharButtonSecondary(
                        text = stringResource(R.string.contact_settings_remove_button),
                        onClick = { showRemoveDialog = true },
                        enabled = !formState.isSubmitting,
                        isDestructive = true,
                        modifier = Modifier.testTag("remove_contact_button"),
                    )
                }

                Spacer(modifier = Modifier.height(UpaharDimens.Space8))
            }
        }
    }
}
