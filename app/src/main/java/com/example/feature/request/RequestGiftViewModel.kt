package com.example.feature.request

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.example.core.AppConfig
import com.example.core.GeohashUtils
import com.example.core.UserFacingError
import com.example.core.mapThrowableToUserError
import com.example.data.preferences.DiscoveryPreferencesDataStore
import com.example.domain.model.CreateRequestDraft
import com.example.domain.model.GiftItem
import com.example.domain.model.GiftRequest
import com.example.domain.model.ItemStatus
import com.example.domain.model.RequestNoteValidation
import com.example.domain.model.RequestRules
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.AuthSessionState
import com.example.domain.repository.ItemRepository
import com.example.domain.repository.ProfileRepository
import com.example.domain.repository.RequestRepository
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
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface RequestGiftLoadState {
    data object Loading : RequestGiftLoadState
    data object NotFound : RequestGiftLoadState
    data class Loaded(
        val item: GiftItem,
        val distanceKm: Double?,
        val existingRequest: GiftRequest?,
        val isOwnListing: Boolean,
    ) : RequestGiftLoadState
    data class Error(val error: UserFacingError) : RequestGiftLoadState
}

data class RequestGiftFormState(
    val note: String = "",
    val noteValidationError: RequestNoteValidation? = null,
    val isSubmitting: Boolean = false,
    val submissionError: UserFacingError? = null,
)

sealed interface RequestGiftEvent {
    data object RequestSent : RequestGiftEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RequestGiftViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val itemRepository: ItemRepository,
    private val requestRepository: RequestRepository,
    private val profileRepository: ProfileRepository,
    discoveryPreferencesDataStore: DiscoveryPreferencesDataStore,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<UpaharRoute.RequestGift>()
    private val itemId: String = route.itemId

    private val retryTrigger = MutableStateFlow(0)

    private val _formState = MutableStateFlow(RequestGiftFormState())
    val formState: StateFlow<RequestGiftFormState> = _formState.asStateFlow()

    private val _events = MutableSharedFlow<RequestGiftEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<RequestGiftEvent> = _events.asSharedFlow()

    val loadState: StateFlow<RequestGiftLoadState> = combine(
        authRepository.authState,
        retryTrigger,
    ) { session, _ ->
        (session as? AuthSessionState.Authenticated)?.user?.uid
    }.flatMapLatest { uid ->
        if (uid == null) {
            flowOf(RequestGiftLoadState.Loading)
        } else {
            combine(
                itemRepository.observeItem(itemId),
                requestRepository.observeUserRequestForItem(itemId, uid),
                discoveryPreferencesDataStore.preferences,
            ) { item, existingReq, prefs ->
                if (item == null) {
                    RequestGiftLoadState.NotFound
                } else {
                    val distanceKm = if (prefs.latitudeApprox != null && prefs.longitudeApprox != null) {
                        GeohashUtils.haversineDistanceKm(
                            lat1 = prefs.latitudeApprox,
                            lng1 = prefs.longitudeApprox,
                            lat2 = item.latitudeApprox,
                            lng2 = item.longitudeApprox,
                        )
                    } else {
                        null
                    }
                    RequestGiftLoadState.Loaded(
                        item = item,
                        distanceKm = distanceKm,
                        existingRequest = existingReq,
                        isOwnListing = item.ownerId == uid,
                    )
                }
            }.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(RequestGiftLoadState.Error(mapThrowableToUserError(firestoreError ?: error)))
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = RequestGiftLoadState.Loading,
    )

    fun onNoteChanged(value: String) {
        val clipped = value.take(AppConfig.REQUEST_NOTE_MAX_LENGTH)
        _formState.update {
            it.copy(
                note = clipped,
                noteValidationError = null,
                submissionError = null,
            )
        }
    }

    fun retry() {
        retryTrigger.update { it + 1 }
    }

    fun submitRequest() {
        val currentLoad = loadState.value as? RequestGiftLoadState.Loaded ?: return
        val currentForm = _formState.value
        if (currentForm.isSubmitting) return
        if (currentLoad.isOwnListing || currentLoad.existingRequest != null) return
        if (currentLoad.item.status != ItemStatus.AVAILABLE) return

        val validation = RequestRules.validateNote(currentForm.note)
        if (validation != RequestNoteValidation.VALID) {
            _formState.update { it.copy(noteValidationError = validation) }
            return
        }

        val currentUser = authRepository.currentUser ?: return
        val uid = currentUser.uid

        viewModelScope.launch {
            _formState.update { it.copy(isSubmitting = true, submissionError = null) }
            val profile = profileRepository.observePublicProfile(uid).catch { emit(null) }.firstOrNull()
            val requesterName = profile?.displayName?.takeIf { it.isNotBlank() }
                ?: currentUser.displayName?.takeIf { it.isNotBlank() }
                ?: "UPAHAR Neighbor"
            val requesterPhoto = profile?.photoUrl ?: currentUser.photoUrl

            val result = requestRepository.createRequest(
                draft = CreateRequestDraft(
                    itemId = currentLoad.item.id,
                    itemTitle = currentLoad.item.title,
                    itemPhotoUrl = currentLoad.item.primaryPhotoUrl,
                    ownerId = currentLoad.item.ownerId,
                    message = currentForm.note.trim(),
                ),
                requesterName = requesterName,
                requesterPhotoUrl = requesterPhoto,
            )

            result.fold(
                onSuccess = {
                    _formState.update { it.copy(isSubmitting = false) }
                    _events.tryEmit(RequestGiftEvent.RequestSent)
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
