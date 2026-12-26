package com.example.feature.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UserFacingError
import com.example.core.mapThrowableToUserError
import com.example.domain.model.GiftItem
import com.example.domain.model.GiftRequest
import com.example.domain.model.RequestStatus
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.AuthSessionState
import com.example.domain.repository.ItemRepository
import com.example.domain.repository.RequestRepository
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

data class MyGiftActivityItem(
    val item: GiftItem,
    val pendingRequestCount: Int,
    val selectedRequest: GiftRequest?,
)

sealed interface ActivityUiState {
    data object Loading : ActivityUiState
    data class Loaded(
        val myGifts: List<MyGiftActivityItem>,
        val myRequests: List<GiftRequest>,
    ) : ActivityUiState
    data class Error(val error: UserFacingError) : ActivityUiState
}

data class ActivityActionState(
    val busyRequestId: String? = null,
    val isSubmittingAction: Boolean = false,
    val actionError: UserFacingError? = null,
)

sealed interface ActivityEvent {
    data object RequestCancelled : ActivityEvent
    data object HandoffCompleted : ActivityEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ActivityViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val itemRepository: ItemRepository,
    private val requestRepository: RequestRepository,
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)

    private val _actionState = MutableStateFlow(ActivityActionState())
    val actionState: StateFlow<ActivityActionState> = _actionState.asStateFlow()

    private val _events = MutableSharedFlow<ActivityEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<ActivityEvent> = _events.asSharedFlow()

    val uiState: StateFlow<ActivityUiState> = combine(
        authRepository.authState,
        retryTrigger,
    ) { session, _ ->
        (session as? AuthSessionState.Authenticated)?.user?.uid
    }.flatMapLatest { uid ->
        if (uid == null) {
            flowOf(ActivityUiState.Loading)
        } else {
            combine(
                itemRepository.observeOwnerItems(uid),
                requestRepository.observeOwnerRequests(uid),
                requestRepository.observeMyRequests(uid),
            ) { ownerItems, ownerRequests, myRequests ->
                val requestsByItem = ownerRequests.groupBy { it.itemId }
                val giftRows = ownerItems.map { item ->
                    val itemRequests = requestsByItem[item.id].orEmpty()
                    val pendingCount = itemRequests.count { it.status == RequestStatus.PENDING }
                    val selectedReq = itemRequests.firstOrNull { it.id == item.selectedRequestId }
                        ?: itemRequests.firstOrNull {
                            it.status == RequestStatus.SELECTED || it.status == RequestStatus.COMPLETED
                        }
                    MyGiftActivityItem(
                        item = item,
                        pendingRequestCount = pendingCount,
                        selectedRequest = selectedReq,
                    )
                }
                ActivityUiState.Loaded(
                    myGifts = giftRows,
                    myRequests = myRequests,
                ) as ActivityUiState
            }.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(ActivityUiState.Error(mapThrowableToUserError(firestoreError ?: error)))
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ActivityUiState.Loading,
    )

    fun retry() {
        retryTrigger.update { it + 1 }
    }

    fun cancelMyRequest(request: GiftRequest) {
        if (_actionState.value.isSubmittingAction) return
        viewModelScope.launch {
            _actionState.update {
                it.copy(
                    busyRequestId = request.id,
                    isSubmittingAction = true,
                    actionError = null,
                )
            }
            val result = when (request.status) {
                RequestStatus.PENDING -> requestRepository.cancelPendingRequest(request.id)
                RequestStatus.SELECTED -> requestRepository.cancelOrReleaseReservation(
                    itemId = request.itemId,
                    requestId = request.id,
                )
                else -> Result.failure(IllegalStateException("Request cannot be cancelled."))
            }
            result.fold(
                onSuccess = {
                    _actionState.value = ActivityActionState()
                    _events.tryEmit(ActivityEvent.RequestCancelled)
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

    fun confirmHandoff(request: GiftRequest) {
        if (_actionState.value.isSubmittingAction) return
        viewModelScope.launch {
            _actionState.update {
                it.copy(
                    busyRequestId = request.id,
                    isSubmittingAction = true,
                    actionError = null,
                )
            }
            requestRepository.completeHandoff(
                itemId = request.itemId,
                requestId = request.id,
            ).fold(
                onSuccess = {
                    _actionState.value = ActivityActionState()
                    _events.tryEmit(ActivityEvent.HandoffCompleted)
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
