package com.example.core

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PersistableBundle
import android.provider.Settings
import androidx.core.net.toUri
import com.example.domain.model.ContactExchangeRules

/**
 * Zero-permission external app handoff utilities for mutual contact sharing and legal links.
 * Uses strictly ACTION_DIAL, ACTION_SENDTO (smsto:), ACTION_VIEW (https://...),
 * and system ClipboardManager. NEVER requires CALL_PHONE or SEND_SMS permissions.
 */
object ContactIntentLauncher {

    fun launchDialer(context: Context, phoneE164: String): Boolean {
        val uriString = ContactExchangeRules.buildDialUriString(phoneE164) ?: return false
        val intent = Intent(Intent.ACTION_DIAL, uriString.toUri())
        return startSafe(context, intent)
    }

    fun launchSms(context: Context, phoneE164: String, prefilledBody: String? = null): Boolean {
        val uriString = ContactExchangeRules.buildSmsUriString(phoneE164) ?: return false
        val intent = Intent(Intent.ACTION_SENDTO, uriString.toUri()).apply {
            val cleanBody = prefilledBody?.trim().orEmpty()
            if (cleanBody.isNotEmpty()) {
                putExtra("sms_body", cleanBody)
            }
        }
        return startSafe(context, intent)
    }

    /**
     * Launches WhatsApp (or WhatsApp Business / browser fallback) via wa.me deep link.
     * Returns false if no handler is available so the UI can show a helpful fallback message.
     */
    fun launchWhatsApp(context: Context, phoneE164: String, prefilledText: String? = null): Boolean {
        val uriString = ContactExchangeRules.buildWhatsAppUriString(phoneE164, prefilledText)
            ?: return false
        val uri = uriString.toUri()

        val directWhatsApp = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.whatsapp")
        }
        if (directWhatsApp.resolveActivity(context.packageManager) != null) {
            if (startSafe(context, directWhatsApp)) return true
        }

        val businessWhatsApp = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.whatsapp.w4b")
        }
        if (businessWhatsApp.resolveActivity(context.packageManager) != null) {
            if (startSafe(context, businessWhatsApp)) return true
        }

        val browserFallback = Intent(Intent.ACTION_VIEW, uri)
        return startSafe(context, browserFallback)
    }

    fun copyPhoneToClipboard(context: Context, label: String, phoneE164: String): Boolean {
        if (phoneE164.isBlank()) return false
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return false
        val clip = ClipData.newPlainText(label, phoneE164)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        clipboard.setPrimaryClip(clip)
        return true
    }

    fun openAppNotificationSettings(context: Context): Boolean {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                "package:${context.packageName}".toUri(),
            )
        }
        return startSafe(context, intent)
    }

    fun openWebUrl(context: Context, url: String): Boolean {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://")) return false
        val intent = Intent(Intent.ACTION_VIEW, trimmed.toUri())
        return startSafe(context, intent)
    }

    private fun startSafe(context: Context, intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
