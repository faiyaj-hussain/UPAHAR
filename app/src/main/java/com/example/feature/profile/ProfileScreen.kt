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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.core.PhoneValidator
import com.example.core.toStringRes
import com.example.domain.model.AccountStatus
import com.example.domain.model.ContactMethod
import com.example.domain.model.PrivateContact
import com.example.domain.model.UserProfile
import com.example.feature.debug.DebugToolsEntry
import com.example.feature.debug.DebugToolsProfileSection
import com.example.ui.components.ErrorState
import com.example.ui.components.LoadingState
import com.example.ui.components.StatusChipTone
import com.example.ui.components.UpaharButtonSecondary
import com.example.ui.components.UpaharConfirmDialog
import com.example.ui.components.UpaharStatusChip
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.UpaharDimens
import java.util.Calendar

@Composable
fun ProfileScreen(
    uiState: ProfileUiState,
    onRetry: () -> Unit,
    onEditPublicProfile: () -> Unit,
    onUpdatePrivateContact: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenBlockedUsers: () -> Unit,
    onOpenHelpSafety: () -> Unit,
    onOpenDeleteAccount: () -> Unit,
    onSignOutConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenDebugTools: () -> Unit = {},
) {
    var showSignOutDialog by remember { mutableStateOf(false) }

    if (showSignOutDialog) {
        UpaharConfirmDialog(
            title = stringResource(R.string.profile_sign_out_title),
            message = stringResource(R.string.profile_sign_out_message),
            confirmLabel = stringResource(R.string.profile_action_sign_out),
            isDestructive = true,
            onConfirm = {
                showSignOutDialog = false
                onSignOutConfirmed()
            },
            onDismiss = { showSignOutDialog = false },
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header bar matching Stitch Profile layout
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = UpaharDimens.ScreenHorizontalPadding,
                            vertical = UpaharDimens.Space16,
                        ),
                ) {
                    Text(
                        text = stringResource(R.string.profile_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    UpaharStatusChip(
                        label = stringResource(R.string.profile_badge_public_private),
                        tone = StatusChipTone.POSITIVE,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }

        when (uiState) {
            ProfileUiState.Loading -> {
                LoadingState()
            }
            is ProfileUiState.Error -> {
                ErrorState(
                    message = stringResource(uiState.error.toStringRes()),
                    onRetry = onRetry,
                )
            }
            is ProfileUiState.Loaded -> {
                ProfileLoadedContent(
                    profile = uiState.profile,
                    privateContact = uiState.privateContact,
                    onEditPublicProfile = onEditPublicProfile,
                    onUpdatePrivateContact = onUpdatePrivateContact,
                    onOpenNotifications = onOpenNotifications,
                    onOpenBlockedUsers = onOpenBlockedUsers,
                    onOpenHelpSafety = onOpenHelpSafety,
                    onOpenDeleteAccount = onOpenDeleteAccount,
                    onSignOutClick = { showSignOutDialog = true },
                    onOpenDebugTools = onOpenDebugTools,
                )
            }
        }
    }
}

@Composable
private fun ProfileLoadedContent(
    profile: UserProfile,
    privateContact: PrivateContact?,
    onEditPublicProfile: () -> Unit,
    onUpdatePrivateContact: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenBlockedUsers: () -> Unit,
    onOpenHelpSafety: () -> Unit,
    onOpenDeleteAccount: () -> Unit,
    onSignOutClick: () -> Unit,
    onOpenDebugTools: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier.fillMaxSize(),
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
            if (profile.status == AccountStatus.SUSPENDED) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.profile_status_suspended_banner),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(UpaharDimens.Space12),
                    )
                }
            }

            // 1. Public Profile Card (zero PII)
            PublicProfileCard(
                profile = profile,
                onEditClick = onEditPublicProfile,
            )

            // 2. Private Contact Settings Card (isolated collection)
            PrivateContactCard(
                privateContact = privateContact,
                isActiveUser = profile.isActive,
                onUpdateClick = onUpdatePrivateContact,
            )

            // 3. Notifications & Help & Safety utility rows
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(UpaharDimens.CardBorderWidth, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .clickable(onClick = onOpenNotifications)
                            .padding(horizontal = UpaharDimens.Space16, vertical = UpaharDimens.Space12)
                            .testTag("profile_notifications_row"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(UpaharDimens.Space12))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.notifications_settings_title),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.notifications_settings_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(horizontal = UpaharDimens.Space16),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .clickable(onClick = onOpenBlockedUsers)
                            .padding(horizontal = UpaharDimens.Space16, vertical = UpaharDimens.Space12)
                            .testTag("profile_blocked_users_row"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Block,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(UpaharDimens.Space12))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.profile_menu_blocked_neighbors),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.profile_menu_blocked_neighbors_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(horizontal = UpaharDimens.Space16),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .clickable(onClick = onOpenHelpSafety)
                            .padding(horizontal = UpaharDimens.Space16, vertical = UpaharDimens.Space12)
                            .testTag("profile_help_safety_row"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(UpaharDimens.Space12))
                        Text(
                            text = stringResource(R.string.profile_menu_help_safety),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Temporary DEBUG-only developer tools entry (compile-time no-op in release builds)
            if (BuildConfig.DEBUG && DebugToolsEntry.isAvailable) {
                DebugToolsProfileSection(onOpenDebugTools = onOpenDebugTools)
            }

            // 4. Sign out button
            UpaharButtonSecondary(
                text = stringResource(R.string.profile_action_sign_out),
                onClick = onSignOutClick,
                isDestructive = true,
                modifier = Modifier.testTag("sign_out_button"),
            )

            // 5. Calm Play-compliant Delete account action
            TextButton(
                onClick = onOpenDeleteAccount,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = UpaharDimens.MinTouchTarget)
                    .testTag("profile_delete_account_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(UpaharDimens.Space8))
                Text(
                    text = stringResource(R.string.profile_action_delete_account),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(modifier = Modifier.height(UpaharDimens.Space16))
        }
    }
}

@Composable
private fun PublicProfileCard(
    profile: UserProfile,
    onEditClick: () -> Unit,
) {
    val memberYear = remember(profile.createdAtEpochMillis) {
        val cal = Calendar.getInstance()
        profile.createdAtEpochMillis?.let { cal.timeInMillis = it }
        cal.get(Calendar.YEAR).toString()
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(UpaharDimens.CardBorderWidth, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(UpaharDimens.Space16)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.profile_section_public),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = onEditClick,
                    enabled = profile.isActive,
                    modifier = Modifier.testTag("edit_profile_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(UpaharDimens.Space4))
                    Text(
                        text = stringResource(R.string.profile_action_edit),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Spacer(modifier = Modifier.height(UpaharDimens.Space8))

            Row(verticalAlignment = Alignment.CenterVertically) {
                ProfileAvatar(
                    displayName = profile.displayName,
                    photoUrl = profile.photoUrl,
                )
                Spacer(modifier = Modifier.width(UpaharDimens.Space16))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(UpaharDimens.Space4))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(UpaharDimens.Space4))
                        Text(
                            text = profile.areaLabel.ifBlank {
                                stringResource(R.string.profile_area_not_set)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(UpaharDimens.Space4))
                    Text(
                        text = stringResource(
                            R.string.profile_stats_summary,
                            profile.givenCount,
                            profile.receivedCount,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.profile_member_since, memberYear),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileAvatar(
    displayName: String,
    photoUrl: String?,
) {
    val initials = remember(displayName) {
        displayName.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "U" }
    }

    if (!photoUrl.isNullOrBlank()) {
        AsyncImage(
            model = photoUrl,
            contentDescription = stringResource(R.string.profile_avatar_cd, displayName),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape),
        )
    } else {
        Surface(
            shape = CircleShape,
            color = SoftGreen,
            modifier = Modifier.size(64.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun PrivateContactCard(
    privateContact: PrivateContact?,
    isActiveUser: Boolean,
    onUpdateClick: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(UpaharDimens.CardBorderWidth, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(UpaharDimens.Space16)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.profile_section_private_contact),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                UpaharStatusChip(
                    label = stringResource(R.string.profile_badge_private),
                    tone = StatusChipTone.POSITIVE,
                    icon = Icons.Outlined.Lock,
                )
            }

            Spacer(modifier = Modifier.height(UpaharDimens.Space12))

            if (privateContact != null) {
                val methodLabel = when (privateContact.preferredMethod) {
                    ContactMethod.WHATSAPP -> stringResource(R.string.contact_method_whatsapp)
                    ContactMethod.CALL -> stringResource(R.string.contact_method_call)
                    ContactMethod.SMS -> stringResource(R.string.contact_method_sms)
                }
                val methodIcon = when (privateContact.preferredMethod) {
                    ContactMethod.WHATSAPP -> Icons.Outlined.ChatBubbleOutline
                    ContactMethod.CALL -> Icons.Outlined.Call
                    ContactMethod.SMS -> Icons.Outlined.Sms
                }

                PrivateFieldTile(
                    label = stringResource(R.string.profile_contact_method_label),
                    value = methodLabel,
                    trailingIcon = methodIcon,
                    iconTint = MaterialTheme.colorScheme.primary,
                )

                Spacer(modifier = Modifier.height(UpaharDimens.Space12))

                PrivateFieldTile(
                    label = stringResource(R.string.profile_contact_phone_label),
                    value = PhoneValidator.maskForDisplay(privateContact.phoneE164),
                    trailingIcon = Icons.Outlined.VisibilityOff,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(UpaharDimens.CardBorderWidth, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.profile_contact_not_configured),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(UpaharDimens.Space12),
                    )
                }
            }

            Spacer(modifier = Modifier.height(UpaharDimens.Space12))

            Text(
                text = stringResource(R.string.profile_contact_privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(UpaharDimens.Space16))

            UpaharButtonSecondary(
                text = if (privateContact != null) {
                    stringResource(R.string.profile_action_update_contact)
                } else {
                    stringResource(R.string.profile_action_add_contact)
                },
                onClick = onUpdateClick,
                enabled = isActiveUser,
                modifier = Modifier.testTag("update_contact_button"),
            )
        }
    }
}

@Composable
private fun PrivateFieldTile(
    label: String,
    value: String,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: androidx.compose.ui.graphics.Color,
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(UpaharDimens.CardBorderWidth, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(
                horizontal = UpaharDimens.Space16,
                vertical = UpaharDimens.Space12,
            ),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(UpaharDimens.Space2))
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
