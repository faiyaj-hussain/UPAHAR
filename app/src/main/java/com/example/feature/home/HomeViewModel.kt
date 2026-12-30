package com.example.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppConfig
import com.example.core.UserFacingError
import com.example.core.mapThrowableToUserError
import com.example.data.location.LocationFailureReason
import com.example.data.location.LocationProvider
import com.example.data.location.toLocationFailureReason
import com.example.data.preferences.AreaPreset
import com.example.data.preferences.DiscoveryPreferences
import com.example.data.preferences.DiscoveryPreferencesDataStore
import com.example.domain.model.DiscoveredGiftItem
import com.example.domain.model.DiscoveryFilter
import com.example.domain.model.DiscoverySortOrder
import com.example.domain.model.GiftCategory
import com.example.domain.model.GiftItem
import com.example.domain.model.ItemCondition
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.AuthSessionState
import com.example.domain.repository.CategoryRepository
import com.example.domain.repository.ItemRepository
import com.example.domain.repository.SafetyRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface HomeFeedState {
    data object Loading : HomeFeedState
    data class Loaded(
        val items: List<DiscoveredGiftItem>,
        val visibleCount: Int,
        val isRefreshing: Boolean = false,
    ) : HomeFeedState {
        val visibleItems: List<DiscoveredGiftItem>
            get() = items.take(visibleCount)
        val hasMore: Boolean
            get() = items.size > visibleCount
    }
    data class Error(val error: UserFacingError) : HomeFeedState
}

data class HomeUiState(
    val filter: DiscoveryFilter = DiscoveryFilter(),
    val feedState: HomeFeedState = HomeFeedState.Loading,
    val isLocating: Boolean = false,
    val locationFailureReason: LocationFailureReason? = null,
    val showAreaSheet: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val itemRepository: ItemRepository,
    private val categoryRepository: CategoryRepository,
    private val safetyRepository: SafetyRepository,
    private val discoveryPreferencesDataStore: DiscoveryPreferencesDataStore,
    private val locationProvider: LocationProvider,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    val categories: StateFlow<List<GiftCategory>> = authRepository.authState
        .flatMapLatest { session ->
            if (session is AuthSessionState.Authenticated) {
                categoryRepository.observeActiveCategories()
            } else {
                flowOf(GiftCategory.DefaultCatalog)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = GiftCategory.DefaultCatalog,
        )

    val myGifts: StateFlow<List<GiftItem>> = authRepository.authState
        .flatMapLatest { session ->
            if (session is AuthSessionState.Authenticated) {
                itemRepository.observeOwnerItems(session.user.uid)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList(),
        )

    private var latestPreferences = DiscoveryPreferences()
    private var isSignedIn = false
    private var latestBlockedUserIds: Set<String> = emptySet()
    private var rawFetchedItems: List<DiscoveredGiftItem> = emptyList()
    private var locationJob: Job? = null

    init {
        viewModelScope.launch {
            discoveryPreferencesDataStore.preferences.collect { prefs ->
                latestPreferences = prefs
                val updatedFilter = _uiState.value.filter.copy(
                    centerLat = prefs.latitudeApprox,
                    centerLng = prefs.longitudeApprox,
                    areaLabel = prefs.areaLabel,
                    radiusKm = prefs.radiusKm,
                )
                val filterChanged = updatedFilter != _uiState.value.filter
                _uiState.update { it.copy(filter = updatedFilter) }
                if (isSignedIn && (filterChanged || _uiState.value.feedState is HomeFeedState.Loading)) {
                    refreshFeed(showFullLoading = _uiState.value.feedState !is HomeFeedState.Loaded)
                }
            }
        }

        viewModelScope.launch {
            authRepository.authState
                .distinctUntilChangedBy { (it as? AuthSessionState.Authenticated)?.user?.uid }
                .collect { session ->
                    isSignedIn = session is AuthSessionState.Authenticated
                    if (isSignedIn) {
                        refreshFeed(showFullLoading = true)
                    } else {
                        rawFetchedItems = emptyList()
                        latestBlockedUserIds = emptySet()
                        _uiState.value = HomeUiState()
                    }
                }
        }

        viewModelScope.launch {
            authRepository.authState
                .flatMapLatest { session ->
                    if (session is AuthSessionState.Authenticated) {
                        safetyRepository.observeBlockedUserIds(session.user.uid)
                    } else {
                        flowOf(emptySet())
                    }
                }
                .collect { blockedIds ->
                    latestBlockedUserIds = blockedIds
                    val current = _uiState.value.feedState
                    if (current is HomeFeedState.Loaded) {
                        val filtered = rawFetchedItems.filterNot { it.item.ownerId in blockedIds }
                        _uiState.update { state ->
                            state.copy(
                                feedState = current.copy(items = filtered),
                            )
                        }
                    }
                }
        }
    }

    fun refreshFeed(showFullLoading: Boolean = false) {
        if (!isSignedIn) return
        val currentFeed = _uiState.value.feedState
        _uiState.update { state ->
            state.copy(
                feedState = when {
                    !showFullLoading && currentFeed is HomeFeedState.Loaded ->
                        currentFeed.copy(isRefreshing = true)
                    else -> HomeFeedState.Loading
                }
            )
        }
        val activeFilter = _uiState.value.filter
        viewModelScope.launch {
            val result = itemRepository.fetchNearbyItems(activeFilter)
            result.fold(
                onSuccess = { items ->
                    rawFetchedItems = items
                    val visible = items.filterNot { it.item.ownerId in latestBlockedUserIds }
                    _uiState.update { state ->
                        state.copy(
                            feedState = HomeFeedState.Loaded(
                                items = visible,
                                visibleCount = AppConfig.FEED_PAGE_SIZE,
                                isRefreshing = false,
                            )
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update { state ->
                        state.copy(
                            feedState = HomeFeedState.Error(mapThrowableToUserError(error)),
                        )
                    }
                },
            )
        }
    }

    fun loadMore() {
        val current = _uiState.value.feedState as? HomeFeedState.Loaded ?: return
        if (!current.hasMore) return
        _uiState.update { state ->
            state.copy(
                feedState = current.copy(
                    visibleCount = (current.visibleCount + AppConfig.FEED_PAGE_SIZE)
                        .coerceAtMost(current.items.size),
                )
            )
        }
    }

    fun selectQuickCategory(categoryId: String?) {
        if (_uiState.value.filter.categoryId == categoryId) return
        _uiState.update { state ->
            state.copy(filter = state.filter.copy(categoryId = categoryId))
        }
        refreshFeed(showFullLoading = false)
    }

    fun applySearchFilters(
        query: String,
        radiusKm: Int?,
        categoryId: String?,
        condition: ItemCondition?,
        sortOrder: DiscoverySortOrder,
    ) {
        _uiState.update { state ->
            state.copy(
                filter = state.filter.copy(
                    query = query.trim(),
                    radiusKm = radiusKm,
                    categoryId = categoryId,
                    condition = condition,
                    sortOrder = sortOrder,
                )
            )
        }
        viewModelScope.launch {
            discoveryPreferencesDataStore.updateRadiusKm(radiusKm)
        }
        refreshFeed(showFullLoading = false)
    }

    fun resetFilters() {
        _uiState.update { state ->
            state.copy(
                filter = state.filter.copy(
                    query = "",
                    categoryId = null,
                    condition = null,
                    sortOrder = DiscoverySortOrder.NEAREST,
                    radiusKm = AppConfig.DEFAULT_RADIUS_KM,
                )
            )
        }
        viewModelScope.launch {
            discoveryPreferencesDataStore.updateRadiusKm(AppConfig.DEFAULT_RADIUS_KM)
        }
        refreshFeed(showFullLoading = false)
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
                locationFailureReason = null,
                filter = it.filter.copy(
                    areaLabel = preset.label,
                    centerLat = preset.latitudeApprox,
                    centerLng = preset.longitudeApprox,
                ),
            )
        }
        viewModelScope.launch {
            discoveryPreferencesDataStore.updateArea(
                areaLabel = preset.label,
                latitude = preset.latitudeApprox,
                longitude = preset.longitudeApprox,
            )
        }
        refreshFeed(showFullLoading = false)
    }

    fun selectRadiusFromSheet(radiusKm: Int?) {
        _uiState.update {
            it.copy(
                filter = it.filter.copy(radiusKm = radiusKm),
            )
        }
        viewModelScope.launch {
            discoveryPreferencesDataStore.updateRadiusKm(radiusKm)
        }
        refreshFeed(showFullLoading = false)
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
            val result = locationProvider.fetchApproximateLocation()
            result.fold(
                onSuccess = { fix ->
                    _uiState.update {
                        it.copy(
                            isLocating = false,
                            showAreaSheet = false,
                            locationFailureReason = null,
                            filter = it.filter.copy(
                                areaLabel = fix.areaLabel,
                                centerLat = fix.latitudeApprox,
                                centerLng = fix.longitudeApprox,
                            ),
                        )
                    }
                    discoveryPreferencesDataStore.updateArea(
                        areaLabel = fix.areaLabel,
                        latitude = fix.latitudeApprox,
                        longitude = fix.longitudeApprox,
                    )
                    refreshFeed(showFullLoading = false)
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
}
