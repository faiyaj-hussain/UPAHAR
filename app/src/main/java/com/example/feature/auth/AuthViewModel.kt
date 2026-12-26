package com.example.feature.auth

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.auth.CredentialManagerHelper
import com.example.data.auth.GoogleIdTokenResult
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.AuthSessionState
import com.example.domain.repository.NotificationRepository
import com.example.domain.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class OnboardingUiState(
    val isSigningIn: Boolean = false,
    val errorResType: AuthErrorType? = null,
)

enum class AuthErrorType {
    MISSING_CONFIG,
    GENERIC,
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val notificationRepository: NotificationRepository,
) : ViewModel() {

    val sessionState: StateFlow<AuthSessionState> = authRepository.authState
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = authRepository.currentUser?.let { AuthSessionState.Authenticated(it) }
                ?: AuthSessionState.Loading,
        )

    private val _onboardingState = MutableStateFlow(OnboardingUiState())
    val onboardingState: StateFlow<OnboardingUiState> = _onboardingState.asStateFlow()

    private var attemptedSilentSignIn = false
    private var lastSyncedUid: String? = null

    init {
        viewModelScope.launch {
            authRepository.authState.collectLatest { state ->
                when (state) {
                    is AuthSessionState.Authenticated -> {
                        if (lastSyncedUid != state.user.uid) {
                            lastSyncedUid = state.user.uid
                            notificationRepository.syncCurrentDeviceToken()
                        }
                    }
                    AuthSessionState.Unauthenticated -> {
                        lastSyncedUid = null
                    }
                    AuthSessionState.Loading -> Unit
                }
            }
        }
    }

    fun attemptSilentSignInIfNeeded(context: Context) {
        if (attemptedSilentSignIn || authRepository.currentUser != null) return
        attemptedSilentSignIn = true
        viewModelScope.launch {
            try {
                val idToken = CredentialManagerHelper.attemptSilentGoogleIdToken(context) ?: return@launch
                completeFirebaseSignIn(idToken, silent = true)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Silent check failed quietly; user remains on interactive sign-in screen
            }
        }
    }

    fun onContinueWithGoogleClicked(context: Context) {
        if (_onboardingState.value.isSigningIn) return
        _onboardingState.update { it.copy(isSigningIn = true, errorResType = null) }

        viewModelScope.launch {
            when (val result = CredentialManagerHelper.requestInteractiveGoogleIdToken(context)) {
                is GoogleIdTokenResult.Success -> {
                    completeFirebaseSignIn(result.idToken, silent = false)
                }
                GoogleIdTokenResult.Cancelled -> {
                    _onboardingState.update { it.copy(isSigningIn = false) }
                }
                is GoogleIdTokenResult.MissingConfig -> {
                    _onboardingState.update {
                        it.copy(isSigningIn = false, errorResType = AuthErrorType.MISSING_CONFIG)
                    }
                }
                is GoogleIdTokenResult.Failure -> {
                    _onboardingState.update {
                        it.copy(isSigningIn = false, errorResType = AuthErrorType.GENERIC)
                    }
                }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            val uid = authRepository.currentUser?.uid
            if (!uid.isNullOrBlank()) {
                withContext(NonCancellable) {
                    notificationRepository.clearCurrentDeviceToken(uid)
                }
            }
            lastSyncedUid = null
            authRepository.signOut()
            _onboardingState.value = OnboardingUiState()
        }
    }

    private suspend fun completeFirebaseSignIn(idToken: String, silent: Boolean) {
        val authResult = authRepository.signInWithGoogleIdToken(idToken)
        authResult.fold(
            onSuccess = { user ->
                profileRepository.ensureUserProfileExists(
                    uid = user.uid,
                    defaultDisplayName = user.displayName.orEmpty(),
                    defaultPhotoUrl = user.photoUrl,
                )
                notificationRepository.syncCurrentDeviceToken()
                _onboardingState.update { it.copy(isSigningIn = false, errorResType = null) }
            },
            onFailure = {
                if (!silent) {
                    _onboardingState.update {
                        it.copy(isSigningIn = false, errorResType = AuthErrorType.GENERIC)
                    }
                }
            },
        )
    }
}
