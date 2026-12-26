package com.example.feature.contact

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AuthorizedContact
import com.example.domain.model.ContactShare
import com.example.domain.model.ContactShareStatus
import com.example.domain.model.GiftItem
import com.example.domain.model.MissingPrivateContactException
import com.example.domain.model.PrivateContact
import com.example.domain.model.ReportDraft
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.ContactExchangeRepository
import com.example.domain.repository.ItemRepository
import com.example.domain.repository.ProfileRepository
import com.example.domain.repository.RequestRepository
import com.example.domain.repository.SafetyRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ContactExchangeUiState(
    val isLoading: Boolean = true,
    val currentUid: String = "",
    val requestId: String = "",
    val itemId: String = "",
    val contactShare: ContactShare? = null,
    val item: GiftItem? = null,
    val myPrivateContact: PrivateContact? = null,
    val authorizedContact: AuthorizedContact? = null,
    val isLoadingAuthorizedContact: Boolean = false,
    val authorizedContactError: String? = null,
    val isSubmittingAction: Boolean = false,
    val showMissingContactBanner: Boolean = false,
    val errorMessage: String? = null,
) {
    val isOwner: Boolean
        get() = contactShare?.isOwner(currentUid) ?: (item?.ownerId == currentUid && currentUid.isNotBlank())

    val hasPrivateContactConfigured: Boolean
        get() = !myPrivateContact?.phoneE164.isNullOrBlank()
}

sealed interface ContactExchangeEvent {
    data object ConsentWaiting : ContactExchangeEvent
    data object ConsentUnlocked : ContactExchangeEvent
    data object ConsentWithdrawn : ContactExchangeEvent
    data object HandoffCompleted : ContactExchangeEvent
    data object ReportSubmitted : ContactExchangeEvent
    data object UserBlocked : ContactExchangeEvent
    data class ErrorMessage(val message: String) : ContactExchangeEvent
}

@HiltViewModel
class ContactExchangeViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val contactExchangeRepository: ContactExchangeRepository,
    private val itemRepository: ItemRepository,
    private val profileRepository: ProfileRepository,
    private val requestRepository: RequestRepository,
    private val safetyRepository: SafetyRepository,
) : ViewModel() {

    private val requestId: String = savedStateHandle["requestId"] ?: ""
    private val itemId: String = savedStateHandle["itemId"] ?: ""

    private val _uiState = MutableStateFlow(
        ContactExchangeUiState(
            requestId = requestId,
            itemId = itemId,
            currentUid = authRepository.currentUser?.uid.orEmpty(),
        )
    )
    val uiState: StateFlow<ContactExchangeUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ContactExchangeEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<ContactExchangeEvent> = _events.asSharedFlow()

    private var hasAttemptedAutoFetchForReady = false

    init {
        val currentUid = authRepository.currentUser?.uid.orEmpty()
        if (requestId.isBlank() || currentUid.isBlank()) {
            _uiState.update { it.copy(isLoading = false) }
        } else {
            viewModelScope.launch {
                combine(
                    contactExchangeRepository.observeContactShare(requestId),
                    itemRepository.observeItem(itemId),
                    profileRepository.observePrivateContact(currentUid),
                ) { share, item, privateContact ->
                    Triple(share, item, privateContact)
                }
                    .catch { error ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = error.localizedMessage ?: "Unable to load contact sharing status.",
                            )
                        }
                    }
                    .collect { (share, item, privateContact) ->
                        val isReady = share?.status == ContactShareStatus.READY
                        if (!isReady) {
                            hasAttemptedAutoFetchForReady = false
                        }

                        _uiState.update { state ->
                            state.copy(
                                isLoading = false,
                                currentUid = currentUid,
                                contactShare = share,
                                item = item,
                                myPrivateContact = privateContact,
                                authorizedContact = if (isReady) state.authorizedContact else null,
                                authorizedContactError = if (isReady) state.authorizedContactError else null,
                                showMissingContactBanner = if (!privateContact?.phoneE164.isNullOrBlank()) {
                                    false
                                } else {
                                    state.showMissingContactBanner
                                },
                                errorMessage = null,
                            )
                        }

                        if (isReady && !hasAttemptedAutoFetchForReady && _uiState.value.authorizedContact == null) {
                            hasAttemptedAutoFetchForReady = true
                            fetchAuthorizedContact()
                        }
                    }
            }
        }
    }

    fun onConfirmConsent() {
        val state = _uiState.value
        if (state.isSubmittingAction || requestId.isBlank()) return
        if (!state.hasPrivateContactConfigured) {
            _uiState.update { it.copy(showMissingContactBanner = true) }
            return
        }

        _uiState.update { it.copy(isSubmittingAction = true, errorMessage = null) }
        viewModelScope.launch {
            contactExchangeRepository.updateContactConsent(requestId = requestId, consent = true)
                .fold(
                    onSuccess = { result ->
                        _uiState.update { it.copy(isSubmittingAction = false) }
                        if (result.becameReady || result.status == ContactShareStatus.READY) {
                            _events.tryEmit(ContactExchangeEvent.ConsentUnlocked)
                            fetchAuthorizedContact()
                        } else {
                            _events.tryEmit(ContactExchangeEvent.ConsentWaiting)
                        }
                    },
                    onFailure = { error ->
                        if (error is MissingPrivateContactException) {
                            _uiState.update {
                                it.copy(
                                    isSubmittingAction = false,
                                    showMissingContactBanner = true,
                                )
                            }
                        } else {
                            _uiState.update { it.copy(isSubmittingAction = false) }
                            _events.tryEmit(
                                ContactExchangeEvent.ErrorMessage(
                                    error.localizedMessage ?: "Unable to confirm contact sharing.",
                                )
                            )
                        }
                    },
                )
        }
    }

    fun onWithdrawConsent() {
        val state = _uiState.value
        if (state.isSubmittingAction || requestId.isBlank()) return

        _uiState.update { it.copy(isSubmittingAction = true, errorMessage = null) }
        viewModelScope.launch {
            contactExchangeRepository.updateContactConsent(requestId = requestId, consent = false)
                .fold(
                    onSuccess = {
                        _uiState.update { it.copy(isSubmittingAction = false) }
                        _events.tryEmit(ContactExchangeEvent.ConsentWithdrawn)
                    },
                    onFailure = { error ->
                        _uiState.update { it.copy(isSubmittingAction = false) }
                        _events.tryEmit(
                            ContactExchangeEvent.ErrorMessage(
                                error.localizedMessage ?: "Unable to withdraw consent.",
                            )
                        )
                    },
                )
        }
    }

    fun retryFetchAuthorizedContact() {
        fetchAuthorizedContact()
    }

    fun onConfirmHandoff() {
        val state = _uiState.value
        val resolvedItemId = state.contactShare?.itemId?.takeIf { it.isNotBlank() } ?: itemId
        if (state.isSubmittingAction || requestId.isBlank() || resolvedItemId.isBlank()) return

        _uiState.update { it.copy(isSubmittingAction = true) }
        viewModelScope.launch {
            requestRepository.completeHandoff(itemId = resolvedItemId, requestId = requestId)
                .fold(
                    onSuccess = {
                        _uiState.update {
                            it.copy(
                                isSubmittingAction = false,
                                authorizedContact = null,
                            )
                        }
                        _events.tryEmit(ContactExchangeEvent.HandoffCompleted)
                    },
                    onFailure = { error ->
                        _uiState.update { it.copy(isSubmittingAction = false) }
                        _events.tryEmit(
                            ContactExchangeEvent.ErrorMessage(
                                error.localizedMessage ?: "Unable to confirm handoff.",
                            )
                        )
                    },
                )
        }
    }

    fun onSubmitReport(draft: ReportDraft, alsoBlockOther: Boolean) {
        val state = _uiState.value
        val share = state.contactShare ?: return
        if (state.isSubmittingAction) return

        val otherUid = if (share.isOwner(state.currentUid)) share.requesterId else share.ownerId
        val otherName = share.otherParticipantName(state.currentUid)

        _uiState.update { it.copy(isSubmittingAction = true) }
        viewModelScope.launch {
            safetyRepository.submitReport(draft).fold(
                onSuccess = {
                    if (alsoBlockOther && otherUid.isNotBlank()) {
                        safetyRepository.blockUser(otherUid, otherName)
                        _uiState.update {
                            it.copy(isSubmittingAction = false, authorizedContact = null)
                        }
                        _events.tryEmit(ContactExchangeEvent.UserBlocked)
                    } else {
                        _uiState.update { it.copy(isSubmittingAction = false) }
                        _events.tryEmit(ContactExchangeEvent.ReportSubmitted)
                    }
                },
                onFailure = { error ->
                    _uiState.update { it.copy(isSubmittingAction = false) }
                    _events.tryEmit(
                        ContactExchangeEvent.ErrorMessage(
                            error.localizedMessage ?: "Unable to submit report.",
                        )
                    )
                },
            )
        }
    }

    fun onBlockOtherParticipant() {
        val state = _uiState.value
        val share = state.contactShare ?: return
        if (state.isSubmittingAction) return

        val otherUid = if (share.isOwner(state.currentUid)) share.requesterId else share.ownerId
        val otherName = share.otherParticipantName(state.currentUid)
        if (otherUid.isBlank()) return

        _uiState.update { it.copy(isSubmittingAction = true) }
        viewModelScope.launch {
            safetyRepository.blockUser(otherUid, otherName).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(isSubmittingAction = false, authorizedContact = null)
                    }
                    _events.tryEmit(ContactExchangeEvent.UserBlocked)
                },
                onFailure = { error ->
                    _uiState.update { it.copy(isSubmittingAction = false) }
                    _events.tryEmit(
                        ContactExchangeEvent.ErrorMessage(
                            error.localizedMessage ?: "Unable to block neighbor.",
                        )
                    )
                },
            )
        }
    }

    private fun fetchAuthorizedContact() {
        if (requestId.isBlank() || _uiState.value.isLoadingAuthorizedContact) return
        _uiState.update {
            it.copy(
                isLoadingAuthorizedContact = true,
                authorizedContactError = null,
            )
        }
        viewModelScope.launch {
            contactExchangeRepository.getAuthorizedContact(requestId)
                .fold(
                    onSuccess = { contact ->
                        _uiState.update {
                            it.copy(
                                authorizedContact = contact,
                                isLoadingAuthorizedContact = false,
                                authorizedContactError = null,
                            )
                        }
                    },
                    onFailure = { error ->
                        _uiState.update {
                            it.copy(
                                isLoadingAuthorizedContact = false,
                                authorizedContactError = error.localizedMessage
                                    ?: "Could not load contact details right now.",
                            )
                        }
                    },
                )
        }
    }
}
