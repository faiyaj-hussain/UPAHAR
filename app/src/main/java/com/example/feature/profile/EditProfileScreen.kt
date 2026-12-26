package com.example.feature.profile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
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
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharTextField
import com.example.ui.theme.UpaharDimens

@OptIn(ExperimentalMaterial3Api::class)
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
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Box {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = stringResource(R.string.edit_profile_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onNavigateBack,
                                modifier = Modifier.testTag("edit_profile_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.action_back),
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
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
                .imePadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = UpaharDimens.MaxContentWidth)
                    .verticalScroll(rememberScrollState())
                    .padding(UpaharDimens.ScreenHorizontalPadding),
            ) {
                if (formState.submissionError != null) {
                    val errorMsg = stringResource(formState.submissionError.toStringRes())
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = UpaharDimens.Space16),
                    ) {
                        Text(
                            text = errorMsg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(UpaharDimens.Space12),
                        )
                    }
                }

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

                Spacer(modifier = Modifier.height(UpaharDimens.Space16))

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

                Spacer(modifier = Modifier.height(UpaharDimens.Space24))

                UpaharButtonPrimary(
                    text = stringResource(R.string.action_save),
                    onClick = { onSave(displayName, areaLabel) },
                    isLoading = formState.isSubmitting,
                    modifier = Modifier.testTag("save_profile_button"),
                )
            }
        }
    }
}
