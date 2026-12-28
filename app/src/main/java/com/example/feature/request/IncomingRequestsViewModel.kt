package com.example.feature.request

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.example.core.UserFacingError
import com.example.core.mapThrowableToUserError
import com.example.domain.model.GiftItem
import com.example.domain.model.GiftRequest
import com.example.domain.model.ReportDraft
import com.example.domain.model.RequestStatus
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.AuthSessionState
import com.example.domain.repository.ItemRepository
import com.example.domain.repository.RequestRepository
import com.example.domain.repository.SafetyRepository
import com.example.navigation.UpaharRoute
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface IncomingRequestsUiState {
    data object Loading : IncomingRequestsUiState
    data object NotFound : IncomingRequestsUiState
    data class Loaded(
        val item: GiftItem,
        val selectedRequest: GiftRequest?,
        val pendingRequests: List<GiftRequest>,
        val pastRequests: List<GiftRequest>,
        val isOwner: Boolean,
    ) : IncomingRequestsUiState
    data class Error(val error: UserFacingError) : IncomingRequestsUiState
}

data class IncomingRequestsActionState(
    val busyRequestId: String? = null,
    val isSubmittingAction: Boolean = false,
    val actionError: UserFacingError? = null,
)

sealed interface IncomingRequestsEvent {
    data object RecipientSelected : IncomingRequestsEvent
    data object RequestDeclined : IncomingRequestsEvent
    data object ReservationReleased : IncomingRequestsEvent
    data object HandoffCompleted : IncomingRequestsEvent
    data object ReportSubmitted : IncomingRequestsEvent
    data object UserBlocked : IncomingRequestsEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class IncomingRequestsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val itemRepository: ItemRepository,
    private val requestRepository: RequestRepository,
    private val safetyRepository: SafetyRepository,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<UpaharRoute.IncomingRequests>()
    private val itemId: String = route.itemId

    private val retryTrigger = MutableStateFlow(0)

    private val _actionState = MutableStateFlow(IncomingRequestsActionState())
    val actionState: StateFlow<IncomingRequestsActionState> = _actionState.asStateFlow()

    private val _events = MutableSharedFlow<IncomingRequestsEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<IncomingRequestsEvent> = _events.asSharedFlow()

    val uiState: StateFlow<IncomingRequestsUiState> = combine(
        authRepository.authState,
        retryTrigger,
    ) { session, _ ->
        (session as? AuthSessionState.Authenticated)?.user?.uid
    }.flatMapLatest { uid ->
        if (uid == null) {
            flowOf(IncomingRequestsUiState.Loading)
        } else {
            combine(
                itemRepository.observeItem(itemId),
                requestRepository.observeIncomingRequestsForItem(itemId, uid),
            ) { item, requests ->
                if (item == null) {
                    IncomingRequestsUiState.NotFound
                } else {
                    val selected = requests.firstOrNull { it.status == RequestStatus.SELECTED }
                        ?: item.selectedRequestId?.let { selId -> requests.firstOrNull { it.id == selId } }
                    val pending = requests.filter { it.status == RequestStatus.PENDING }
                    val past = requests.filter {
                        it.status != RequestStatus.PENDING && it.id != selected?.id
                    }
                    IncomingRequestsUiState.Loaded(
                        item = item,
                        selectedRequest = selected,
                        pendingRequests = pending,
                        pastRequests = past,
                        isOwner = item.ownerId == uid,
                    )
                }
            }.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(IncomingRequestsUiState.Error(mapThrowableToUserError(firestoreError ?: error)))
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = IncomingRequestsUiState.Loading,
    )

    fun retry() {
        retryTrigger.update { it + 1 }
    }

    fun clearError() {
        _actionState.update { it.copy(actionError = null) }
    }

    fun selectRecipient(request: GiftRequest) {
        runOwnerAction(request.id, IncomingRequestsEvent.RecipientSelected) {
            requestRepository.selectRecipient(itemId = itemId, requestId = request.id)
        }
    }

    fun declineRequest(request: GiftRequest) {
        runOwnerAction(request.id, IncomingRequestsEvent.RequestDeclined) {
            requestRepository.declineRequest(requestId = request.id)
        }
    }

    fun releaseReservation(request: GiftRequest) {
        runOwnerAction(request.id, IncomingRequestsEvent.ReservationReleased) {
            requestRepository.cancelOrReleaseReservation(itemId = itemId, requestId = request.id)
        }
    }

    fun confirmHandoff(request: GiftRequest) {
        runOwnerAction(request.id, IncomingRequestsEvent.HandoffCompleted) {
            requestRepository.completeHandoff(itemId = itemId, requestId = request.id)
        }
    }

    fun submitReport(
        draft: ReportDraft,
        alsoBlockRequester: Boolean,
        requesterName: String?,
    ) {
        if (_actionState.value.isSubmittingAction) return
        viewModelScope.launch {
            _actionState.update {
                it.copy(
                    busyRequestId = null,
                    isSubmittingAction = true,
                    actionError = null,
                )
            }
            val reportResult = safetyRepository.submitReport(draft)
            if (reportResult.isFailure) {
                _actionState.update {
                    it.copy(
                        isSubmittingAction = false,
                        actionError = mapThrowableToUserError(reportResult.exceptionOrNull()!!),
                    )
                }
                return@launch
            }
            if (alsoBlockRequester && draft.targetId.isNotBlank()) {
                val blockResult = safetyRepository.blockUser(
                    targetUid = draft.targetId,
                    targetDisplayName = requesterName,
                )
                _actionState.update {
                    it.copy(
                        isSubmittingAction = false,
                        actionError = blockResult.exceptionOrNull()?.let(::mapThrowableToUserError),
                    )
                }
                if (blockResult.isSuccess) {
                    _events.tryEmit(IncomingRequestsEvent.UserBlocked)
                } else {
                    _events.tryEmit(IncomingRequestsEvent.ReportSubmitted)
                }
            } else {
                _actionState.update { it.copy(isSubmittingAction = false) }
                _events.tryEmit(IncomingRequestsEvent.ReportSubmitted)
            }
        }
    }

    fun blockRequester(requesterUid: String, requesterName: String?) {
        if (_actionState.value.isSubmittingAction) return
        viewModelScope.launch {
            _actionState.update {
                it.copy(
                    busyRequestId = null,
                    isSubmittingAction = true,
                    actionError = null,
                )
            }
            safetyRepository.blockUser(
                targetUid = requesterUid,
                targetDisplayName = requesterName,
            ).fold(
                onSuccess = {
                    _actionState.update { it.copy(isSubmittingAction = false) }
                    _events.tryEmit(IncomingRequestsEvent.UserBlocked)
                },
                onFailure = { error ->
                    _actionState.update {
                        it.copy(
                            isSubmittingAction = false,
                            actionError = mapThrowableToUserError(error),
                        )
                    }
                },
            )
        }
    }

    private fun runOwnerAction(
        requestId: String,
        successEvent: IncomingRequestsEvent,
        action: suspend () -> Result<Unit>,
    ) {
        if (_actionState.value.isSubmittingAction) return
        viewModelScope.launch {
            _actionState.update {
                it.copy(
                    busyRequestId = requestId,
                    isSubmittingAction = true,
                    actionError = null,
                )
            }
            action().fold(
                onSuccess = {
                    _actionState.update {
                        it.copy(busyRequestId = null, isSubmittingAction = false)
                    }
                    _events.tryEmit(successEvent)
                },
                onFailure = { error ->
                    _actionState.update {
                        it.copy(
                            busyRequestId = null,
                            isSubmittingAction = false,
                            actionError = mapThrowableToUserError(error),
                        )
                    }
                },
            )
        }
    }
}
