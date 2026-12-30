package com.example.feature.listing

import android.net.Uri
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.example.BuildConfig
import com.example.core.AppConfig
import com.example.core.UserFacingError
import com.example.core.mapThrowableToUserError
import com.example.data.location.LocationFailureReason
import com.example.data.location.LocationProvider
import com.example.data.location.toLocationFailureReason
import com.example.data.media.SupabaseStorageException
import com.example.data.preferences.AreaPreset
import com.example.data.preferences.DiscoveryPreferencesDataStore
import java.io.IOException
import com.example.domain.model.GiftCategory
import com.example.domain.model.ItemCondition
import com.example.domain.model.ListingPhotoInput
import com.example.domain.model.PhotoUploadProgress
import com.example.domain.model.SaveListingDraft
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.CategoryRepository
import com.example.domain.repository.ItemRepository
import com.example.domain.repository.ProfileRepository
import com.example.navigation.UpaharRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ListingUploadError {
    data object NotConfigured : ListingUploadError
    data object Unauthenticated : ListingUploadError
    data object AccessDenied : ListingUploadError
    data class HttpError(val statusCode: Int) : ListingUploadError
    data object Network : ListingUploadError
    data object ImageProcessing : ListingUploadError
    data object Generic : ListingUploadError
}

data class CreateEditListingUiState(
    val editingItemId: String? = null,
    val isLoadingExisting: Boolean = false,
    val title: String = "",
    val description: String = "",
    val categoryId: String = "books",
    val condition: ItemCondition = ItemCondition.GOOD,
    val areaLabel: String = "",
    val latitudeApprox: Double? = null,
    val longitudeApprox: Double? = null,
    val photos: List<ListingPhotoInput> = emptyList(),
    val titleError: Boolean = false,
    val descriptionError: Boolean = false,
    val photosError: Boolean = false,
    val areaError: Boolean = false,
    val isSubmitting: Boolean = false,
    val uploadProgress: PhotoUploadProgress? = null,
    val submissionError: UserFacingError? = null,
    val uploadError: ListingUploadError? = null,
    val showAreaSheet: Boolean = false,
    val isLocating: Boolean = false,
    val locationFailureReason: LocationFailureReason? = null,
) {
    val uploadErrorBanner: Boolean
        get() = uploadError != null
    val isEditMode: Boolean
        get() = editingItemId != null
    val remainingPhotoSlots: Int
        get() = (AppConfig.MAX_LISTING_PHOTOS - photos.size).coerceAtLeast(0)
}

sealed interface CreateEditListingEvent {
    data class Saved(val itemId: String, val isEdit: Boolean) : CreateEditListingEvent
}

@HiltViewModel
class CreateEditListingViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val itemRepository: ItemRepository,
    categoryRepository: CategoryRepository,
    private val discoveryPreferencesDataStore: DiscoveryPreferencesDataStore,
    private val locationProvider: LocationProvider,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<UpaharRoute.CreateEditListing>()
    private val editingItemId: String? = route.itemId

    private var originalPhotoUrls: List<String> = emptyList()
    private var locationJob: Job? = null

    private val _uiState = MutableStateFlow(
        CreateEditListingUiState(
            editingItemId = editingItemId,
            isLoadingExisting = editingItemId != null,
        )
    )
    val uiState: StateFlow<CreateEditListingUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<CreateEditListingEvent>()
    val events: SharedFlow<CreateEditListingEvent> = _events.asSharedFlow()

    val categories: StateFlow<List<GiftCategory>> = categoryRepository.observeActiveCategories()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = GiftCategory.DefaultCatalog,
        )

    init {
        viewModelScope.launch {
            if (editingItemId != null) {
                val existing = itemRepository.observeItem(editingItemId).firstOrNull()
                if (existing != null) {
                    originalPhotoUrls = existing.photoUrls
                    _uiState.update {
                        it.copy(
                            isLoadingExisting = false,
                            title = existing.title,
                            description = existing.description,
                            categoryId = existing.categoryId,
                            condition = existing.condition,
                            areaLabel = existing.areaLabel,
                            latitudeApprox = existing.latitudeApprox,
                            longitudeApprox = existing.longitudeApprox,
                            photos = existing.photoUrls.map { url -> ListingPhotoInput.ExistingUrl(url) },
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoadingExisting = false,
                            submissionError = UserFacingError.UNEXPECTED,
                        )
                    }
                }
            } else {
                val prefs = discoveryPreferencesDataStore.preferences.firstOrNull()
                if (prefs != null && prefs.hasCoordinates && prefs.areaLabel.isNotBlank()) {
                    _uiState.update {
                        it.copy(
                            areaLabel = prefs.areaLabel,
                            latitudeApprox = prefs.latitudeApprox,
                            longitudeApprox = prefs.longitudeApprox,
                        )
                    }
                }
            }
        }
    }

    fun onTitleChange(value: String) {
        _uiState.update { it.copy(title = value, titleError = false, submissionError = null) }
    }

    fun onDescriptionChange(value: String) {
        _uiState.update { it.copy(description = value, descriptionError = false, submissionError = null) }
    }

    fun onCategorySelect(categoryId: String) {
        _uiState.update { it.copy(categoryId = categoryId, submissionError = null) }
    }

    fun onConditionSelect(condition: ItemCondition) {
        _uiState.update { it.copy(condition = condition, submissionError = null) }
    }

    fun onPhotosPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _uiState.update { state ->
            val existingSet = state.photos.mapNotNull { (it as? ListingPhotoInput.LocalUri)?.uriString }.toSet()
            val additions = uris
                .map { it.toString() }
                .filterNot { it in existingSet }
                .take(state.remainingPhotoSlots)
                .map { ListingPhotoInput.LocalUri(it) }
            state.copy(
                photos = state.photos + additions,
                photosError = false,
                uploadError = null,
                submissionError = null,
            )
        }
    }

    fun onRemovePhoto(index: Int) {
        _uiState.update { state ->
            if (index !in state.photos.indices) return@update state
            val next = state.photos.toMutableList().apply { removeAt(index) }
            state.copy(photos = next, photosError = false, uploadError = null)
        }
    }

    fun openAreaSheet() {
        _uiState.update { it.copy(showAreaSheet = true, locationFailureReason = null) }
    }

    fun dismissAreaSheet() {
        locationJob?.cancel()
        locationJob = null
        _uiState.update { it.copy(showAreaSheet = false, isLocating = false, locationFailureReason = null) }
    }

    fun selectAreaPreset(preset: AreaPreset) {
        locationJob?.cancel()
        locationJob = null
        _uiState.update {
            it.copy(
                showAreaSheet = false,
                isLocating = false,
                areaLabel = preset.label,
                latitudeApprox = preset.latitudeApprox,
                longitudeApprox = preset.longitudeApprox,
                areaError = false,
                locationFailureReason = null,
            )
        }
        viewModelScope.launch {
            discoveryPreferencesDataStore.updateArea(
                areaLabel = preset.label,
                latitude = preset.latitudeApprox,
                longitude = preset.longitudeApprox,
            )
        }
    }

    fun onLocationPermissionDenied() {
        locationJob?.cancel()
        locationJob = null
        _uiState.update {
            it.copy(
                isLocating = false,
                locationFailureReason = LocationFailureReason.PERMISSION_DENIED,
            )
        }
    }

    fun fetchCurrentApproximateLocation() {
        if (_uiState.value.isLocating) return
        _uiState.update { it.copy(isLocating = true, locationFailureReason = null) }
        locationJob?.cancel()
        locationJob = viewModelScope.launch {
            locationProvider.fetchApproximateLocation().fold(
                onSuccess = { fix ->
                    _uiState.update {
                        it.copy(
                            isLocating = false,
                            showAreaSheet = false,
                            areaLabel = fix.areaLabel,
                            latitudeApprox = fix.latitudeApprox,
                            longitudeApprox = fix.longitudeApprox,
                            areaError = false,
                            locationFailureReason = null,
                        )
                    }
                    discoveryPreferencesDataStore.updateArea(
                        areaLabel = fix.areaLabel,
                        latitude = fix.latitudeApprox,
                        longitude = fix.longitudeApprox,
                    )
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLocating = false,
                            locationFailureReason = error.toLocationFailureReason(),
                        )
                    }
                },
            )
        }
    }

    fun submitListing() {
        val state = _uiState.value
        if (state.isSubmitting) return

        val trimmedTitle = state.title.trim()
        val trimmedDesc = state.description.trim()
        val trimmedArea = state.areaLabel.trim()

        val titleError = trimmedTitle.length !in AppConfig.LISTING_TITLE_MIN_LENGTH..AppConfig.LISTING_TITLE_MAX_LENGTH
        val descriptionError = trimmedDesc.length !in AppConfig.LISTING_DESCRIPTION_MIN_LENGTH..AppConfig.LISTING_DESCRIPTION_MAX_LENGTH
        val photosError = state.photos.size !in AppConfig.MIN_LISTING_PHOTOS..AppConfig.MAX_LISTING_PHOTOS
        val areaError = trimmedArea.length !in AppConfig.LISTING_AREA_MIN_LENGTH..AppConfig.LISTING_AREA_MAX_LENGTH ||
            state.latitudeApprox == null ||
            state.longitudeApprox == null

        if (titleError || descriptionError || photosError || areaError) {
            _uiState.update {
                it.copy(
                    titleError = titleError,
                    descriptionError = descriptionError,
                    photosError = photosError,
                    areaError = areaError,
                    submissionError = null,
                    uploadError = null,
                )
            }
            return
        }

        val currentUser = authRepository.currentUser ?: return
        _uiState.update {
            it.copy(
                isSubmitting = true,
                uploadProgress = null,
                submissionError = null,
                uploadError = null,
            )
        }

        val draft = SaveListingDraft(
            title = trimmedTitle,
            description = trimmedDesc,
            categoryId = state.categoryId,
            condition = state.condition,
            areaLabel = trimmedArea,
            latitudeApprox = state.latitudeApprox,
            longitudeApprox = state.longitudeApprox,
            photos = state.photos,
        )

        viewModelScope.launch {
            val publicProfile = profileRepository.observePublicProfile(currentUser.uid).firstOrNull()
            val ownerName = publicProfile?.displayName
                ?: currentUser.displayName?.takeIf { it.isNotBlank() }
                ?: "UPAHAR Neighbor"
            val ownerPhotoUrl = publicProfile?.photoUrl ?: currentUser.photoUrl

            val onProgress: (PhotoUploadProgress) -> Unit = { progress ->
                _uiState.update { it.copy(uploadProgress = progress) }
            }

            if (editingItemId == null) {
                itemRepository.createListing(
                    draft = draft,
                    ownerName = ownerName,
                    ownerPhotoUrl = ownerPhotoUrl,
                    onUploadProgress = onProgress,
                ).fold(
                    onSuccess = { newItemId ->
                        _uiState.update { it.copy(isSubmitting = false, uploadProgress = null) }
                        _events.emit(CreateEditListingEvent.Saved(itemId = newItemId, isEdit = false))
                    },
                    onFailure = { error ->
                        handleSubmitFailure(error)
                    },
                )
            } else {
                itemRepository.updateListing(
                    itemId = editingItemId,
                    draft = draft,
                    existingPhotoUrls = originalPhotoUrls,
                    ownerName = ownerName,
                    ownerPhotoUrl = ownerPhotoUrl,
                    onUploadProgress = onProgress,
                ).fold(
                    onSuccess = {
                        _uiState.update { it.copy(isSubmitting = false, uploadProgress = null) }
                        _events.emit(CreateEditListingEvent.Saved(itemId = editingItemId, isEdit = true))
                    },
                    onFailure = { error ->
                        handleSubmitFailure(error)
                    },
                )
            }
        }
    }

    private fun handleSubmitFailure(error: Throwable) {
        val causes = generateSequence(error) { it.cause }.toList()
        val storageException = causes.filterIsInstance<SupabaseStorageException>().firstOrNull()
        val ioException = causes.filterIsInstance<IOException>().firstOrNull()

        val uploadError: ListingUploadError? = when (storageException) {
            is SupabaseStorageException.NotConfigured -> ListingUploadError.NotConfigured
            is SupabaseStorageException.Unauthenticated -> ListingUploadError.Unauthenticated
            is SupabaseStorageException.PermissionDenied -> ListingUploadError.AccessDenied
            is SupabaseStorageException.RequestFailed -> ListingUploadError.HttpError(storageException.httpCode)
            is SupabaseStorageException.ImageProcessingFailed,
            is SupabaseStorageException.InvalidInput -> ListingUploadError.ImageProcessing
            null -> when {
                ioException != null -> ListingUploadError.Network
                error.javaClass.name.contains("Storage", ignoreCase = true) -> ListingUploadError.Generic
                error.message?.contains("image", ignoreCase = true) == true ||
                    error.message?.contains("webp", ignoreCase = true) == true -> ListingUploadError.ImageProcessing
                else -> null
            }
        }

        if (BuildConfig.DEBUG && storageException != null) {
            val httpStatus = when (storageException) {
                is SupabaseStorageException.Unauthenticated -> storageException.httpCode
                is SupabaseStorageException.PermissionDenied -> storageException.httpCode
                is SupabaseStorageException.RequestFailed -> storageException.httpCode
                else -> null
            }
            val supabaseErrorCode = when (storageException) {
                is SupabaseStorageException.Unauthenticated -> storageException.errorCode
                is SupabaseStorageException.PermissionDenied -> storageException.errorCode
                is SupabaseStorageException.RequestFailed -> storageException.errorCode
                else -> null
            }
            runCatching {
                Log.w(
                    TAG,
                    "Listing photo upload failed: type=${storageException.javaClass.simpleName}, httpStatus=${httpStatus ?: "none"}, errorCode=${supabaseErrorCode ?: "none"}",
                )
            }
        }

        _uiState.update {
            it.copy(
                isSubmitting = false,
                uploadProgress = null,
                uploadError = uploadError,
                submissionError = if (uploadError != null) null else mapThrowableToUserError(error),
            )
        }
    }

    private companion object {
        const val TAG = "CreateEditListingVM"
    }
}
