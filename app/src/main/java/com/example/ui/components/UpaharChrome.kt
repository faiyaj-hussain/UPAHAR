package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.CardShadow
import com.example.ui.theme.CardShadowAmbient
import com.example.ui.theme.CardShape
import com.example.ui.theme.OutlineStrong
import com.example.ui.theme.PillShape
import com.example.ui.theme.ScrimDark
import com.example.ui.theme.SheetTopShape
import com.example.ui.theme.UpaharDimens

/**
 * Shared top app bar used across every non-tab screen in UPAHAR.
 * Clean Canvas background, Bold title, 48dp navigation icon, and consistent insets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpaharTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onNavigateBack: (() -> Unit)? = null,
    backEnabled: Boolean = true,
    backTestTag: String? = null,
    navigationIcon: ImageVector = Icons.AutoMirrored.Rounded.ArrowBack,
    navigationContentDescription: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    containerColor: Color = MaterialTheme.colorScheme.background,
    contentColor: Color = MaterialTheme.colorScheme.onBackground,
) {
    CenterAlignedTopAppBar(
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            if (onNavigateBack != null) {
                IconButton(
                    onClick = onNavigateBack,
                    enabled = backEnabled,
                    modifier = if (backTestTag != null) {
                        Modifier.testTag(backTestTag)
                    } else {
                        Modifier
                    },
                ) {
                    Icon(
                        imageVector = navigationIcon,
                        contentDescription = navigationContentDescription
                            ?: stringResource(R.string.action_back),
                        tint = contentColor,
                    )
                }
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = containerColor,
            scrolledContainerColor = containerColor,
            navigationIconContentColor = contentColor,
            titleContentColor = contentColor,
            actionIconContentColor = contentColor,
        ),
        modifier = modifier,
    )
}

/**
 * Unified UPAHAR white card surface:
 * - Pure SurfaceWhite (#FFFFFF) fill with 20dp corners
 * - Subtle soft shadow on the #F7F9F6 Canvas
 * - Zero 1dp outline by default; borders appear ONLY when [selected] = true or explicit [border] is supplied.
 */
@Composable
fun UpaharCard(
    modifier: Modifier = Modifier,
    shape: Shape = CardShape,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    selected: Boolean = false,
    border: BorderStroke? = if (selected) {
        BorderStroke(UpaharDimens.SelectionBorderWidth, MaterialTheme.colorScheme.primary)
    } else {
        null
    },
    elevation: Dp = UpaharDimens.CardShadowElevation,
    contentPadding: PaddingValues = PaddingValues(UpaharDimens.CardPadding),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shadowModifier = if (elevation > 0.dp) {
        Modifier.shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = CardShadowAmbient,
            spotColor = CardShadow,
        )
    } else {
        Modifier
    }

    Surface(
        shape = shape,
        color = containerColor,
        tonalElevation = UpaharDimens.CardTonalElevation,
        border = border,
        modifier = modifier.then(shadowModifier),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content,
        )
    }
}

/**
 * Clickable overload of [UpaharCard] preserving 20dp radius, subtle shadow, and ripple feedback.
 */
@Composable
fun UpaharCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CardShape,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    selected: Boolean = false,
    border: BorderStroke? = if (selected) {
        BorderStroke(UpaharDimens.SelectionBorderWidth, MaterialTheme.colorScheme.primary)
    } else {
        null
    },
    elevation: Dp = UpaharDimens.CardShadowElevation,
    contentPadding: PaddingValues = PaddingValues(UpaharDimens.CardPadding),
    content: @Composable ColumnScope.() -> Unit,
) {
    val interactionSource = androidx.compose.runtime.remember {
        androidx.compose.foundation.interaction.MutableInteractionSource()
    }
    val shadowModifier = if (elevation > 0.dp) {
        Modifier.shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = CardShadowAmbient,
            spotColor = CardShadow,
        )
    } else {
        Modifier
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = shape,
        color = containerColor,
        tonalElevation = UpaharDimens.CardTonalElevation,
        border = border,
        modifier = modifier
            .upaharPressScale(
                interactionSource = interactionSource,
                enabled = enabled,
                pressedScale = 0.985f,
            )
            .then(shadowModifier),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content,
        )
    }
}

/**
 * Fixed bottom action container for form, filter, and detail screens.
 * Stays cleanly above both the software keyboard (IME) and the system navigation bar.
 */
@Composable
fun UpaharBottomActionBar(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        color = containerColor,
        tonalElevation = UpaharDimens.CardTonalElevation,
        shadowElevation = 8.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(
                    horizontal = UpaharDimens.ScreenHorizontalPadding,
                    vertical = UpaharDimens.Space12,
                ),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = UpaharDimens.MaxContentWidth),
                content = content,
            )
        }
    }
}

/**
 * Shared UPAHAR modal bottom sheet with 24dp top corners, crisp white surface,
 * clean drag handle, and consistent padding above the navigation bar and keyboard.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpaharSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = SheetTopShape,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = ScrimDark,
        dragHandle = { UpaharSheetDragHandle() },
        modifier = modifier,
        content = content,
    )
}

@Composable
fun UpaharSheetDragHandle(modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = UpaharDimens.Space12, bottom = UpaharDimens.Space8),
    ) {
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(4.dp)
                .background(color = OutlineStrong, shape = PillShape),
        )
    }
}

@Composable
fun UpaharSheetHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space4),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun UpaharSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space2),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (action != null) {
            action()
        }
    }
}

/**
 * Toggles light (white) vs dark status bar icons for edge-to-edge green headers
 * and automatically restores dark status bar icons when leaving the screen.
 */
@Composable
fun UpaharStatusBarAppearance(lightIcons: Boolean) {
    val view = androidx.compose.ui.platform.LocalView.current
    if (!view.isInEditMode) {
        androidx.compose.runtime.DisposableEffect(view, lightIcons) {
            val activity = generateSequence(view.context) { ctx ->
                (ctx as? android.content.ContextWrapper)?.baseContext
            }.filterIsInstance<android.app.Activity>().firstOrNull()
            val controller = activity?.window?.let { window ->
                androidx.core.view.WindowCompat.getInsetsController(window, view)
            }
            controller?.isAppearanceLightStatusBars = !lightIcons
            onDispose {
                controller?.isAppearanceLightStatusBars = true
            }
        }
    }
}
