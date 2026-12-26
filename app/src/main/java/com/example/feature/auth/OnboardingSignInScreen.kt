package com.example.feature.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.ui.theme.GiftOrange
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
        containerColor = SurfaceWhite,
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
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
                Image(
                    painter = painterResource(id = R.drawable.upahar_official_logo),
                    contentDescription = stringResource(R.string.brand_logo_content_description),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .widthIn(max = 190.dp)
                        .height(180.dp),
                )

                Spacer(modifier = Modifier.height(UpaharDimens.Space20))

                Text(
                    text = stringResource(R.string.onboarding_headline),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface,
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

                OnboardingValueCard(
                    icon = Icons.Outlined.VolunteerActivism,
                    iconBackground = SoftGreen,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = stringResource(R.string.onboarding_value_free_title),
                    description = stringResource(R.string.onboarding_value_free_desc),
                )

                Spacer(modifier = Modifier.height(UpaharDimens.Space12))

                OnboardingValueCard(
                    icon = Icons.Outlined.LocationOn,
                    iconBackground = SoftGreen,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = stringResource(R.string.onboarding_value_local_title),
                    description = stringResource(R.string.onboarding_value_local_desc),
                )

                Spacer(modifier = Modifier.height(UpaharDimens.Space12))

                OnboardingValueCard(
                    icon = Icons.Outlined.VerifiedUser,
                    iconBackground = SoftOrange,
                    iconTint = GiftOrange,
                    title = stringResource(R.string.onboarding_value_consent_title),
                    description = stringResource(R.string.onboarding_value_consent_desc),
                )

                Spacer(modifier = Modifier.height(UpaharDimens.Space24))

                if (uiState.errorResType != null) {
                    val errorMessage = when (uiState.errorResType) {
                        AuthErrorType.MISSING_CONFIG -> stringResource(R.string.auth_error_missing_config)
                        AuthErrorType.GENERIC -> stringResource(R.string.auth_error_generic)
                    }
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = UpaharDimens.Space16),
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(UpaharDimens.Space12),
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
                    TextButton(
                        onClick = { onOpenLegalDocument(LegalDocType.TERMS) },
                        modifier = Modifier.testTag("open_terms_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.legal_terms_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = { onOpenLegalDocument(LegalDocType.PRIVACY) },
                        modifier = Modifier.testTag("open_privacy_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.legal_privacy_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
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
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(UpaharDimens.CardBorderWidth, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(UpaharDimens.Space16),
        ) {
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
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(UpaharDimens.Space2))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
