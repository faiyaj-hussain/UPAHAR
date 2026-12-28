package com.example.feature.safety

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UserFacingError
import com.example.core.mapThrowableToUserError
import com.example.domain.model.BlockedUser
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.AuthSessionState
import com.example.domain.repository.SafetyRepository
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface BlockedUsersUiState {
    data object Loading : BlockedUsersUiState
    data class Loaded(val blockedUsers: List<BlockedUser>) : BlockedUsersUiState
    data class Error(val error: UserFacingError) : BlockedUsersUiState
}

data class BlockedUsersActionState(
    val busyUid: String? = null,
    val actionError: UserFacingError? = null,
)

sealed interface BlockedUsersEvent {
    data class UserUnblocked(val displayName: String) : BlockedUsersEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BlockedUsersViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val safetyRepository: SafetyRepository,
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)

    private val _actionState = MutableStateFlow(BlockedUsersActionState())
    val actionState: StateFlow<BlockedUsersActionState> = _actionState.asStateFlow()

    private val _events = MutableSharedFlow<BlockedUsersEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<BlockedUsersEvent> = _events.asSharedFlow()

    val uiState: StateFlow<BlockedUsersUiState> = combine(
        authRepository.authState,
        retryTrigger,
    ) { session, _ ->
        (session as? AuthSessionState.Authenticated)?.user?.uid
    }.flatMapLatest { uid ->
        if (uid == null) {
            flowOf(BlockedUsersUiState.Loading)
        } else {
            safetyRepository.observeBlockedUsers(uid)
                .map<List<BlockedUser>, BlockedUsersUiState> { BlockedUsersUiState.Loaded(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(BlockedUsersUiState.Error(mapThrowableToUserError(firestoreError ?: error)))
                }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = BlockedUsersUiState.Loading,
    )

    fun retry() {
        retryTrigger.update { it + 1 }
    }

    fun clearError() {
        _actionState.update { it.copy(actionError = null) }
    }

    fun unblockUser(user: BlockedUser) {
        if (_actionState.value.busyUid != null) return
        viewModelScope.launch {
            _actionState.update { it.copy(busyUid = user.blockedUid, actionError = null) }
            safetyRepository.unblockUser(user.blockedUid).fold(
                onSuccess = {
                    _actionState.update { it.copy(busyUid = null) }
                    _events.tryEmit(BlockedUsersEvent.UserUnblocked(user.blockedDisplayName))
                },
                onFailure = { error ->
                    _actionState.update {
                        it.copy(
                            busyUid = null,
                            actionError = mapThrowableToUserError(error),
                        )
                    }
                },
            )
        }
    }
}
