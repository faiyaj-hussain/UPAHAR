package com.example.feature.safety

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.toStringRes
import com.example.ui.components.UpaharBottomActionBar
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharCard
import com.example.ui.components.UpaharConfirmDialog
import com.example.ui.components.UpaharTextField
import com.example.ui.components.UpaharTopBar
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.UpaharDimens

@Composable
fun DeleteAccountScreen(
    onNavigateBack: () -> Unit,
    onAccountDeleted: () -> Unit,
    viewModel: DeleteAccountViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    var showFinalDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                DeleteAccountEvent.AccountDeleted -> {
                    onAccountDeleted()
                }
            }
        }
    }

    LaunchedEffect(uiState.error) {
        val err = uiState.error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(resources.getString(err.toStringRes()))
        viewModel.clearError()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            UpaharTopBar(
                title = stringResource(R.string.delete_account_title),
                onNavigateBack = onNavigateBack,
                backEnabled = !uiState.isDeleting,
                backTestTag = "delete_account_back_button",
            )
        },
        bottomBar = {
            UpaharBottomActionBar {
                UpaharButtonPrimary(
                    text = if (uiState.isDeleting) {
                        stringResource(R.string.delete_account_progress)
                    } else {
                        stringResource(R.string.delete_account_cta)
                    },
                    onClick = { showFinalDialog = true },
                    enabled = uiState.canSubmit,
                    isLoading = uiState.isDeleting,
                    isDestructive = true,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.DeleteForever,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    modifier = Modifier.testTag("delete_account_submit_button"),
                )
            }
        },
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = UpaharDimens.MaxContentWidth)
                    .verticalScroll(rememberScrollState())
                    .padding(
                        horizontal = UpaharDimens.ScreenHorizontalPadding,
                        vertical = UpaharDimens.Space16,
                    ),
                verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space16),
            ) {
                UpaharCard(
                    contentPadding = PaddingValues(UpaharDimens.CardPaddingLarge),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = ErrorContainerLight,
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.WarningAmber,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.delete_account_headline),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Text(
                            text = stringResource(R.string.delete_account_intro),
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Spacer(modifier = Modifier.height(UpaharDimens.Space4))

                        DeletionBullet(text = stringResource(R.string.delete_account_bullet_1))
                        DeletionBullet(text = stringResource(R.string.delete_account_bullet_2))
                        DeletionBullet(text = stringResource(R.string.delete_account_bullet_3))
                        DeletionBullet(text = stringResource(R.string.delete_account_bullet_4))
                    }
                }

                UpaharCard(
                    contentPadding = PaddingValues(UpaharDimens.CardPaddingLarge),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    UpaharTextField(
                        label = stringResource(R.string.delete_account_confirm_label),
                        value = uiState.confirmationText,
                        onValueChange = viewModel::onConfirmationTextChanged,
                        placeholder = stringResource(R.string.delete_account_confirm_hint),
                        supportingText = stringResource(R.string.delete_account_confirm_helper),
                        enabled = !uiState.isDeleting,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                        ),
                        modifier = Modifier.testTag("delete_account_confirm_input"),
                    )
                }

                Spacer(modifier = Modifier.height(UpaharDimens.Space8))
            }
        }
    }

    if (showFinalDialog) {
        UpaharConfirmDialog(
            title = stringResource(R.string.dialog_delete_account_title),
            message = stringResource(R.string.dialog_delete_account_message),
            confirmLabel = stringResource(R.string.dialog_delete_account_confirm),
            isDestructive = true,
            onConfirm = {
                showFinalDialog = false
                viewModel.confirmDeleteAccount()
            },
            onDismiss = { showFinalDialog = false },
        )
    }
}

@Composable
private fun DeletionBullet(text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = "•",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.error,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}
