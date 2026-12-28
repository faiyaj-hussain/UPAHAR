package com.example.feature.debug

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

enum class DebugTokenError {
    SIGNED_OUT,
    TOKEN_REFRESH_FAILED,
    TOKEN_PARSE_FAILED,
}

data class DebugTokenUiState(
    val isLoading: Boolean = false,
    val isSignedIn: Boolean = false,
    val firebaseUid: String? = null,
    val metadata: DebugTokenMetadata? = null,
    val hasTokenReady: Boolean = false,
    val error: DebugTokenError? = null,
)

/**
 * Temporary DEBUG-only ViewModel for retrieving a fresh Firebase ID token via getIdToken(true)
 * during the Supabase Storage PoC.
 *
 * Security guarantees:
 * - Lives exclusively in src/debug (not compiled into release builds).
 * - Never prints or logs the raw ID token.
 * - Never writes the token to Firestore, SharedPreferences, DataStore, files, or network endpoints.
 * - Holds the token strictly in volatile memory and clears it on ViewModel cleanup or sign-out.
 */
@HiltViewModel
class DebugTokenViewModel @Inject constructor(
    private val auth: FirebaseAuth,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        DebugTokenUiState(
            isSignedIn = auth.currentUser != null,
            firebaseUid = auth.currentUser?.uid,
        )
    )
    val uiState: StateFlow<DebugTokenUiState> = _uiState.asStateFlow()

    @Volatile
    private var inMemoryIdToken: String? = null

    init {
        if (BuildConfig.DEBUG) {
            refreshFreshIdToken()
        }
    }

    fun refreshFreshIdToken() {
        if (!BuildConfig.DEBUG) return

        val currentUser = auth.currentUser
        if (currentUser == null) {
            inMemoryIdToken = null
            _uiState.value = DebugTokenUiState(
                isLoading = false,
                isSignedIn = false,
                firebaseUid = null,
                metadata = null,
                hasTokenReady = false,
                error = DebugTokenError.SIGNED_OUT,
            )
            return
        }

        val uid = currentUser.uid
        inMemoryIdToken = null
        _uiState.update {
            it.copy(
                isLoading = true,
                isSignedIn = true,
                firebaseUid = uid,
                hasTokenReady = false,
                error = null,
            )
        }

        viewModelScope.launch {
            try {
                val tokenResult = currentUser.getIdToken(true).await()
                val rawToken = tokenResult?.token?.takeIf { it.isNotBlank() }
                if (rawToken == null) {
                    inMemoryIdToken = null
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            metadata = null,
                            hasTokenReady = false,
                            error = DebugTokenError.TOKEN_REFRESH_FAILED,
                        )
                    }
                    return@launch
                }

                val parsed = DebugJwtClaimInspector.inspect(
                    firebaseUid = uid,
                    rawJwt = rawToken,
                )
                parsed.fold(
                    onSuccess = { metadata ->
                        inMemoryIdToken = rawToken
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isSignedIn = true,
                                firebaseUid = uid,
                                metadata = metadata,
                                hasTokenReady = true,
                                error = null,
                            )
                        }
                    },
                    onFailure = {
                        inMemoryIdToken = null
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                metadata = null,
                                hasTokenReady = false,
                                error = DebugTokenError.TOKEN_PARSE_FAILED,
                            )
                        }
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Intentionally never log exception details that could contain auth material.
                inMemoryIdToken = null
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isSignedIn = auth.currentUser != null,
                        firebaseUid = auth.currentUser?.uid,
                        metadata = null,
                        hasTokenReady = false,
                        error = if (auth.currentUser == null) {
                            DebugTokenError.SIGNED_OUT
                        } else {
                            DebugTokenError.TOKEN_REFRESH_FAILED
                        },
                    )
                }
            }
        }
    }

    /**
     * Returns the fresh ID token ONLY when the developer explicitly taps Copy ID Token.
     */
    fun getTokenForExplicitCopy(): String? {
        if (!BuildConfig.DEBUG) return null
        if (auth.currentUser == null) {
            inMemoryIdToken = null
            _uiState.update {
                it.copy(
                    isSignedIn = false,
                    firebaseUid = null,
                    metadata = null,
                    hasTokenReady = false,
                    error = DebugTokenError.SIGNED_OUT,
                )
            }
            return null
        }
        return inMemoryIdToken
    }

    override fun onCleared() {
        inMemoryIdToken = null
        super.onCleared()
    }
}
