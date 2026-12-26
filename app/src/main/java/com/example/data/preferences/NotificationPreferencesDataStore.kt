package com.example.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local DataStore for non-sensitive notification client state:
 * - Stable per-installation deviceId (used as users/{uid}/devices/{deviceId} document ID)
 * - Whether the user dismissed the contextual Android 13+ notification permission prompt
 */
@Singleton
class NotificationPreferencesDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val hasDismissedNotificationPrompt: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_PROMPT_DISMISSED] ?: false
    }

    suspend fun getOrCreateDeviceId(): String {
        val existing = dataStore.data.first()[KEY_DEVICE_ID]
        if (!existing.isNullOrBlank()) return existing
        val generated = "dev_" + UUID.randomUUID().toString().replace("-", "")
        dataStore.edit { prefs ->
            if (prefs[KEY_DEVICE_ID].isNullOrBlank()) {
                prefs[KEY_DEVICE_ID] = generated
            }
        }
        return dataStore.data.first()[KEY_DEVICE_ID] ?: generated
    }

    suspend fun getStoredDeviceId(): String? = dataStore.data.first()[KEY_DEVICE_ID]

    suspend fun markNotificationPromptDismissed() {
        dataStore.edit { prefs ->
            prefs[KEY_PROMPT_DISMISSED] = true
        }
    }

    private companion object {
        val KEY_DEVICE_ID = stringPreferencesKey("upahar_device_id")
        val KEY_PROMPT_DISMISSED = booleanPreferencesKey("upahar_notif_prompt_dismissed")
    }
}
