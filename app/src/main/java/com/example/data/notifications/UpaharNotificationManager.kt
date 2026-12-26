package com.example.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.model.NotificationDeepLink
import kotlin.math.abs

/**
 * Manages the Android notification channel, zero-PII notification posting,
 * and deep-link Intent serialization between FCM and MainActivity.
 */
object UpaharNotificationManager {

    const val CHANNEL_ID = "upahar_activity_updates"
    const val EXTRA_ROUTE = "upahar_route"
    const val EXTRA_ITEM_ID = "upahar_item_id"
    const val EXTRA_REQUEST_ID = "upahar_request_id"

    fun ensureChannelCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notification_channel_description)
        }
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun showNotification(
        context: Context,
        title: String,
        body: String,
        deepLink: NotificationDeepLink?,
    ) {
        ensureChannelCreated(context)
        if (!hasNotificationPermission(context)) return

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (deepLink != null) {
                putExtra(EXTRA_ROUTE, deepLink.route)
                deepLink.itemId?.let { putExtra(EXTRA_ITEM_ID, it) }
                deepLink.requestId?.let { putExtra(EXTRA_REQUEST_ID, it) }
            }
        }

        val requestCode = abs(
            (deepLink?.requestId ?: deepLink?.itemId ?: title).hashCode()
        )
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_gift)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val notificationId = abs((deepLink?.requestId ?: deepLink?.itemId ?: System.currentTimeMillis().toString()).hashCode())
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently; fail quietly
        }
    }

    fun extractDeepLink(intent: Intent?): NotificationDeepLink? {
        val extras = intent?.extras ?: return null
        val route = extras.getString(EXTRA_ROUTE)
            ?: extras.getString("route")
            ?: return null
        val cleanRoute = route.trim()
        if (cleanRoute.isEmpty()) return null
        val itemId = (extras.getString(EXTRA_ITEM_ID) ?: extras.getString("itemId"))
            ?.trim()?.takeIf { it.isNotEmpty() }
        val requestId = (extras.getString(EXTRA_REQUEST_ID) ?: extras.getString("requestId"))
            ?.trim()?.takeIf { it.isNotEmpty() }
        return NotificationDeepLink(
            route = cleanRoute,
            itemId = itemId,
            requestId = requestId,
        )
    }

    fun clearDeepLinkExtras(intent: Intent?) {
        intent?.removeExtra(EXTRA_ROUTE)
        intent?.removeExtra(EXTRA_ITEM_ID)
        intent?.removeExtra(EXTRA_REQUEST_ID)
        intent?.removeExtra("route")
        intent?.removeExtra("itemId")
        intent?.removeExtra("requestId")
    }
}
