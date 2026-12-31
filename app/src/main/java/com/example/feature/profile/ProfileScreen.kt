package com.example.feature.profile

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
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
import com.example.ui.components.UpaharCard
import com.example.ui.components.UpaharConfirmDialog
import com.example.ui.components.UpaharStatusBarAppearance
import com.example.ui.components.UpaharStatusChip
import com.example.ui.components.UpaharTextButton
import com.example.ui.components.rememberAnimationsEnabled
import com.example.ui.components.upaharBrutalShadow
import com.example.ui.components.upaharStateContentTransform
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrutalBorder
import com.example.ui.theme.CardShape
import com.example.ui.theme.DisabledBorder
import com.example.ui.theme.DisabledContent
import com.example.ui.theme.DisabledSurface
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.Ink
import com.example.ui.theme.PillShape
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SurfaceAlt
import com.example.ui.theme.SurfaceWhite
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

    UpaharStatusBarAppearance(lightIcons = true)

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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ProfileCompactGreenHeader(
            profile = (uiState as? ProfileUiState.Loaded)?.profile,
            onEditPublicProfile = onEditPublicProfile,
        )

        val animationsEnabled = rememberAnimationsEnabled()
        AnimatedContent(
            targetState = uiState,
            transitionSpec = { upaharStateContentTransform(animationsEnabled) },
            contentKey = { state ->
                when (state) {
                    ProfileUiState.Loading -> "loading"
                    is ProfileUiState.Error -> "error"
                    is ProfileUiState.Loaded -> "loaded"
                }
            },
            label = "profileStateTransition",
            modifier = Modifier.weight(1f),
        ) { state ->
            when (state) {
                ProfileUiState.Loading -> {
                    LoadingState()
                }
                is ProfileUiState.Error -> {
                    ErrorState(
                        message = stringResource(state.error.toStringRes()),
                        onRetry = onRetry,
                    )
                }
                is ProfileUiState.Loaded -> {
                    ProfileLoadedContent(
                        profile = state.profile,
                        privateContact = state.privateContact,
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileCompactGreenHeader(
    profile: UserProfile?,
    onEditPublicProfile: () -> Unit,
) {
    val memberYear = remember(profile?.createdAtEpochMillis) {
        profile?.let {
            val cal = Calendar.getInstance()
            it.createdAtEpochMillis?.let { ts -> cal.timeInMillis = ts }
            cal.get(Calendar.YEAR).toString()
        }
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxWidth()
            .background(BrandGreen)
            .drawWithContent {
                drawContent()
                val strokePx = UpaharDimens.BrutalBorderWidth.toPx()
                drawLine(
                    color = BrutalBorder,
                    start = Offset(0f, size.height - strokePx / 2f),
                    end = Offset(size.width, size.height - strokePx / 2f),
                    strokeWidth = strokePx,
                )
            }
            .statusBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = UpaharDimens.MaxContentWidth)
                .padding(
                    start = UpaharDimens.ScreenHorizontalPadding,
                    end = UpaharDimens.ScreenHorizontalPadding,
                    top = UpaharDimens.Space16,
                    bottom = UpaharDimens.Space20,
                ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.profile_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = SurfaceWhite,
                )
                if (profile != null) {
                    val editInteractionSource = remember { MutableInteractionSource() }
                    val editEnabled = profile.isActive
                    val editContentColor = if (editEnabled) Ink else DisabledContent
                    Surface(
                        onClick = onEditPublicProfile,
                        enabled = editEnabled,
                        interactionSource = editInteractionSource,
                        shape = PillShape,
                        color = if (editEnabled) SurfaceWhite else DisabledSurface,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        border = BorderStroke(
                            UpaharDimens.BrutalBorderWidth,
                            if (editEnabled) BrutalBorder else DisabledBorder,
                        ),
                        modifier = Modifier
                            .upaharBrutalShadow(
                                shape = PillShape,
                                shadowOffset = UpaharDimens.BrutalShadowOffsetSmall,
                                enabled = editEnabled,
                                interactionSource = editInteractionSource,
                            )
                            .defaultMinSize(minHeight = UpaharDimens.MinTouchTarget)
                            .testTag("edit_profile_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space4),
                            modifier = Modifier.padding(
                                horizontal = UpaharDimens.Space16,
                                vertical = UpaharDimens.Space8,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = null,
                                tint = editContentColor,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.profile_action_edit),
                                style = MaterialTheme.typography.labelLarge,
                                color = editContentColor,
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = PillShape,
                        color = SurfaceWhite,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        border = BorderStroke(UpaharDimens.BrutalBorderWidth, BrutalBorder),
                    ) {
                        Text(
                            text = stringResource(R.string.profile_badge_public_private),
                            style = MaterialTheme.typography.labelSmall,
                            color = Ink,
                            modifier = Modifier.padding(
                                horizontal = UpaharDimens.Space12,
                                vertical = UpaharDimens.Space4,
                            ),
                        )
                    }
                }
            }

            if (profile != null) {
                Spacer(modifier = Modifier.height(UpaharDimens.Space16))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ProfileAvatar(
                        displayName = profile.displayName,
                        photoUrl = profile.photoUrl,
                    )
                    Spacer(modifier = Modifier.width(UpaharDimens.Space16))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space4),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = profile.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            color = SurfaceWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space4),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = SurfaceWhite.copy(alpha = 0.86f),
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = profile.areaLabel.ifBlank {
                                    stringResource(R.string.profile_area_not_set)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = SurfaceWhite.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space4),
                            itemVerticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = UpaharDimens.Space4),
                        ) {
                            Surface(
                                shape = PillShape,
                                color = SurfaceWhite,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                border = BorderStroke(UpaharDimens.BrutalBorderWidth, BrutalBorder),
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.profile_stats_summary,
                                        profile.givenCount,
                                        profile.receivedCount,
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Ink,
                                    modifier = Modifier.padding(
                                        horizontal = UpaharDimens.Space12,
                                        vertical = UpaharDimens.Space4,
                                    ),
                                )
                            }
                            if (memberYear != null) {
                                Text(
                                    text = stringResource(R.string.profile_member_since, memberYear),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SurfaceWhite.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileLoadedContent(
    profile: UserProfile,
    privateContact: PrivateContact?,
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
                    vertical = UpaharDimens.Space20,
                ),
        ) {
            if (profile.status == AccountStatus.SUSPENDED) {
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
                        text = stringResource(R.string.profile_status_suspended_banner),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }

            // 1. Private Contact Settings Card (isolated collection)
            PrivateContactCard(
                privateContact = privateContact,
                isActiveUser = profile.isActive,
                onUpdateClick = onUpdatePrivateContact,
            )

            // 2. Grouped account & safety menu rows
            UpaharCard(
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ProfileMenuRow(
                    icon = Icons.Outlined.Notifications,
                    title = stringResource(R.string.notifications_settings_title),
                    subtitle = stringResource(R.string.notifications_settings_subtitle),
                    onClick = onOpenNotifications,
                    modifier = Modifier.testTag("profile_notifications_row"),
                )
                HorizontalDivider(
                    thickness = 1.5.dp,
                    color = BrutalBorder.copy(alpha = 0.20f),
                    modifier = Modifier.padding(horizontal = UpaharDimens.Space16),
                )
                ProfileMenuRow(
                    icon = Icons.Outlined.Block,
                    title = stringResource(R.string.profile_menu_blocked_neighbors),
                    subtitle = stringResource(R.string.profile_menu_blocked_neighbors_subtitle),
                    onClick = onOpenBlockedUsers,
                    modifier = Modifier.testTag("profile_blocked_users_row"),
                )
                HorizontalDivider(
                    thickness = 1.5.dp,
                    color = BrutalBorder.copy(alpha = 0.20f),
                    modifier = Modifier.padding(horizontal = UpaharDimens.Space16),
                )
                ProfileMenuRow(
                    icon = Icons.Outlined.Shield,
                    title = stringResource(R.string.profile_menu_help_safety),
                    subtitle = null,
                    onClick = onOpenHelpSafety,
                    modifier = Modifier.testTag("profile_help_safety_row"),
                )
            }

            // Temporary DEBUG-only developer tools entry (compile-time no-op in release builds)
            if (BuildConfig.DEBUG && DebugToolsEntry.isAvailable) {
                DebugToolsProfileSection(onOpenDebugTools = onOpenDebugTools)
            }

            // 3. Separated account exit & destructive actions
            Spacer(modifier = Modifier.height(UpaharDimens.Space8))

            UpaharButtonSecondary(
                text = stringResource(R.string.profile_action_sign_out),
                onClick = onSignOutClick,
                isDestructive = true,
                modifier = Modifier.testTag("sign_out_button"),
            )

            UpaharTextButton(
                text = stringResource(R.string.profile_action_delete_account),
                onClick = onOpenDeleteAccount,
                isDestructive = true,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_delete_account_button"),
            )

            Spacer(modifier = Modifier.height(UpaharDimens.Space12))
        }
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .clickable(onClick = onClick)
            .padding(
                horizontal = UpaharDimens.Space16,
                vertical = UpaharDimens.Space12,
            ),
    ) {
        Surface(
            shape = CircleShape,
            color = SoftGreen,
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(UpaharDimens.Space12))
        Column(
            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space2),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = Ink,
        )
    }
}

@Composable
private fun ProfileAvatar(
    displayName: String,
    photoUrl: String?,
) {
    val context = LocalContext.current
    val initials = remember(displayName) {
        displayName.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "U" }
    }

    Surface(
        shape = CircleShape,
        color = SoftGreen,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(UpaharDimens.BrutalBorderWidth, BrutalBorder),
        modifier = Modifier.size(64.dp),
    ) {
        if (!photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(photoUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = stringResource(R.string.profile_avatar_cd, displayName),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
            )
        } else {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleLarge,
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
    UpaharCard(
        contentPadding = PaddingValues(UpaharDimens.CardPaddingLarge),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.profile_section_private_contact),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(UpaharDimens.Space8))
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
                shape = CardShape,
                color = SurfaceAlt,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.profile_contact_not_configured),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(UpaharDimens.Space16),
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

@Composable
private fun PrivateFieldTile(
    label: String,
    value: String,
    trailingIcon: ImageVector,
    iconTint: Color,
) {
    Surface(
        shape = CardShape,
        color = SurfaceAlt,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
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
