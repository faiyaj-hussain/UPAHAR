package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.BrutalBorder
import com.example.ui.theme.CardShape
import com.example.ui.theme.DisabledBorder
import com.example.ui.theme.DisabledSurface
import com.example.ui.theme.Ink
import com.example.ui.theme.InkMuted
import com.example.ui.theme.PillShape
import com.example.ui.theme.ScrimDark
import com.example.ui.theme.SheetTopShape
import com.example.ui.theme.SoftYellow
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.WarmYellow

/**
 * Shared top app bar used across non-tab screens in UPAHAR.
 * Flat surface, heavy title, 48dp navigation icon, and a crisp 2dp bottom ink seam.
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
        modifier = modifier.drawWithContent {
            drawContent()
            val strokePx = UpaharDimens.BrutalBorderWidth.toPx()
            drawLine(
                color = BrutalBorder,
                start = Offset(0f, size.height - strokePx / 2f),
                end = Offset(size.width, size.height - strokePx / 2f),
                strokeWidth = strokePx,
            )
        },
    )
}

/**
 * Non-clickable soft neo-brutalist UPAHAR card surface:
 * - 12dp corners with a crisp 2dp #111A14 ink border
 * - Zero hard shadow and zero blur shadow (hard shadows are reserved exclusively for clickable elements)
 * - Callers may pass [border] = null for flat inner panels to avoid nested bordered cards
 */
@Composable
fun UpaharCard(
    modifier: Modifier = Modifier,
    shape: Shape = CardShape,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    selected: Boolean = false,
    border: BorderStroke? = BorderStroke(UpaharDimens.BrutalBorderWidth, BrutalBorder),
    @Suppress("UNUSED_PARAMETER") elevation: Dp = UpaharDimens.CardShadowElevation,
    contentPadding: PaddingValues = PaddingValues(UpaharDimens.CardPadding),
    content: @Composable ColumnScope.() -> Unit,
) {
    val resolvedContainer = if (selected && containerColor == MaterialTheme.colorScheme.surface) {
        SoftYellow
    } else {
        containerColor
    }

    Surface(
        shape = shape,
        color = resolvedContainer,
        tonalElevation = UpaharDimens.CardTonalElevation,
        shadowElevation = 0.dp,
        border = border,
        modifier = modifier,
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
 * Clickable soft neo-brutalist overload of [UpaharCard]:
 * - 12dp corners, 2dp #111A14 ink border, solid 4dp hard shadow right & down
 * - Translates cleanly into its hard shadow when pressed; disabled removes shadow with muted fill
 */
@Composable
fun UpaharCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CardShape,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    selected: Boolean = false,
    border: BorderStroke? = BorderStroke(
        UpaharDimens.BrutalBorderWidth,
        if (enabled) BrutalBorder else DisabledBorder,
    ),
    @Suppress("UNUSED_PARAMETER") elevation: Dp = UpaharDimens.CardShadowElevation,
    shadowOffset: Dp = UpaharDimens.BrutalShadowOffset,
    contentPadding: PaddingValues = PaddingValues(UpaharDimens.CardPadding),
    content: @Composable ColumnScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val resolvedContainer = when {
        !enabled -> DisabledSurface
        selected && containerColor == MaterialTheme.colorScheme.surface -> SoftYellow
        else -> containerColor
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = shape,
        color = resolvedContainer,
        tonalElevation = UpaharDimens.CardTonalElevation,
        shadowElevation = 0.dp,
        border = border,
        modifier = modifier.upaharBrutalShadow(
            shape = shape,
            shadowOffset = shadowOffset,
            enabled = enabled,
            interactionSource = interactionSource,
        ),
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
 * Flat white surface with a 2dp top ink border; stays cleanly above IME and navigation bar.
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
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .drawWithContent {
                drawContent()
                val strokePx = UpaharDimens.BrutalBorderWidth.toPx()
                drawLine(
                    color = BrutalBorder,
                    start = Offset(0f, strokePx / 2f),
                    end = Offset(size.width, strokePx / 2f),
                    strokeWidth = strokePx,
                )
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(
                    start = UpaharDimens.ScreenHorizontalPadding,
                    end = UpaharDimens.ScreenHorizontalPadding,
                    top = UpaharDimens.Space12,
                    bottom = UpaharDimens.Space8,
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
 * Tab item descriptor for [UpaharBottomNavBar].
 */
data class UpaharBottomNavItem(
    val label: String,
    val icon: ImageVector,
    val selected: Boolean,
    val testTag: String,
    val onClick: () -> Unit,
)

/**
 * Soft neo-brutalist bottom navigation bar:
 * - Solid white surface with a crisp 2dp #111A14 top ink border
 * - Active tab highlighted with a WarmYellow pill + 2dp ink border and dark ink icon/label
 * - Full 48dp+ touch targets and explicit navigation-bar insets
 */
@Composable
fun UpaharBottomNavBar(
    items: List<UpaharBottomNavItem>,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = SurfaceWhite,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(
                thickness = UpaharDimens.BrutalBorderWidth,
                color = BrutalBorder,
            )
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(
                        horizontal = UpaharDimens.Space12,
                        vertical = UpaharDimens.Space8,
                    ),
            ) {
                items.forEach { item ->
                    val interactionSource = remember { MutableInteractionSource() }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space4),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = UpaharDimens.MinTouchTarget)
                            .clip(CardShape)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(bounded = true),
                                role = Role.Tab,
                                onClick = item.onClick,
                            )
                            .semantics { selected = item.selected }
                            .padding(vertical = UpaharDimens.Space4)
                            .testTag(item.testTag),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .width(60.dp)
                                .height(32.dp)
                                .clip(PillShape)
                                .then(
                                    if (item.selected) {
                                        Modifier
                                            .background(WarmYellow, PillShape)
                                            .border(
                                                width = UpaharDimens.BrutalBorderWidth,
                                                color = BrutalBorder,
                                                shape = PillShape,
                                            )
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = if (item.selected) Ink else InkMuted,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (item.selected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (item.selected) Ink else InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Shared UPAHAR modal bottom sheet with soft neo-brutalist 2dp ink border, flat white surface,
 * crisp ink drag handle, and consistent padding above navigation bar and keyboard.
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
        tonalElevation = 0.dp,
        scrimColor = ScrimDark,
        dragHandle = { UpaharSheetDragHandle() },
        modifier = modifier.border(
            width = UpaharDimens.BrutalBorderWidth,
            color = BrutalBorder,
            shape = SheetTopShape,
        ),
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
                .width(44.dp)
                .height(4.dp)
                .background(color = BrutalBorder, shape = PillShape),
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
