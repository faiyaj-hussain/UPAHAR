package com.example.ui.components

import android.animation.ValueAnimator
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

object UpaharMotion {
    const val CHIP_MS = 180
    const val STATE_MS = 200
    const val NAV_MS = 240
    const val TAB_MS = 160
}

/**
 * Checks whether Android system animator duration scale is enabled.
 * When disabled in Accessibility / Developer Options, UPAHAR disables motion cleanly.
 */
@Composable
fun rememberAnimationsEnabled(): Boolean {
    if (LocalInspectionMode.current) return false
    val context = LocalContext.current
    return remember(context) {
        try {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
            val animatorsEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ValueAnimator.areAnimatorsEnabled()
            } else {
                true
            }
            scale > 0f && animatorsEnabled
        } catch (_: Throwable) {
            true
        }
    }
}

/**
 * Subtle tactile press scale for buttons, cards, and interactive pills.
 * Automatically becomes a no-op when system animations are disabled.
 */
fun Modifier.upaharPressScale(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
): Modifier = composed {
    val animationsEnabled = rememberAnimationsEnabled()
    if (!animationsEnabled || !enabled) {
        this
    } else {
        val isPressed by interactionSource.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (isPressed) pressedScale else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "upaharPressScale",
        )
        this.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    }
}

fun upaharNavEnter(animationsEnabled: Boolean): EnterTransition {
    if (!animationsEnabled) return EnterTransition.None
    return fadeIn(
        animationSpec = tween(durationMillis = UpaharMotion.NAV_MS, easing = FastOutSlowInEasing),
    ) + slideInHorizontally(
        animationSpec = tween(durationMillis = UpaharMotion.NAV_MS, easing = FastOutSlowInEasing),
        initialOffsetX = { fullWidth -> (fullWidth * 0.06f).toInt() },
    )
}

fun upaharNavExit(animationsEnabled: Boolean): ExitTransition {
    if (!animationsEnabled) return ExitTransition.None
    return fadeOut(
        animationSpec = tween(durationMillis = UpaharMotion.NAV_MS, easing = FastOutSlowInEasing),
    ) + slideOutHorizontally(
        animationSpec = tween(durationMillis = UpaharMotion.NAV_MS, easing = FastOutSlowInEasing),
        targetOffsetX = { fullWidth -> -(fullWidth * 0.04f).toInt() },
    )
}

fun upaharNavPopEnter(animationsEnabled: Boolean): EnterTransition {
    if (!animationsEnabled) return EnterTransition.None
    return fadeIn(
        animationSpec = tween(durationMillis = UpaharMotion.NAV_MS, easing = FastOutSlowInEasing),
    ) + slideInHorizontally(
        animationSpec = tween(durationMillis = UpaharMotion.NAV_MS, easing = FastOutSlowInEasing),
        initialOffsetX = { fullWidth -> -(fullWidth * 0.04f).toInt() },
    )
}

fun upaharNavPopExit(animationsEnabled: Boolean): ExitTransition {
    if (!animationsEnabled) return ExitTransition.None
    return fadeOut(
        animationSpec = tween(durationMillis = UpaharMotion.NAV_MS, easing = FastOutSlowInEasing),
    ) + slideOutHorizontally(
        animationSpec = tween(durationMillis = UpaharMotion.NAV_MS, easing = FastOutSlowInEasing),
        targetOffsetX = { fullWidth -> (fullWidth * 0.06f).toInt() },
    )
}

fun upaharTabEnter(animationsEnabled: Boolean): EnterTransition {
    if (!animationsEnabled) return EnterTransition.None
    return fadeIn(
        animationSpec = tween(durationMillis = UpaharMotion.TAB_MS, easing = FastOutSlowInEasing),
    )
}

fun upaharTabExit(animationsEnabled: Boolean): ExitTransition {
    if (!animationsEnabled) return ExitTransition.None
    return fadeOut(
        animationSpec = tween(durationMillis = UpaharMotion.TAB_MS, easing = FastOutSlowInEasing),
    )
}

fun upaharStateContentTransform(animationsEnabled: Boolean): ContentTransform {
    return if (!animationsEnabled) {
        EnterTransition.None togetherWith ExitTransition.None
    } else {
        fadeIn(
            animationSpec = tween(durationMillis = UpaharMotion.STATE_MS, easing = FastOutSlowInEasing),
        ) togetherWith fadeOut(
            animationSpec = tween(durationMillis = UpaharMotion.STATE_MS / 2, easing = FastOutSlowInEasing),
        )
    }
}

fun <T> upaharColorSpec(animationsEnabled: Boolean, durationMillis: Int = UpaharMotion.CHIP_MS) =
    if (animationsEnabled) {
        tween<T>(durationMillis = durationMillis, easing = FastOutSlowInEasing)
    } else {
        snap<T>()
    }
