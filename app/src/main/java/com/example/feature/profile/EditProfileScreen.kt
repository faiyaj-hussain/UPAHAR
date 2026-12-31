package com.example.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.example.R
import com.example.core.toStringRes
import com.example.domain.model.UserProfile
import com.example.ui.components.UpaharBottomActionBar
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharCard
import com.example.ui.components.UpaharTextField
import com.example.ui.components.UpaharTopBar
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.UpaharDimens

@Composable
fun EditProfileScreen(
    profile: UserProfile?,
    formState: ProfileFormState,
    onSave: (displayName: String, areaLabel: String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var displayName by rememberSaveable { mutableStateOf(profile?.displayName.orEmpty()) }
    var areaLabel by rememberSaveable { mutableStateOf(profile?.areaLabel.orEmpty()) }
    var initializedFromProfile by rememberSaveable { mutableStateOf(profile != null) }

    LaunchedEffect(profile) {
        if (!initializedFromProfile && profile != null) {
            displayName = profile.displayName
            areaLabel = profile.areaLabel
            initializedFromProfile = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            UpaharTopBar(
                title = stringResource(R.string.edit_profile_title),
                onNavigateBack = onNavigateBack,
                backTestTag = "edit_profile_back_button",
            )
        },
        bottomBar = {
            UpaharBottomActionBar {
                UpaharButtonPrimary(
                    text = stringResource(R.string.action_save),
                    onClick = { onSave(displayName, areaLabel) },
                    isLoading = formState.isSubmitting,
                    modifier = Modifier.testTag("save_profile_button"),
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
                    Column(
                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space20),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        UpaharTextField(
                            label = stringResource(R.string.edit_profile_name_label),
                            value = displayName,
                            onValueChange = { displayName = it },
                            placeholder = stringResource(R.string.edit_profile_name_hint),
                            errorText = if (formState.displayNameError) {
                                stringResource(R.string.edit_profile_name_error)
                            } else null,
                            enabled = !formState.isSubmitting,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Next,
                            ),
                            modifier = Modifier.testTag("display_name_input"),
                        )

                        UpaharTextField(
                            label = stringResource(R.string.edit_profile_area_label),
                            value = areaLabel,
                            onValueChange = { areaLabel = it },
                            placeholder = stringResource(R.string.edit_profile_area_hint),
                            supportingText = stringResource(R.string.edit_profile_area_privacy_helper),
                            errorText = if (formState.areaLabelError) {
                                stringResource(R.string.edit_profile_area_error)
                            } else null,
                            enabled = !formState.isSubmitting,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Done,
                            ),
                            modifier = Modifier.testTag("area_label_input"),
                        )
                    }
                }
            }
        }
    }
}
