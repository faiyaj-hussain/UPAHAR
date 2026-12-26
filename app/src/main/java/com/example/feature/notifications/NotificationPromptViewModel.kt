package com.example.feature.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.NotificationPreferencesDataStore
import com.example.domain.repository.NotificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Coordinates the one-time contextual Android 13+ notification permission prompt
 * shown after a user's first gift request or recipient selection.
 */
@HiltViewModel
class NotificationPromptViewModel @Inject constructor(
    private val preferencesDataStore: NotificationPreferencesDataStore,
    private val notificationRepository: NotificationRepository,
) : ViewModel() {

    val hasDismissedPrompt: StateFlow<Boolean> = preferencesDataStore.hasDismissedNotificationPrompt
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = false,
        )

    fun onPromptDismissed() {
        viewModelScope.launch {
            preferencesDataStore.markNotificationPromptDismissed()
        }
    }

    fun onPermissionGranted() {
        viewModelScope.launch {
            preferencesDataStore.markNotificationPromptDismissed()
            notificationRepository.syncCurrentDeviceToken()
        }
    }
}
