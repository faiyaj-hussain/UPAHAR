package com.example.domain.model

/**
 * Per-user notification preferences stored at users/{uid}/settings/notifications.
 */
data class NotificationPreferences(
    val newGiftRequestsEnabled: Boolean = true,
    val contactConsentUpdatesEnabled: Boolean = true,
    val updatedAtEpochMillis: Long? = null,
)

/**
 * Non-PII navigation payload attached to FCM notifications and tapped notification intents.
 */
data class NotificationDeepLink(
    val route: String,
    val itemId: String? = null,
    val requestId: String? = null,
) {
    companion object {
        const val ROUTE_INCOMING_REQUESTS = "incoming_requests"
        const val ROUTE_CONTACT_EXCHANGE = "contact_exchange"
        const val ROUTE_GIFT_DETAIL = "gift_detail"
        const val ROUTE_ACTIVITY = "activity"
    }
}
