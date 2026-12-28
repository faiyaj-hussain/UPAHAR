package com.example.navigation

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation Compose route keys for UPAHAR (M1 + M2).
 */
@Keep
@Serializable
enum class LegalDocType {
    TERMS,
    PRIVACY,
}

@Serializable
sealed interface UpaharRoute {
    // Unauthenticated graph
    @Serializable
    data object Onboarding : UpaharRoute

    @Serializable
    data class LegalDocument(val type: LegalDocType) : UpaharRoute

    // Authenticated 3-tab shell (no Chat tab per PRD)
    @Serializable
    data object Home : UpaharRoute

    @Serializable
    data object Activity : UpaharRoute

    @Serializable
    data object Profile : UpaharRoute

    // M2 Listings & Discovery destinations
    @Serializable
    data object SearchFilters : UpaharRoute

    @Serializable
    data class CreateEditListing(val itemId: String? = null) : UpaharRoute

    @Serializable
    data class GiftDetail(val itemId: String) : UpaharRoute

    // M3 Requests, Selection & Reservation destinations
    @Serializable
    data class RequestGift(val itemId: String) : UpaharRoute

    @Serializable
    data class IncomingRequests(val itemId: String) : UpaharRoute

    // M4 Mutual Consent Contact Exchange & Notifications
    @Serializable
    data class ContactExchange(val requestId: String, val itemId: String) : UpaharRoute

    @Serializable
    data object NotificationSettings : UpaharRoute

    // Profile & M5 Safety sub-screens
    @Serializable
    data object EditProfile : UpaharRoute

    @Serializable
    data object PrivateContactSettings : UpaharRoute

    @Serializable
    data object HelpSafety : UpaharRoute

    @Serializable
    data object BlockedUsers : UpaharRoute

    @Serializable
    data object DeleteAccount : UpaharRoute

    // Temporary DEBUG-only developer utility route (never registered in release builds)
    @Serializable
    data object DebugTools : UpaharRoute
}
