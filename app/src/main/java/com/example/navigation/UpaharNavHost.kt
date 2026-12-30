package com.example.navigation

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.BuildConfig
import com.example.R
import com.example.core.AppConfig
import com.example.data.notifications.UpaharNotificationManager
import com.example.domain.model.NotificationDeepLink
import com.example.feature.debug.DebugToolsDestination
import com.example.feature.debug.DebugToolsEntry
import com.example.feature.activity.ActivityEvent
import com.example.feature.activity.ActivityScreen
import com.example.feature.activity.ActivityViewModel
import com.example.feature.auth.AuthViewModel
import com.example.feature.auth.LegalDocumentScreen
import com.example.feature.auth.OnboardingSignInScreen
import com.example.feature.contact.ContactExchangeScreen
import com.example.feature.home.HomeScreen
import com.example.feature.home.HomeViewModel
import com.example.feature.home.SearchFiltersScreen
import com.example.feature.listing.CreateEditListingEvent
import com.example.feature.listing.CreateEditListingScreen
import com.example.feature.listing.CreateEditListingViewModel
import com.example.feature.listing.GiftDetailEvent
import com.example.feature.listing.GiftDetailScreen
import com.example.feature.listing.GiftDetailViewModel
import com.example.feature.notifications.NotificationPermissionSheet
import com.example.feature.notifications.NotificationPromptViewModel
import com.example.feature.notifications.NotificationSettingsScreen
import com.example.feature.profile.EditProfileScreen
import com.example.feature.profile.HelpSafetyScreen
import com.example.feature.profile.PrivateContactSettingsScreen
import com.example.feature.profile.ProfileEvent
import com.example.feature.profile.ProfileScreen
import com.example.feature.profile.ProfileUiState
import com.example.feature.profile.ProfileViewModel
import com.example.feature.request.IncomingRequestsEvent
import com.example.feature.request.IncomingRequestsScreen
import com.example.feature.request.IncomingRequestsViewModel
import com.example.feature.request.RequestGiftEvent
import com.example.feature.request.RequestGiftScreen
import com.example.feature.request.RequestGiftViewModel
import com.example.feature.safety.BlockedUsersScreen
import com.example.feature.safety.DeleteAccountScreen
import com.example.ui.components.rememberAnimationsEnabled
import com.example.ui.components.upaharNavEnter
import com.example.ui.components.upaharNavExit
import com.example.ui.components.upaharNavPopEnter
import com.example.ui.components.upaharNavPopExit
import com.example.ui.components.upaharTabEnter
import com.example.ui.components.upaharTabExit
import com.example.ui.theme.InkMuted
import com.example.ui.theme.SoftGreen
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

private data class TopLevelTab(
    val route: UpaharRoute,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val TopLevelTabs = listOf(
    TopLevelTab(
        route = UpaharRoute.Home,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_tab_home",
    ),
    TopLevelTab(
        route = UpaharRoute.Activity,
        labelRes = R.string.nav_activity,
        selectedIcon = Icons.Filled.CheckBox,
        unselectedIcon = Icons.Outlined.CheckBox,
        testTag = "nav_tab_activity",
    ),
    TopLevelTab(
        route = UpaharRoute.Profile,
        labelRes = R.string.nav_profile,
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person,
        testTag = "nav_tab_profile",
    ),
)

@Composable
fun AuthNavHost(
    authViewModel: AuthViewModel,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val onboardingState by authViewModel.onboardingState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        authViewModel.attemptSilentSignInIfNeeded(context)
    }

    val animationsEnabled = rememberAnimationsEnabled()

    NavHost(
        navController = navController,
        startDestination = UpaharRoute.Onboarding,
        enterTransition = { upaharNavEnter(animationsEnabled) },
        exitTransition = { upaharNavExit(animationsEnabled) },
        popEnterTransition = { upaharNavPopEnter(animationsEnabled) },
        popExitTransition = { upaharNavPopExit(animationsEnabled) },
        modifier = modifier.fillMaxSize(),
    ) {
        composable<UpaharRoute.Onboarding> {
            OnboardingSignInScreen(
                uiState = onboardingState,
                onContinueWithGoogleClick = {
                    authViewModel.onContinueWithGoogleClicked(context)
                },
                onOpenLegalDocument = { type ->
                    navController.navigate(UpaharRoute.LegalDocument(type))
                },
            )
        }
        composable<UpaharRoute.LegalDocument> { entry ->
            val route = entry.toRoute<UpaharRoute.LegalDocument>()
            LegalDocumentScreen(
                type = route.type,
                onNavigateBack = { navController.popBackStack() },
            )
        }
    }
}

@Composable
fun AuthenticatedNavHost(
    onSignOut: () -> Unit,
    pendingDeepLink: NotificationDeepLink? = null,
    onDeepLinkConsumed: () -> Unit = {},
    modifier: Modifier = Modifier,
    homeViewModel: HomeViewModel = hiltViewModel(),
    activityViewModel: ActivityViewModel = hiltViewModel(),
    profileViewModel: ProfileViewModel = hiltViewModel(),
    notificationPromptViewModel: NotificationPromptViewModel = hiltViewModel(),
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val categories by homeViewModel.categories.collectAsStateWithLifecycle()
    val activityUiState by activityViewModel.uiState.collectAsStateWithLifecycle()
    val activityActionState by activityViewModel.actionState.collectAsStateWithLifecycle()
    val profileUiState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val formState by profileViewModel.formState.collectAsStateWithLifecycle()
    val hasDismissedNotificationPrompt by notificationPromptViewModel.hasDismissedPrompt.collectAsStateWithLifecycle()

    var showNotificationPromptSheet by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            notificationPromptViewModel.onPermissionGranted()
        } else {
            notificationPromptViewModel.onPromptDismissed()
        }
    }

    fun maybePromptNotificationsContextually() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasDismissedNotificationPrompt &&
            !UpaharNotificationManager.hasNotificationPermission(context)
        ) {
            showNotificationPromptSheet = true
        }
    }

    LaunchedEffect(pendingDeepLink) {
        val link = pendingDeepLink ?: return@LaunchedEffect
        when (link.route) {
            NotificationDeepLink.ROUTE_CONTACT_EXCHANGE -> {
                val reqId = link.requestId
                val itemId = link.itemId
                if (!reqId.isNullOrBlank() && !itemId.isNullOrBlank()) {
                    navController.navigate(UpaharRoute.ContactExchange(reqId, itemId)) {
                        launchSingleTop = true
                    }
                } else {
                    navController.navigate(UpaharRoute.Activity) { launchSingleTop = true }
                }
            }
            NotificationDeepLink.ROUTE_INCOMING_REQUESTS -> {
                val itemId = link.itemId
                if (!itemId.isNullOrBlank()) {
                    navController.navigate(UpaharRoute.IncomingRequests(itemId)) {
                        launchSingleTop = true
                    }
                } else {
                    navController.navigate(UpaharRoute.Activity) { launchSingleTop = true }
                }
            }
            NotificationDeepLink.ROUTE_GIFT_DETAIL -> {
                val itemId = link.itemId
                if (!itemId.isNullOrBlank()) {
                    navController.navigate(UpaharRoute.GiftDetail(itemId)) {
                        launchSingleTop = true
                    }
                } else {
                    navController.navigate(UpaharRoute.Activity) { launchSingleTop = true }
                }
            }
            else -> {
                navController.navigate(UpaharRoute.Activity) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
        onDeepLinkConsumed()
    }

    if (showNotificationPromptSheet) {
        NotificationPermissionSheet(
            onAllowClicked = {
                showNotificationPromptSheet = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    notificationPromptViewModel.onPermissionGranted()
                }
            },
            onNotNowClicked = {
                showNotificationPromptSheet = false
                notificationPromptViewModel.onPromptDismissed()
            },
        )
    }

    val profileSavedMsg = stringResource(R.string.edit_profile_saved)
    val contactSavedMsg = stringResource(R.string.contact_settings_saved)
    val contactRemovedMsg = stringResource(R.string.contact_settings_removed)
    val listingPublishedMsg = stringResource(R.string.listing_published_snackbar)
    val listingUpdatedMsg = stringResource(R.string.listing_updated_snackbar)
    val listingRemovedMsg = stringResource(R.string.listing_removed_snackbar)
    val requestSentMsg = stringResource(R.string.request_gift_sent_snackbar)
    val recipientSelectedMsg = stringResource(
        R.string.snackbar_recipient_selected,
        AppConfig.RESERVATION_EXPIRY_HOURS,
    )
    val requestDeclinedMsg = stringResource(R.string.snackbar_request_declined)
    val reservationReleasedMsg = stringResource(R.string.snackbar_reservation_released)
    val requestCancelledMsg = stringResource(R.string.snackbar_request_cancelled)
    val handoffCompletedMsg = stringResource(R.string.snackbar_handoff_completed)
    val reportSubmittedMsg = stringResource(R.string.snackbar_report_submitted)
    val userBlockedMsg = stringResource(R.string.snackbar_user_blocked)

    LaunchedEffect(profileViewModel) {
        profileViewModel.events.collect { event ->
            when (event) {
                ProfileEvent.PublicProfileSaved -> {
                    navController.popBackStack()
                    snackbarHostState.showSnackbar(profileSavedMsg)
                }
                ProfileEvent.PrivateContactSaved -> {
                    navController.popBackStack()
                    snackbarHostState.showSnackbar(contactSavedMsg)
                }
                ProfileEvent.PrivateContactRemoved -> {
                    navController.popBackStack()
                    snackbarHostState.showSnackbar(contactRemovedMsg)
                }
            }
        }
    }

    LaunchedEffect(activityViewModel) {
        activityViewModel.events.collect { event ->
            when (event) {
                ActivityEvent.RequestCancelled -> {
                    homeViewModel.refreshFeed(showFullLoading = false)
                    snackbarHostState.showSnackbar(requestCancelledMsg)
                }
                ActivityEvent.HandoffCompleted -> {
                    homeViewModel.refreshFeed(showFullLoading = false)
                    snackbarHostState.showSnackbar(handoffCompletedMsg)
                }
            }
        }
    }

    val showBottomBar = TopLevelTabs.any { tab ->
        currentDestination?.hasRoute(tab.route::class) == true
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 10.dp,
                    tonalElevation = 0.dp,
                ) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                    ) {
                        TopLevelTabs.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = null,
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = SoftGreen,
                                    unselectedIconColor = InkMuted,
                                    unselectedTextColor = InkMuted,
                                ),
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            }
        },
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        val animationsEnabled = rememberAnimationsEnabled()
        val isTopLevelRoute: (androidx.navigation.NavDestination?) -> Boolean = { dest ->
            TopLevelTabs.any { tab -> dest?.hasRoute(tab.route::class) == true }
        }

        NavHost(
            navController = navController,
            startDestination = UpaharRoute.Home,
            enterTransition = {
                if (isTopLevelRoute(initialState.destination) && isTopLevelRoute(targetState.destination)) {
                    upaharTabEnter(animationsEnabled)
                } else {
                    upaharNavEnter(animationsEnabled)
                }
            },
            exitTransition = {
                if (isTopLevelRoute(initialState.destination) && isTopLevelRoute(targetState.destination)) {
                    upaharTabExit(animationsEnabled)
                } else {
                    upaharNavExit(animationsEnabled)
                }
            },
            popEnterTransition = {
                if (isTopLevelRoute(initialState.destination) && isTopLevelRoute(targetState.destination)) {
                    upaharTabEnter(animationsEnabled)
                } else {
                    upaharNavPopEnter(animationsEnabled)
                }
            },
            popExitTransition = {
                if (isTopLevelRoute(initialState.destination) && isTopLevelRoute(targetState.destination)) {
                    upaharTabExit(animationsEnabled)
                } else {
                    upaharNavPopExit(animationsEnabled)
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            composable<UpaharRoute.Home> {
                HomeScreen(
                    uiState = homeUiState,
                    categories = categories,
                    onOpenSearchFilters = { navController.navigate(UpaharRoute.SearchFilters) },
                    onOpenAreaSheet = homeViewModel::openAreaSheet,
                    onDismissAreaSheet = homeViewModel::dismissAreaSheet,
                    onRequestCurrentLocation = homeViewModel::fetchCurrentApproximateLocation,
                    onLocationPermissionDenied = homeViewModel::onLocationPermissionDenied,
                    onSelectAreaPreset = homeViewModel::selectAreaPreset,
                    onSelectRadius = homeViewModel::selectRadiusFromSheet,
                    onSelectCategory = homeViewModel::selectQuickCategory,
                    onRefresh = { homeViewModel.refreshFeed(showFullLoading = false) },
                    onLoadMore = homeViewModel::loadMore,
                    onResetFilters = homeViewModel::resetFilters,
                    onGiftClick = { itemId -> navController.navigate(UpaharRoute.GiftDetail(itemId)) },
                    onGiveItemClick = { navController.navigate(UpaharRoute.CreateEditListing(itemId = null)) },
                )
            }

            composable<UpaharRoute.SearchFilters> {
                SearchFiltersScreen(
                    initialFilter = homeUiState.filter,
                    categories = categories,
                    onApply = { query, radiusKm, categoryId, condition, sortOrder ->
                        homeViewModel.applySearchFilters(
                            query = query,
                            radiusKm = radiusKm,
                            categoryId = categoryId,
                            condition = condition,
                            sortOrder = sortOrder,
                        )
                        navController.popBackStack()
                    },
                    onNavigateBack = { navController.popBackStack() },
                )
            }

            composable<UpaharRoute.CreateEditListing> {
                val createEditViewModel: CreateEditListingViewModel = hiltViewModel()
                val createEditState by createEditViewModel.uiState.collectAsStateWithLifecycle()
                val createEditCategories by createEditViewModel.categories.collectAsStateWithLifecycle()

                LaunchedEffect(createEditViewModel) {
                    createEditViewModel.events.collect { event ->
                        when (event) {
                            is CreateEditListingEvent.Saved -> {
                                homeViewModel.refreshFeed(showFullLoading = false)
                                if (event.isEdit) {
                                    navController.popBackStack()
                                    snackbarHostState.showSnackbar(listingUpdatedMsg)
                                } else {
                                    navController.navigate(UpaharRoute.GiftDetail(event.itemId)) {
                                        popUpTo<UpaharRoute.CreateEditListing> { inclusive = true }
                                    }
                                    snackbarHostState.showSnackbar(listingPublishedMsg)
                                }
                            }
                        }
                    }
                }

                CreateEditListingScreen(
                    uiState = createEditState,
                    categories = createEditCategories,
                    onTitleChange = createEditViewModel::onTitleChange,
                    onDescriptionChange = createEditViewModel::onDescriptionChange,
                    onCategorySelect = createEditViewModel::onCategorySelect,
                    onConditionSelect = createEditViewModel::onConditionSelect,
                    onPhotosPicked = createEditViewModel::onPhotosPicked,
                    onRemovePhoto = createEditViewModel::onRemovePhoto,
                    onOpenAreaSheet = createEditViewModel::openAreaSheet,
                    onDismissAreaSheet = createEditViewModel::dismissAreaSheet,
                    onRequestCurrentLocation = createEditViewModel::fetchCurrentApproximateLocation,
                    onLocationPermissionDenied = createEditViewModel::onLocationPermissionDenied,
                    onSelectAreaPreset = createEditViewModel::selectAreaPreset,
                    onSubmit = createEditViewModel::submitListing,
                    onNavigateBack = { navController.popBackStack() },
                )
            }

            composable<UpaharRoute.GiftDetail> {
                val detailViewModel: GiftDetailViewModel = hiltViewModel()
                val detailState by detailViewModel.uiState.collectAsStateWithLifecycle()
                val actionState by detailViewModel.actionState.collectAsStateWithLifecycle()

                LaunchedEffect(detailViewModel) {
                    detailViewModel.events.collect { event ->
                        when (event) {
                            GiftDetailEvent.ListingRemoved -> {
                                homeViewModel.refreshFeed(showFullLoading = false)
                                navController.popBackStack()
                                snackbarHostState.showSnackbar(listingRemovedMsg)
                            }
                            GiftDetailEvent.RequestCancelled -> {
                                homeViewModel.refreshFeed(showFullLoading = false)
                                snackbarHostState.showSnackbar(requestCancelledMsg)
                            }
                            GiftDetailEvent.HandoffCompleted -> {
                                homeViewModel.refreshFeed(showFullLoading = false)
                                snackbarHostState.showSnackbar(handoffCompletedMsg)
                            }
                            GiftDetailEvent.ReportSubmitted -> {
                                snackbarHostState.showSnackbar(reportSubmittedMsg)
                            }
                            GiftDetailEvent.UserBlocked -> {
                                homeViewModel.refreshFeed(showFullLoading = false)
                                navController.popBackStack()
                                snackbarHostState.showSnackbar(userBlockedMsg)
                            }
                        }
                    }
                }

                GiftDetailScreen(
                    uiState = detailState,
                    actionState = actionState,
                    onRetry = detailViewModel::retry,
                    onEditClick = { itemId ->
                        navController.navigate(UpaharRoute.CreateEditListing(itemId = itemId))
                    },
                    onConfirmSoftRemove = detailViewModel::confirmSoftRemove,
                    onRequestGiftClick = { itemId ->
                        navController.navigate(UpaharRoute.RequestGift(itemId = itemId))
                    },
                    onReviewRequestsClick = { itemId ->
                        navController.navigate(UpaharRoute.IncomingRequests(itemId = itemId))
                    },
                    onOpenContactExchange = { requestId, itemId ->
                        navController.navigate(
                            UpaharRoute.ContactExchange(requestId = requestId, itemId = itemId)
                        )
                    },
                    onCancelOwnRequest = detailViewModel::cancelOwnRequest,
                    onConfirmHandoff = detailViewModel::confirmHandoff,
                    onSubmitReport = detailViewModel::submitReport,
                    onBlockOwner = detailViewModel::blockOwner,
                    onOpenBlockedUsers = {
                        navController.navigate(UpaharRoute.BlockedUsers)
                    },
                    onNavigateBack = { navController.popBackStack() },
                )
            }

            composable<UpaharRoute.RequestGift> {
                val requestViewModel: RequestGiftViewModel = hiltViewModel()
                val loadState by requestViewModel.loadState.collectAsStateWithLifecycle()
                val requestFormState by requestViewModel.formState.collectAsStateWithLifecycle()

                LaunchedEffect(requestViewModel) {
                    requestViewModel.events.collect { event ->
                        when (event) {
                            RequestGiftEvent.RequestSent -> {
                                navController.popBackStack()
                                maybePromptNotificationsContextually()
                                snackbarHostState.showSnackbar(requestSentMsg)
                            }
                        }
                    }
                }

                RequestGiftScreen(
                    loadState = loadState,
                    formState = requestFormState,
                    onNoteChange = requestViewModel::onNoteChanged,
                    onSubmit = requestViewModel::submitRequest,
                    onRetry = requestViewModel::retry,
                    onNavigateBack = { navController.popBackStack() },
                )
            }

            composable<UpaharRoute.IncomingRequests> {
                val incomingViewModel: IncomingRequestsViewModel = hiltViewModel()
                val incomingState by incomingViewModel.uiState.collectAsStateWithLifecycle()
                val incomingActionState by incomingViewModel.actionState.collectAsStateWithLifecycle()

                LaunchedEffect(incomingViewModel) {
                    incomingViewModel.events.collect { event ->
                        when (event) {
                            IncomingRequestsEvent.RecipientSelected -> {
                                homeViewModel.refreshFeed(showFullLoading = false)
                                maybePromptNotificationsContextually()
                                snackbarHostState.showSnackbar(recipientSelectedMsg)
                            }
                            IncomingRequestsEvent.RequestDeclined -> {
                                snackbarHostState.showSnackbar(requestDeclinedMsg)
                            }
                            IncomingRequestsEvent.ReservationReleased -> {
                                homeViewModel.refreshFeed(showFullLoading = false)
                                snackbarHostState.showSnackbar(reservationReleasedMsg)
                            }
                            IncomingRequestsEvent.HandoffCompleted -> {
                                homeViewModel.refreshFeed(showFullLoading = false)
                                snackbarHostState.showSnackbar(handoffCompletedMsg)
                            }
                            IncomingRequestsEvent.ReportSubmitted -> {
                                snackbarHostState.showSnackbar(reportSubmittedMsg)
                            }
                            IncomingRequestsEvent.UserBlocked -> {
                                homeViewModel.refreshFeed(showFullLoading = false)
                                snackbarHostState.showSnackbar(userBlockedMsg)
                            }
                        }
                    }
                }

                IncomingRequestsScreen(
                    uiState = incomingState,
                    actionState = incomingActionState,
                    onSelectRecipient = incomingViewModel::selectRecipient,
                    onDeclineRequest = incomingViewModel::declineRequest,
                    onOpenContactExchange = { requestId, itemId ->
                        navController.navigate(
                            UpaharRoute.ContactExchange(requestId = requestId, itemId = itemId)
                        )
                    },
                    onReleaseReservation = incomingViewModel::releaseReservation,
                    onConfirmHandoff = incomingViewModel::confirmHandoff,
                    onSubmitReport = incomingViewModel::submitReport,
                    onBlockRequester = incomingViewModel::blockRequester,
                    onRetry = incomingViewModel::retry,
                    onNavigateBack = { navController.popBackStack() },
                )
            }

            composable<UpaharRoute.ContactExchange> {
                ContactExchangeScreen(
                    onBack = { navController.popBackStack() },
                    onOpenPrivateContactSettings = {
                        profileViewModel.clearFormErrors()
                        navController.navigate(UpaharRoute.PrivateContactSettings)
                    },
                    onUserBlocked = {
                        homeViewModel.refreshFeed(showFullLoading = false)
                        navController.popBackStack()
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(userBlockedMsg)
                        }
                    },
                )
            }

            composable<UpaharRoute.NotificationSettings> {
                NotificationSettingsScreen(
                    onBack = { navController.popBackStack() },
                )
            }

            composable<UpaharRoute.Activity> {
                ActivityScreen(
                    uiState = activityUiState,
                    actionState = activityActionState,
                    onRetry = activityViewModel::retry,
                    onOpenGiftDetail = { itemId ->
                        navController.navigate(UpaharRoute.GiftDetail(itemId))
                    },
                    onReviewRequests = { itemId ->
                        navController.navigate(UpaharRoute.IncomingRequests(itemId))
                    },
                    onOpenContactExchange = { requestId, itemId ->
                        navController.navigate(
                            UpaharRoute.ContactExchange(requestId = requestId, itemId = itemId)
                        )
                    },
                    onConfirmHandoff = activityViewModel::confirmHandoff,
                    onCancelMyRequest = activityViewModel::cancelMyRequest,
                    onGiveItemClick = {
                        navController.navigate(UpaharRoute.CreateEditListing(itemId = null))
                    },
                    onExploreGiftsClick = {
                        navController.navigate(UpaharRoute.Home) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }

            composable<UpaharRoute.Profile> {
                ProfileScreen(
                    uiState = profileUiState,
                    onRetry = profileViewModel::retryLoad,
                    onEditPublicProfile = {
                        profileViewModel.clearFormErrors()
                        navController.navigate(UpaharRoute.EditProfile)
                    },
                    onUpdatePrivateContact = {
                        profileViewModel.clearFormErrors()
                        navController.navigate(UpaharRoute.PrivateContactSettings)
                    },
                    onOpenNotifications = {
                        navController.navigate(UpaharRoute.NotificationSettings)
                    },
                    onOpenBlockedUsers = {
                        navController.navigate(UpaharRoute.BlockedUsers)
                    },
                    onOpenHelpSafety = {
                        navController.navigate(UpaharRoute.HelpSafety)
                    },
                    onOpenDeleteAccount = {
                        navController.navigate(UpaharRoute.DeleteAccount)
                    },
                    onSignOutConfirmed = onSignOut,
                    onOpenDebugTools = {
                        if (BuildConfig.DEBUG && DebugToolsEntry.isAvailable) {
                            navController.navigate(UpaharRoute.DebugTools)
                        }
                    },
                )
            }

            composable<UpaharRoute.EditProfile> {
                val loadedProfile = (profileUiState as? ProfileUiState.Loaded)?.profile
                EditProfileScreen(
                    profile = loadedProfile,
                    formState = formState,
                    onSave = profileViewModel::savePublicProfile,
                    onNavigateBack = { navController.popBackStack() },
                )
            }

            composable<UpaharRoute.PrivateContactSettings> {
                val loadedContact = (profileUiState as? ProfileUiState.Loaded)?.privateContact
                PrivateContactSettingsScreen(
                    privateContact = loadedContact,
                    formState = formState,
                    onSaveContact = profileViewModel::savePrivateContact,
                    onRemoveContact = profileViewModel::removePrivateContact,
                    onNavigateBack = { navController.popBackStack() },
                )
            }

            composable<UpaharRoute.HelpSafety> {
                HelpSafetyScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenBlockedUsers = {
                        navController.navigate(UpaharRoute.BlockedUsers)
                    },
                    onOpenDeleteAccount = {
                        navController.navigate(UpaharRoute.DeleteAccount)
                    },
                    onOpenLegalDocument = { type ->
                        navController.navigate(UpaharRoute.LegalDocument(type))
                    },
                )
            }

            composable<UpaharRoute.LegalDocument> { entry ->
                val route = entry.toRoute<UpaharRoute.LegalDocument>()
                LegalDocumentScreen(
                    type = route.type,
                    onNavigateBack = { navController.popBackStack() },
                )
            }

            composable<UpaharRoute.BlockedUsers> {
                BlockedUsersScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onUnblocked = {
                        homeViewModel.refreshFeed(showFullLoading = false)
                    },
                )
            }

            composable<UpaharRoute.DeleteAccount> {
                DeleteAccountScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onAccountDeleted = onSignOut,
                )
            }

            if (BuildConfig.DEBUG && DebugToolsEntry.isAvailable) {
                composable<UpaharRoute.DebugTools> {
                    DebugToolsDestination(
                        onNavigateBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}
