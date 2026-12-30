package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.notifications.UpaharNotificationManager
import com.example.domain.model.NotificationDeepLink
import com.example.domain.repository.AuthSessionState
import com.example.feature.auth.AuthViewModel
import com.example.feature.auth.SplashScreen
import com.example.navigation.AuthNavHost
import com.example.navigation.AuthenticatedNavHost
import com.example.ui.components.rememberAnimationsEnabled
import com.example.ui.components.upaharStateContentTransform
import com.example.ui.theme.UpaharTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val _pendingDeepLink = MutableStateFlow<NotificationDeepLink?>(null)
    private val pendingDeepLink: StateFlow<NotificationDeepLink?> = _pendingDeepLink.asStateFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT,
            ),
        )
        captureDeepLink(intent)
        setContent {
            UpaharTheme {
                UpaharRoot(
                    pendingDeepLinkFlow = pendingDeepLink,
                    onDeepLinkConsumed = { _pendingDeepLink.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureDeepLink(intent)
    }

    private fun captureDeepLink(intent: Intent?) {
        val link = UpaharNotificationManager.extractDeepLink(intent) ?: return
        _pendingDeepLink.value = link
        UpaharNotificationManager.clearDeepLinkExtras(intent)
    }
}

@Composable
private fun UpaharRoot(
    pendingDeepLinkFlow: StateFlow<NotificationDeepLink?>,
    onDeepLinkConsumed: () -> Unit,
    authViewModel: AuthViewModel = hiltViewModel(),
) {
    val sessionState by authViewModel.sessionState.collectAsStateWithLifecycle()
    val pendingDeepLink by pendingDeepLinkFlow.collectAsStateWithLifecycle()
    val animationsEnabled = rememberAnimationsEnabled()

    AnimatedContent(
        targetState = sessionState,
        transitionSpec = { upaharStateContentTransform(animationsEnabled) },
        contentKey = { state ->
            when (state) {
                AuthSessionState.Loading -> "loading"
                AuthSessionState.Unauthenticated -> "unauthenticated"
                is AuthSessionState.Authenticated -> "auth_${state.user.uid}"
            }
        },
        label = "rootSessionTransition",
    ) { state ->
        when (state) {
            AuthSessionState.Loading -> {
                SplashScreen()
            }
            AuthSessionState.Unauthenticated -> {
                AuthNavHost(authViewModel = authViewModel)
            }
            is AuthSessionState.Authenticated -> {
                // Key composition by UID so sign-out or account switch tears down authenticated graph cleanly
                key(state.user.uid) {
                    AuthenticatedNavHost(
                        onSignOut = authViewModel::signOut,
                        pendingDeepLink = pendingDeepLink,
                        onDeepLinkConsumed = onDeepLinkConsumed,
                    )
                }
            }
        }
    }
}
