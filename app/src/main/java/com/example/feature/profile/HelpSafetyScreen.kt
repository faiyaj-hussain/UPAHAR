package com.example.feature.profile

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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.navigation.LegalDocType
import com.example.ui.components.UpaharCard
import com.example.ui.components.UpaharTopBar
import com.example.ui.theme.BrutalBorder
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.GiftOrangeDark
import com.example.ui.theme.Ink
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SoftOrange
import com.example.ui.theme.UpaharDimens

@Composable
fun HelpSafetyScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenBlockedUsers: () -> Unit = {},
    onOpenDeleteAccount: () -> Unit = {},
    onOpenLegalDocument: (LegalDocType) -> Unit = {},
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            UpaharTopBar(
                title = stringResource(R.string.help_safety_title),
                onNavigateBack = onNavigateBack,
                backTestTag = "help_safety_back_button",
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
                SafetyInfoCard(
                    icon = Icons.Outlined.VolunteerActivism,
                    iconBackground = SoftGreen,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = stringResource(R.string.help_free_title),
                    body = stringResource(R.string.help_free_body),
                )

                SafetyInfoCard(
                    icon = Icons.Outlined.Lock,
                    iconBackground = SoftGreen,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = stringResource(R.string.help_privacy_title),
                    body = stringResource(R.string.help_privacy_body),
                )

                UpaharCard(
                    contentPadding = PaddingValues(UpaharDimens.CardPaddingLarge),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = SoftOrange,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Shield,
                                    contentDescription = null,
                                    tint = GiftOrangeDark,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(UpaharDimens.Space12))
                        Text(
                            text = stringResource(R.string.help_handoff_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.height(UpaharDimens.Space12))
                    SafetyChecklistRow(stringResource(R.string.help_handoff_tip_1))
                    Spacer(modifier = Modifier.height(UpaharDimens.Space12))
                    SafetyChecklistRow(stringResource(R.string.help_handoff_tip_2))
                }

                UpaharCard(
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.help_safety_tools_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(
                            start = UpaharDimens.CardPaddingLarge,
                            end = UpaharDimens.CardPaddingLarge,
                            top = UpaharDimens.Space16,
                            bottom = UpaharDimens.Space8,
                        ),
                    )
                    HelpMenuRow(
                        icon = Icons.Outlined.Block,
                        iconBackground = SoftGreen,
                        iconTint = MaterialTheme.colorScheme.primary,
                        text = stringResource(R.string.help_safety_blocked_row),
                        textColor = MaterialTheme.colorScheme.onSurface,
                        chevronTint = Ink,
                        onClick = onOpenBlockedUsers,
                        modifier = Modifier.testTag("help_safety_blocked_users_row"),
                    )
                    HorizontalDivider(
                        thickness = 1.5.dp,
                        color = BrutalBorder.copy(alpha = 0.20f),
                        modifier = Modifier.padding(horizontal = UpaharDimens.Space16),
                    )
                    HelpMenuRow(
                        icon = Icons.Outlined.DeleteOutline,
                        iconBackground = ErrorContainerLight,
                        iconTint = MaterialTheme.colorScheme.error,
                        text = stringResource(R.string.help_safety_delete_row),
                        textColor = MaterialTheme.colorScheme.error,
                        chevronTint = MaterialTheme.colorScheme.error,
                        onClick = onOpenDeleteAccount,
                        modifier = Modifier.testTag("help_safety_delete_account_row"),
                    )
                }

                UpaharCard(
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.help_safety_legal_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(
                            start = UpaharDimens.CardPaddingLarge,
                            end = UpaharDimens.CardPaddingLarge,
                            top = UpaharDimens.Space16,
                            bottom = UpaharDimens.Space8,
                        ),
                    )
                    HelpMenuRow(
                        icon = Icons.Outlined.Policy,
                        iconBackground = SoftGreen,
                        iconTint = MaterialTheme.colorScheme.primary,
                        text = stringResource(R.string.help_safety_privacy_row),
                        textColor = MaterialTheme.colorScheme.onSurface,
                        chevronTint = Ink,
                        onClick = { onOpenLegalDocument(LegalDocType.PRIVACY) },
                        modifier = Modifier.testTag("help_safety_privacy_row"),
                    )
                    HorizontalDivider(
                        thickness = 1.5.dp,
                        color = BrutalBorder.copy(alpha = 0.20f),
                        modifier = Modifier.padding(horizontal = UpaharDimens.Space16),
                    )
                    HelpMenuRow(
                        icon = Icons.Outlined.Description,
                        iconBackground = SoftGreen,
                        iconTint = MaterialTheme.colorScheme.primary,
                        text = stringResource(R.string.help_safety_terms_row),
                        textColor = MaterialTheme.colorScheme.onSurface,
                        chevronTint = Ink,
                        onClick = { onOpenLegalDocument(LegalDocType.TERMS) },
                        modifier = Modifier.testTag("help_safety_terms_row"),
                    )
                }
            }
        }
    }
}

@Composable
private fun SafetyInfoCard(
    icon: ImageVector,
    iconBackground: Color,
    iconTint: Color,
    title: String,
    body: String,
) {
    UpaharCard(
        contentPadding = PaddingValues(UpaharDimens.CardPaddingLarge),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape,
                color = iconBackground,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(UpaharDimens.Space12))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(modifier = Modifier.height(UpaharDimens.Space12))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SafetyChecklistRow(text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Surface(
            shape = CircleShape,
            color = SoftGreen,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(22.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(UpaharDimens.Space12))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun HelpMenuRow(
    icon: ImageVector,
    iconBackground: Color,
    iconTint: Color,
    text: String,
    textColor: Color,
    chevronTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(onClick = onClick)
            .padding(
                horizontal = UpaharDimens.Space16,
                vertical = UpaharDimens.Space12,
            ),
    ) {
        Surface(
            shape = CircleShape,
            color = iconBackground,
            modifier = Modifier.size(36.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(UpaharDimens.Space12))
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = textColor,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = chevronTint,
        )
    }
}
