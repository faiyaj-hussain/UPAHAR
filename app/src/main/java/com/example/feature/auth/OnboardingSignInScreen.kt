package com.example.feature.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.navigation.LegalDocType
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharCard
import com.example.ui.components.UpaharTextButton
import com.example.ui.theme.BrutalBorder
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.GiftOrangeDark
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SoftOrange
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.UpaharDimens

@Composable
fun OnboardingSignInScreen(
    uiState: OnboardingUiState,
    onContinueWithGoogleClick: () -> Unit,
    onOpenLegalDocument: (LegalDocType) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .drawWithContent {
                        drawContent()
                        val strokePx = UpaharDimens.BrutalBorderWidth.toPx()
                        drawLine(
                            color = BrutalBorder,
                            start = Offset(0f, strokePx / 2f),
                            end = Offset(size.width, strokePx / 2f),
                            strokeWidth = strokePx,
                        )
                    },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(
                            horizontal = UpaharDimens.ScreenHorizontalPadding,
                            vertical = UpaharDimens.Space16,
                        ),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = UpaharDimens.MaxContentWidth),
                    ) {
                        if (uiState.errorResType != null) {
                            val errorMessage = when (uiState.errorResType) {
                                AuthErrorType.MISSING_CONFIG -> stringResource(R.string.auth_error_missing_config)
                                AuthErrorType.GENERIC -> stringResource(R.string.auth_error_generic)
                            }
                            UpaharCard(
                                containerColor = ErrorContainerLight,
                                border = BorderStroke(
                                    UpaharDimens.BrutalBorderWidth,
                                    MaterialTheme.colorScheme.error,
                                ),
                                contentPadding = PaddingValues(UpaharDimens.Space12),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = UpaharDimens.Space12),
                            ) {
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }

                        UpaharButtonPrimary(
                            text = stringResource(R.string.action_continue_with_google),
                            onClick = onContinueWithGoogleClick,
                            isLoading = uiState.isSigningIn,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Login,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                            },
                            modifier = Modifier.testTag("continue_with_google_button"),
                        )

                        Spacer(modifier = Modifier.height(UpaharDimens.Space12))

                        Text(
                            text = stringResource(R.string.onboarding_legal_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )

                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            UpaharTextButton(
                                text = stringResource(R.string.legal_terms_title),
                                onClick = { onOpenLegalDocument(LegalDocType.TERMS) },
                                modifier = Modifier.testTag("open_terms_button"),
                            )
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            UpaharTextButton(
                                text = stringResource(R.string.legal_privacy_title),
                                onClick = { onOpenLegalDocument(LegalDocType.PRIVACY) },
                                modifier = Modifier.testTag("open_privacy_button"),
                            )
                        }
                    }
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
                .statusBarsPadding(),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = UpaharDimens.MaxContentWidth)
                    .verticalScroll(rememberScrollState())
                    .padding(
                        horizontal = UpaharDimens.ScreenHorizontalPadding,
                        vertical = UpaharDimens.Space24,
                    ),
            ) {
                Surface(
                    shape = CircleShape,
                    color = SurfaceWhite,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    border = BorderStroke(UpaharDimens.BrutalBorderWidth, BrutalBorder),
                    modifier = Modifier.size(132.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(UpaharDimens.Space16),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.upahar_official_logo),
                            contentDescription = stringResource(R.string.brand_logo_content_description),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(UpaharDimens.Space24))

                Text(
                    text = stringResource(R.string.onboarding_headline),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(UpaharDimens.Space8))

                Text(
                    text = stringResource(R.string.onboarding_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(UpaharDimens.Space24))

                Column(
                    verticalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OnboardingValueCard(
                        icon = Icons.Outlined.VolunteerActivism,
                        iconBackground = SoftGreen,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = stringResource(R.string.onboarding_value_free_title),
                        description = stringResource(R.string.onboarding_value_free_desc),
                    )

                    OnboardingValueCard(
                        icon = Icons.Outlined.LocationOn,
                        iconBackground = SoftGreen,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = stringResource(R.string.onboarding_value_local_title),
                        description = stringResource(R.string.onboarding_value_local_desc),
                    )

                    OnboardingValueCard(
                        icon = Icons.Outlined.VerifiedUser,
                        iconBackground = SoftOrange,
                        iconTint = GiftOrangeDark,
                        title = stringResource(R.string.onboarding_value_consent_title),
                        description = stringResource(R.string.onboarding_value_consent_desc),
                    )
                }

                Spacer(modifier = Modifier.height(UpaharDimens.Space16))
            }
        }
    }
}

@Composable
private fun OnboardingValueCard(
    icon: ImageVector,
    iconBackground: Color,
    iconTint: Color,
    title: String,
    description: String,
) {
    UpaharCard(
        contentPadding = PaddingValues(UpaharDimens.CardPadding),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Surface(
                shape = CircleShape,
                color = iconBackground,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(UpaharDimens.Space16))
            Column(
                verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space2),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
