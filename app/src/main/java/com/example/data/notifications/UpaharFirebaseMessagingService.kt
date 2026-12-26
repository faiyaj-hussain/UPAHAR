package com.example.data.notifications

import com.example.R
import com.example.domain.model.NotificationDeepLink
import com.example.domain.repository.NotificationRepository
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Handles FCM token refresh and foreground/data push notifications for UPAHAR.
 * Push payloads contain strictly non-PII event metadata and deep-link routing IDs.
 */
@AndroidEntryPoint
class UpaharFirebaseMessagingService : FirebaseMessagingService() {

    @Inject
    lateinit var notificationRepository: NotificationRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        serviceScope.launch {
            notificationRepository.saveDeviceToken(token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val title = message.notification?.title
            ?: data["title"]
            ?: getString(R.string.app_name)
        val body = message.notification?.body
            ?: data["body"]
            ?: getString(R.string.notification_default_body)

        val route = data["route"]?.trim()?.takeIf { it.isNotEmpty() }
            ?: NotificationDeepLink.ROUTE_ACTIVITY
        val deepLink = NotificationDeepLink(
            route = route,
            itemId = data["itemId"]?.trim()?.takeIf { it.isNotEmpty() },
            requestId = data["requestId"]?.trim()?.takeIf { it.isNotEmpty() },
        )

        UpaharNotificationManager.showNotification(
            context = applicationContext,
            title = title,
            body = body,
            deepLink = deepLink,
        )
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
