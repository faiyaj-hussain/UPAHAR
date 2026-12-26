package com.example.feature.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.NotificationPreferences
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.NotificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NotificationSettingsUiState(
    val isLoading: Boolean = true,
    val preferences: NotificationPreferences = NotificationPreferences(),
    val isSaving: Boolean = false,
)

sealed interface NotificationSettingsEvent {
    data object Saved : NotificationSettingsEvent
    data class Error(val message: String) : NotificationSettingsEvent
}

@HiltViewModel
class NotificationSettingsViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val notificationRepository: NotificationRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotificationSettingsUiState())
    val uiState: StateFlow<NotificationSettingsUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<NotificationSettingsEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<NotificationSettingsEvent> = _events.asSharedFlow()

    init {
        val uid = authRepository.currentUser?.uid.orEmpty()
        if (uid.isBlank()) {
            _uiState.update { it.copy(isLoading = false) }
        } else {
            viewModelScope.launch {
                notificationRepository.observeNotificationPreferences(uid).collect { prefs ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            preferences = prefs,
                        )
                    }
                }
            }
        }
    }

    fun onToggleNewGiftRequests(enabled: Boolean) {
        val current = _uiState.value.preferences
        savePreferences(
            newGiftRequestsEnabled = enabled,
            contactConsentUpdatesEnabled = current.contactConsentUpdatesEnabled,
        )
    }

    fun onToggleContactConsentUpdates(enabled: Boolean) {
        val current = _uiState.value.preferences
        savePreferences(
            newGiftRequestsEnabled = current.newGiftRequestsEnabled,
            contactConsentUpdatesEnabled = enabled,
        )
    }

    fun syncDeviceTokenAfterPermissionGranted() {
        viewModelScope.launch {
            notificationRepository.syncCurrentDeviceToken()
        }
    }

    private fun savePreferences(
        newGiftRequestsEnabled: Boolean,
        contactConsentUpdatesEnabled: Boolean,
    ) {
        val uid = authRepository.currentUser?.uid ?: return
        val previous = _uiState.value.preferences
        val optimistic = previous.copy(
            newGiftRequestsEnabled = newGiftRequestsEnabled,
            contactConsentUpdatesEnabled = contactConsentUpdatesEnabled,
        )
        _uiState.update { it.copy(preferences = optimistic, isSaving = true) }

        viewModelScope.launch {
            notificationRepository.updateNotificationPreferences(
                uid = uid,
                newGiftRequestsEnabled = newGiftRequestsEnabled,
                contactConsentUpdatesEnabled = contactConsentUpdatesEnabled,
            ).fold(
                onSuccess = {
                    _uiState.update { it.copy(isSaving = false) }
                    _events.tryEmit(NotificationSettingsEvent.Saved)
                },
                onFailure = { error ->
                    _uiState.update { it.copy(preferences = previous, isSaving = false) }
                    _events.tryEmit(
                        NotificationSettingsEvent.Error(
                            error.localizedMessage ?: "Unable to update notification settings.",
                        )
                    )
                },
            )
        }
    }
}
