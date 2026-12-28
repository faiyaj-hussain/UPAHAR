package com.example.feature.debug

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier

/**
 * RELEASE build no-op stub.
 * Ensures the temporary Firebase ID token utility is completely hidden, inaccessible,
 * and excluded from compiled release APKs.
 */
object DebugToolsEntry {
    const val isAvailable: Boolean = false
}

@Composable
fun DebugToolsProfileSection(
    onOpenDebugTools: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Intentionally empty in release builds.
}

@Composable
fun DebugToolsDestination(
    onNavigateBack: () -> Unit,
) {
    LaunchedEffect(Unit) {
        onNavigateBack()
    }
}
