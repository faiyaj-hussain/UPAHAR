package com.example.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.ContactIntentLauncher
import com.example.core.EnvironmentConfig
import com.example.navigation.LegalDocType
import com.example.ui.components.UpaharButtonSecondary
import com.example.ui.components.UpaharCard
import com.example.ui.components.UpaharTopBar
import com.example.ui.theme.UpaharDimens

@Composable
fun LegalDocumentScreen(
    type: LegalDocType,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val title = when (type) {
        LegalDocType.TERMS -> stringResource(R.string.legal_terms_title)
        LegalDocType.PRIVACY -> stringResource(R.string.legal_privacy_title)
    }
    val body = when (type) {
        LegalDocType.TERMS -> stringResource(R.string.legal_terms_body)
        LegalDocType.PRIVACY -> stringResource(R.string.legal_privacy_body)
    }
    val webUrl = when (type) {
        LegalDocType.TERMS -> EnvironmentConfig.termsOfServiceUrl
        LegalDocType.PRIVACY -> EnvironmentConfig.privacyPolicyUrl
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            UpaharTopBar(
                title = title,
                onNavigateBack = onNavigateBack,
                backTestTag = "legal_back_button",
            )
        },
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(
                    horizontal = UpaharDimens.ScreenHorizontalPadding,
                    vertical = UpaharDimens.Space16,
                ),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(UpaharDimens.SectionSpacing),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = UpaharDimens.MaxContentWidth),
            ) {
                UpaharCard(
                    contentPadding = PaddingValues(UpaharDimens.CardPaddingLarge),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(bottom = UpaharDimens.Space12),
                    )
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (webUrl != null) {
                    UpaharButtonSecondary(
                        text = stringResource(R.string.legal_open_web_button),
                        onClick = { ContactIntentLauncher.openWebUrl(context, webUrl) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        modifier = Modifier.testTag("legal_open_web_button"),
                    )
                }
            }
        }
    }
}
