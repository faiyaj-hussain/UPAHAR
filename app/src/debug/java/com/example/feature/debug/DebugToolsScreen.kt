package com.example.feature.debug

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.ui.components.StatusChipTone
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharButtonSecondary
import com.example.ui.components.UpaharCard
import com.example.ui.components.UpaharStatusChip
import com.example.ui.components.UpaharTopBar
import com.example.ui.theme.CardShape
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SurfaceAlt
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.UpaharDimens
import kotlinx.coroutines.launch

private const val EXTRA_IS_SENSITIVE_COMPAT = "android.content.extra.IS_SENSITIVE"

@Composable
fun DebugToolsScreen(
    viewModel: DebugTokenViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!BuildConfig.DEBUG) return

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val copiedSensitiveMessage = stringResource(R.string.debug_token_copied_snackbar)
    val copyUnavailableMessage = stringResource(R.string.debug_token_copy_unavailable)
    val clipboardClearedMessage = stringResource(R.string.debug_clipboard_cleared_snackbar)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding(),
            )
        },
        topBar = {
            UpaharTopBar(
                title = stringResource(R.string.debug_tools_screen_title),
                onNavigateBack = onNavigateBack,
                backTestTag = "debug_tools_back_button",
            )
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
                    .navigationBarsPadding()
                    .padding(
                        horizontal = UpaharDimens.ScreenHorizontalPadding,
                        vertical = UpaharDimens.Space16,
                    ),
            ) {
                // Explicit warning banner: temporary account credential, do not share
                UpaharCard(
                    containerColor = ErrorContainerLight,
                    border = BorderStroke(
                        UpaharDimens.BrutalBorderWidth,
                        MaterialTheme.colorScheme.error,
                    ),
                    contentPadding = PaddingValues(UpaharDimens.Space16),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("debug_token_warning_banner"),
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = SurfaceWhite,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Column(
                            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space4),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = stringResource(R.string.debug_token_warning_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                text = stringResource(R.string.debug_token_warning_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }

                // Token metadata card (raw token is never displayed or logged)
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
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
                                modifier = Modifier.weight(1f),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = SoftGreen,
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.BugReport,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = stringResource(R.string.debug_token_card_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            UpaharStatusChip(
                                label = stringResource(R.string.debug_only_badge),
                                tone = StatusChipTone.WARNING,
                            )
                        }

                        if (uiState.isLoading) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = UpaharDimens.Space8),
                            ) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = stringResource(R.string.debug_token_loading),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        uiState.error?.let { error ->
                            val errorText = when (error) {
                                DebugTokenError.SIGNED_OUT -> stringResource(R.string.debug_token_error_signed_out)
                                DebugTokenError.TOKEN_REFRESH_FAILED -> stringResource(R.string.debug_token_error_refresh_failed)
                                DebugTokenError.TOKEN_PARSE_FAILED -> stringResource(R.string.debug_token_error_parse_failed)
                            }
                            Surface(
                                shape = CardShape,
                                color = ErrorContainerLight,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("debug_token_error_box"),
                            ) {
                                Text(
                                    text = errorText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(UpaharDimens.Space12),
                                )
                            }
                        }

                        val meta = uiState.metadata
                        val notAvailable = stringResource(R.string.debug_token_value_unavailable)
                        val roleDisplay = when {
                            meta == null -> notAvailable
                            meta.hasRoleClaim && !meta.roleClaimValue.isNullOrBlank() ->
                                stringResource(R.string.debug_token_role_present_value, meta.roleClaimValue)
                            meta.hasRoleClaim ->
                                stringResource(R.string.debug_token_role_present)
                            else ->
                                stringResource(R.string.debug_token_role_absent)
                        }

                        DebugMetadataRow(
                            label = stringResource(R.string.debug_token_field_uid),
                            value = meta?.firebaseUid ?: uiState.firebaseUid ?: notAvailable,
                            monospace = true,
                            testTag = "debug_token_uid_value",
                        )
                        DebugMetadataRow(
                            label = stringResource(R.string.debug_token_field_aud),
                            value = meta?.audience ?: notAvailable,
                            monospace = true,
                            testTag = "debug_token_aud_value",
                        )
                        DebugMetadataRow(
                            label = stringResource(R.string.debug_token_field_iss),
                            value = meta?.issuer ?: notAvailable,
                            monospace = true,
                            testTag = "debug_token_iss_value",
                        )
                        DebugMetadataRow(
                            label = stringResource(R.string.debug_token_field_role),
                            value = roleDisplay,
                            monospace = false,
                            testTag = "debug_token_role_value",
                        )

                        Text(
                            text = stringResource(R.string.debug_token_not_displayed_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Explicit action buttons
                UpaharButtonPrimary(
                    text = stringResource(R.string.debug_token_action_copy),
                    onClick = {
                        val token = viewModel.getTokenForExplicitCopy()
                        if (token != null) {
                            copySensitiveTextToClipboard(
                                context = context,
                                label = "UPAHAR Debug Firebase ID Token",
                                sensitiveValue = token,
                            )
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(copiedSensitiveMessage)
                            }
                        } else {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(copyUnavailableMessage)
                            }
                        }
                    },
                    enabled = uiState.hasTokenReady && !uiState.isLoading,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier.testTag("debug_copy_id_token_button"),
                )

                UpaharButtonSecondary(
                    text = stringResource(R.string.debug_token_action_refresh),
                    onClick = viewModel::refreshFreshIdToken,
                    enabled = !uiState.isLoading,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier.testTag("debug_refresh_id_token_button"),
                )

                UpaharButtonSecondary(
                    text = stringResource(R.string.debug_token_action_clear_clipboard),
                    onClick = {
                        clearClipboardSafely(context)
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(clipboardClearedMessage)
                        }
                    },
                    isDestructive = true,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier.testTag("debug_clear_clipboard_button"),
                )

                Spacer(modifier = Modifier.height(UpaharDimens.Space8))
            }
        }
    }
}

@Composable
private fun DebugMetadataRow(
    label: String,
    value: String,
    monospace: Boolean,
    testTag: String,
) {
    Surface(
        shape = CardShape,
        color = SurfaceAlt,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space2),
            modifier = Modifier.padding(
                horizontal = UpaharDimens.Space16,
                vertical = UpaharDimens.Space12,
            ),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = if (monospace) {
                    MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
                } else {
                    MaterialTheme.typography.bodyMedium
                },
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag(testTag),
            )
        }
    }
}

private fun copySensitiveTextToClipboard(
    context: Context,
    label: String,
    sensitiveValue: String,
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    val clip = ClipData.newPlainText(label, sensitiveValue).apply {
        description.extras = PersistableBundle().apply {
            val key = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ClipDescription.EXTRA_IS_SENSITIVE
            } else {
                EXTRA_IS_SENSITIVE_COMPAT
            }
            putBoolean(key, true)
        }
    }
    clipboard.setPrimaryClip(clip)
}

private fun clearClipboardSafely(context: Context) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        clipboard.clearPrimaryClip()
    } else {
        clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
    }
}
