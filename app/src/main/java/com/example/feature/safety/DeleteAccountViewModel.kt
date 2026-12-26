package com.example.feature.safety

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UserFacingError
import com.example.core.mapThrowableToUserError
import com.example.domain.model.SafetyRules
import com.example.domain.repository.SafetyRepository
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

data class DeleteAccountUiState(
    val confirmationText: String = "",
    val isDeleting: Boolean = false,
    val error: UserFacingError? = null,
) {
    val canSubmit: Boolean
        get() = SafetyRules.isDeleteConfirmationValid(confirmationText) && !isDeleting
}

sealed interface DeleteAccountEvent {
    data object AccountDeleted : DeleteAccountEvent
}

@HiltViewModel
class DeleteAccountViewModel @Inject constructor(
    private val safetyRepository: SafetyRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DeleteAccountUiState())
    val uiState: StateFlow<DeleteAccountUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<DeleteAccountEvent>(extraBufferCapacity = 2)
    val events: SharedFlow<DeleteAccountEvent> = _events.asSharedFlow()

    fun onConfirmationTextChanged(value: String) {
        _uiState.update { it.copy(confirmationText = value, error = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    fun confirmDeleteAccount() {
        val current = _uiState.value
        if (!current.canSubmit) return
        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true, error = null) }
            safetyRepository.deleteMyAccount(current.confirmationText).fold(
                onSuccess = {
                    _uiState.update { it.copy(isDeleting = false) }
                    _events.tryEmit(DeleteAccountEvent.AccountDeleted)
                },
                onFailure = { throwable ->
                    _uiState.update {
                        it.copy(
                            isDeleting = false,
                            error = mapThrowableToUserError(throwable),
                        )
                    }
                },
            )
        }
    }
}
