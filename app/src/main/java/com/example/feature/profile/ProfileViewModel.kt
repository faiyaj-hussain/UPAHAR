package com.example.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppConfig
import com.example.core.PhoneValidator
import com.example.core.UserFacingError
import com.example.core.mapThrowableToUserError
import com.example.domain.model.ContactMethod
import com.example.domain.model.PrivateContact
import com.example.domain.model.UserProfile
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.AuthSessionState
import com.example.domain.repository.ProfileRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ProfileUiState {
    data object Loading : ProfileUiState
    data class Loaded(
        val profile: UserProfile,
        val privateContact: PrivateContact?,
    ) : ProfileUiState
    data class Error(val error: UserFacingError) : ProfileUiState
}

data class ProfileFormState(
    val isSubmitting: Boolean = false,
    val displayNameError: Boolean = false,
    val areaLabelError: Boolean = false,
    val phoneError: Boolean = false,
    val submissionError: UserFacingError? = null,
)

sealed interface ProfileEvent {
    data object PublicProfileSaved : ProfileEvent
    data object PrivateContactSaved : ProfileEvent
    data object PrivateContactRemoved : ProfileEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
) : ViewModel() {

    private val currentUid: String?
        get() = authRepository.currentUser?.uid

    private val _formState = MutableStateFlow(ProfileFormState())
    val formState: StateFlow<ProfileFormState> = _formState.asStateFlow()

    private val _events = MutableSharedFlow<ProfileEvent>()
    val events: SharedFlow<ProfileEvent> = _events.asSharedFlow()

    private val retryTrigger = MutableStateFlow(0)

    val uiState: StateFlow<ProfileUiState> = combine(
        authRepository.authState,
        retryTrigger,
    ) { session, _ -> session }
        .flatMapLatest { session ->
            when (session) {
                is AuthSessionState.Authenticated -> {
                    val uid = session.user.uid
                    combine(
                        profileRepository.observePublicProfile(uid),
                        profileRepository.observePrivateContact(uid),
                    ) { profile, privateContact ->
                        if (profile == null) {
                            ProfileUiState.Loading
                        } else {
                            ProfileUiState.Loaded(
                                profile = profile,
                                privateContact = privateContact,
                            )
                        }
                    }.catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(ProfileUiState.Error(mapThrowableToUserError(firestoreError ?: error)))
                    }
                }
                AuthSessionState.Loading,
                AuthSessionState.Unauthenticated,
                -> flowOf(ProfileUiState.Loading)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = ProfileUiState.Loading,
        )

    init {
        viewModelScope.launch {
            authRepository.authState
                .distinctUntilChangedBy { session ->
                    (session as? AuthSessionState.Authenticated)?.user?.uid
                }
                .collect { session ->
                    if (session is AuthSessionState.Authenticated) {
                        profileRepository.ensureUserProfileExists(
                            uid = session.user.uid,
                            defaultDisplayName = session.user.displayName.orEmpty(),
                            defaultPhotoUrl = session.user.photoUrl,
                        )
                    } else {
                        _formState.value = ProfileFormState()
                    }
                }
        }
    }

    fun retryLoad() {
        ensureProfileInitialized()
        retryTrigger.update { it + 1 }
    }

    private fun ensureProfileInitialized() {
        val user = authRepository.currentUser ?: return
        viewModelScope.launch {
            profileRepository.ensureUserProfileExists(
                uid = user.uid,
                defaultDisplayName = user.displayName.orEmpty(),
                defaultPhotoUrl = user.photoUrl,
            )
        }
    }

    fun clearFormErrors() {
        _formState.value = ProfileFormState()
    }

    fun savePublicProfile(displayName: String, areaLabel: String) {
        val uid = currentUid ?: return
        val trimmedName = displayName.trim()
        val trimmedArea = areaLabel.trim()

        val nameInvalid = trimmedName.length !in AppConfig.DISPLAY_NAME_MIN_LENGTH..AppConfig.DISPLAY_NAME_MAX_LENGTH
        val areaInvalid = trimmedArea.length > AppConfig.AREA_LABEL_MAX_LENGTH

        if (nameInvalid || areaInvalid) {
            _formState.update {
                it.copy(
                    displayNameError = nameInvalid,
                    areaLabelError = areaInvalid,
                    submissionError = null,
                )
            }
            return
        }

        if (_formState.value.isSubmitting) return
        _formState.update {
            it.copy(
                isSubmitting = true,
                displayNameError = false,
                areaLabelError = false,
                submissionError = null,
            )
        }

        viewModelScope.launch {
            val result = profileRepository.updatePublicProfile(
                uid = uid,
                displayName = trimmedName,
                areaLabel = trimmedArea,
            )
            result.fold(
                onSuccess = {
                    _formState.value = ProfileFormState()
                    _events.emit(ProfileEvent.PublicProfileSaved)
                },
                onFailure = { error ->
                    _formState.update {
                        it.copy(
                            isSubmitting = false,
                            submissionError = mapThrowableToUserError(error),
                        )
                    }
                },
            )
        }
    }

    fun savePrivateContact(rawPhone: String, preferredMethod: ContactMethod) {
        val uid = currentUid ?: return
        val validation = PhoneValidator.normalizeAndValidate(rawPhone)
        if (validation !is PhoneValidator.ValidationResult.Valid) {
            _formState.update {
                it.copy(phoneError = true, submissionError = null)
            }
            return
        }

        if (_formState.value.isSubmitting) return
        _formState.update {
            it.copy(isSubmitting = true, phoneError = false, submissionError = null)
        }

        viewModelScope.launch {
            val result = profileRepository.savePrivateContact(
                uid = uid,
                phoneE164 = validation.e164,
                preferredMethod = preferredMethod,
            )
            result.fold(
                onSuccess = {
                    _formState.value = ProfileFormState()
                    _events.emit(ProfileEvent.PrivateContactSaved)
                },
                onFailure = { error ->
                    _formState.update {
                        it.copy(
                            isSubmitting = false,
                            submissionError = mapThrowableToUserError(error),
                        )
                    }
                },
            )
        }
    }

    fun removePrivateContact() {
        val uid = currentUid ?: return
        if (_formState.value.isSubmitting) return
        _formState.update { it.copy(isSubmitting = true, submissionError = null) }

        viewModelScope.launch {
            val result = profileRepository.removePrivateContact(uid)
            result.fold(
                onSuccess = {
                    _formState.value = ProfileFormState()
                    _events.emit(ProfileEvent.PrivateContactRemoved)
                },
                onFailure = { error ->
                    _formState.update {
                        it.copy(
                            isSubmitting = false,
                            submissionError = mapThrowableToUserError(error),
                        )
                    }
                },
            )
        }
    }
}
