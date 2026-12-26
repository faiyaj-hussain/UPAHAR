package com.example.feature.listing

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.example.core.GeohashUtils
import com.example.core.UserFacingError
import com.example.core.mapThrowableToUserError
import com.example.data.preferences.DiscoveryPreferencesDataStore
import com.example.domain.model.GiftCategory
import com.example.domain.model.GiftItem
import com.example.domain.model.GiftRequest
import com.example.domain.model.ReportDraft
import com.example.domain.model.RequestStatus
import com.example.domain.model.UserProfile
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.CategoryRepository
import com.example.domain.repository.ItemRepository
import com.example.domain.repository.ProfileRepository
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

sealed interface GiftDetailUiState {
    data object Loading : GiftDetailUiState
    data object NotFound : GiftDetailUiState
    data class Loaded(
        val item: GiftItem,
        val ownerProfile: UserProfile?,
        val categoryName: String,
        val distanceKm: Double?,
        val isOwner: Boolean,
        val isOwnerBlocked: Boolean = false,
        val userRequest: GiftRequest? = null,
        val pendingRequestCount: Int = 0,
        val selectedRequest: GiftRequest? = null,
    ) : GiftDetailUiState
    data class Error(val error: UserFacingError) : GiftDetailUiState
}

data class GiftDetailActionState(
    val isRemoving: Boolean = false,
    val isProcessingRequestAction: Boolean = false,
    val actionError: UserFacingError? = null,
) {
    val isAnyBusy: Boolean
        get() = isRemoving || isProcessingRequestAction
}

sealed interface GiftDetailEvent {
    data object ListingRemoved : GiftDetailEvent
    data object RequestCancelled : GiftDetailEvent
    data object HandoffCompleted : GiftDetailEvent
    data object ReportSubmitted : GiftDetailEvent
    data object UserBlocked : GiftDetailEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GiftDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val itemRepository: ItemRepository,
    private val profileRepository: ProfileRepository,
    private val requestRepository: RequestRepository,
    private val safetyRepository: SafetyRepository,
    categoryRepository: CategoryRepository,
    discoveryPreferencesDataStore: DiscoveryPreferencesDataStore,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<UpaharRoute.GiftDetail>()
    val itemId: String = route.itemId

    private val retryTrigger = MutableStateFlow(0)

    private val _actionState = MutableStateFlow(GiftDetailActionState())
    val actionState: StateFlow<GiftDetailActionState> = _actionState.asStateFlow()

    private val _events = MutableSharedFlow<GiftDetailEvent>()
    val events: SharedFlow<GiftDetailEvent> = _events.asSharedFlow()

    val uiState: StateFlow<GiftDetailUiState> = retryTrigger
        .flatMapLatest {
            itemRepository.observeItem(itemId)
                .flatMapLatest { item ->
                    if (item == null) {
                        flowOf<GiftDetailUiState>(GiftDetailUiState.NotFound)
                    } else {
                        val currentUid = authRepository.currentUser?.uid
                        val isOwner = currentUid != null && currentUid == item.ownerId

                        val userRequestFlow = if (!isOwner && currentUid != null) {
                            requestRepository.observeUserRequestForItem(item.id, currentUid)
                                .catch { emit(null) }
                        } else {
                            flowOf<GiftRequest?>(null)
                        }

                        val incomingRequestsFlow = if (isOwner) {
                            requestRepository.observeIncomingRequestsForItem(item.id, currentUid)
                                .catch { emit(emptyList()) }
                        } else {
                            flowOf<List<GiftRequest>>(emptyList())
                        }

                        val blockedIdsFlow = if (!isOwner && currentUid != null) {
                            safetyRepository.observeBlockedUserIds(currentUid).catch { emit(emptySet()) }
                        } else {
                            flowOf(emptySet())
                        }

                        combine(
                            profileRepository.observePublicProfile(item.ownerId).catch { emit(null) },
                            categoryRepository.observeActiveCategories().catch { emit(GiftCategory.DefaultCatalog) },
                            discoveryPreferencesDataStore.preferences,
                            combine(userRequestFlow, incomingRequestsFlow, blockedIdsFlow) { uReq, inReqs, blockedIds ->
                                Triple(uReq, inReqs, blockedIds)
                            },
                        ) { ownerProfile, categories, prefs, (userRequest, incomingRequests, blockedIds) ->
                            val distance = if (prefs.latitudeApprox != null && prefs.longitudeApprox != null) {
                                GeohashUtils.haversineDistanceKm(
                                    lat1 = prefs.latitudeApprox,
                                    lng1 = prefs.longitudeApprox,
                                    lat2 = item.latitudeApprox,
                                    lng2 = item.longitudeApprox,
                                )
                            } else {
                                null
                            }
                            val pendingCount = incomingRequests.count { it.status == RequestStatus.PENDING }
                            val selectedReq = incomingRequests.firstOrNull { it.id == item.selectedRequestId }
                                ?: incomingRequests.firstOrNull {
                                    it.status == RequestStatus.SELECTED || it.status == RequestStatus.COMPLETED
                                }

                            GiftDetailUiState.Loaded(
                                item = item,
                                ownerProfile = ownerProfile,
                                categoryName = GiftCategory.nameForId(item.categoryId, categories),
                                distanceKm = distance,
                                isOwner = isOwner,
                                isOwnerBlocked = item.ownerId in blockedIds,
                                userRequest = userRequest,
                                pendingRequestCount = pendingCount,
                                selectedRequest = selectedReq,
                            )
                        }
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(GiftDetailUiState.Error(mapThrowableToUserError(firestoreError ?: error)))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = GiftDetailUiState.Loading,
        )

    fun retry() {
        retryTrigger.update { it + 1 }
    }

    fun confirmSoftRemove() {
        if (_actionState.value.isAnyBusy) return
        _actionState.update { it.copy(isRemoving = true, actionError = null) }
        viewModelScope.launch {
            itemRepository.softRemoveListing(itemId).fold(
                onSuccess = {
                    _actionState.value = GiftDetailActionState()
                    _events.emit(GiftDetailEvent.ListingRemoved)
                },
                onFailure = { error ->
                    _actionState.update {
                        it.copy(
                            isRemoving = false,
                            actionError = mapThrowableToUserError(error),
                        )
                    }
                },
            )
        }
    }

    fun cancelOwnRequest(request: GiftRequest) {
        if (_actionState.value.isAnyBusy) return
        _actionState.update { it.copy(isProcessingRequestAction = true, actionError = null) }
        viewModelScope.launch {
            val result = when (request.status) {
                RequestStatus.PENDING -> requestRepository.cancelPendingRequest(request.id)
                RequestStatus.SELECTED -> requestRepository.cancelOrReleaseReservation(
                    itemId = request.itemId,
                    requestId = request.id,
                )
                else -> Result.failure(IllegalStateException("Request cannot be cancelled in its current state."))
            }
            result.fold(
                onSuccess = {
                    _actionState.value = GiftDetailActionState()
                    _events.emit(GiftDetailEvent.RequestCancelled)
                },
                onFailure = { error ->
                    _actionState.update {
                        it.copy(
                            isProcessingRequestAction = false,
                            actionError = mapThrowableToUserError(error),
                        )
                    }
                },
            )
        }
    }

    fun confirmHandoff(request: GiftRequest) {
        if (_actionState.value.isAnyBusy) return
        _actionState.update { it.copy(isProcessingRequestAction = true, actionError = null) }
        viewModelScope.launch {
            requestRepository.completeHandoff(itemId = request.itemId, requestId = request.id).fold(
                onSuccess = {
                    _actionState.value = GiftDetailActionState()
                    _events.emit(GiftDetailEvent.HandoffCompleted)
                },
                onFailure = { error ->
                    _actionState.update {
                        it.copy(
                            isProcessingRequestAction = false,
                            actionError = mapThrowableToUserError(error),
                        )
                    }
                },
            )
        }
    }

    fun submitReport(draft: ReportDraft, alsoBlockOwner: Boolean) {
        if (_actionState.value.isAnyBusy) return
        _actionState.update { it.copy(isProcessingRequestAction = true, actionError = null) }
        viewModelScope.launch {
            safetyRepository.submitReport(draft).fold(
                onSuccess = {
                    if (alsoBlockOwner && !draft.targetOwnerId.isNullOrBlank()) {
                        val loaded = uiState.value as? GiftDetailUiState.Loaded
                        val ownerName = loaded?.ownerProfile?.displayName ?: loaded?.item?.ownerName
                        safetyRepository.blockUser(draft.targetOwnerId, ownerName)
                        _actionState.value = GiftDetailActionState()
                        _events.emit(GiftDetailEvent.UserBlocked)
                    } else {
                        _actionState.value = GiftDetailActionState()
                        _events.emit(GiftDetailEvent.ReportSubmitted)
                    }
                },
                onFailure = { error ->
                    _actionState.update {
                        it.copy(
                            isProcessingRequestAction = false,
                            actionError = mapThrowableToUserError(error),
                        )
                    }
                },
            )
        }
    }

    fun blockOwner(ownerUid: String, ownerName: String?) {
        if (_actionState.value.isAnyBusy) return
        _actionState.update { it.copy(isProcessingRequestAction = true, actionError = null) }
        viewModelScope.launch {
            safetyRepository.blockUser(ownerUid, ownerName).fold(
                onSuccess = {
                    _actionState.value = GiftDetailActionState()
                    _events.emit(GiftDetailEvent.UserBlocked)
                },
                onFailure = { error ->
                    _actionState.update {
                        it.copy(
                            isProcessingRequestAction = false,
                            actionError = mapThrowableToUserError(error),
                        )
                    }
                },
            )
        }
    }
}
