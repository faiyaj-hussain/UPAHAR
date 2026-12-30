package com.example.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.toStringRes
import com.example.domain.model.GiftCategory
import com.example.ui.components.AreaPickerBottomSheet
import com.example.ui.components.EmptyState
import com.example.ui.components.ErrorState
import com.example.ui.components.UpaharButtonSecondary
import com.example.ui.components.UpaharCard
import com.example.ui.components.UpaharGiftCard
import com.example.ui.components.UpaharGiftGridSkeleton
import com.example.ui.components.UpaharSelectableChip
import com.example.ui.components.UpaharStatusBarAppearance
import com.example.ui.components.UpaharTextButton
import com.example.ui.components.UpaharMotion
import com.example.ui.components.rememberAnimationsEnabled
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrandGreenDark
import com.example.ui.theme.HeaderBottomShape
import com.example.ui.theme.InkMuted
import com.example.ui.theme.LauncherGreen
import com.example.ui.theme.PillShape
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.UpaharDimens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    categories: List<GiftCategory>,
    onOpenSearchFilters: () -> Unit,
    onOpenAreaSheet: () -> Unit,
    onDismissAreaSheet: () -> Unit,
    onRequestCurrentLocation: () -> Unit,
    onLocationPermissionDenied: () -> Unit,
    onSelectAreaPreset: (com.example.data.preferences.AreaPreset) -> Unit,
    onSelectRadius: (Int?) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onResetFilters: () -> Unit,
    onGiftClick: (String) -> Unit,
    onGiveItemClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val filter = uiState.filter
    val radiusPillLabel = if (filter.radiusKm != null) {
        stringResource(R.string.home_radius_badge, filter.radiusKm)
    } else {
        stringResource(R.string.home_radius_entire_area)
    }

    val gridState = rememberLazyGridState()
    val isGreenHeaderBehindStatusBar by remember {
        derivedStateOf { gridState.firstVisibleItemIndex == 0 }
    }
    UpaharStatusBarAppearance(lightIcons = isGreenHeaderBehindStatusBar)

    val feed = uiState.feedState
    val isRefreshing = (feed as? HomeFeedState.Loaded)?.isRefreshing == true
    val isEmptyLoadedFeed = feed is HomeFeedState.Loaded && feed.visibleItems.isEmpty()
    val pullRefreshState = rememberPullToRefreshState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            state = pullRefreshState,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullRefreshState,
                    isRefreshing = isRefreshing,
                    containerColor = SurfaceWhite,
                    color = BrandGreen,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding(),
                )
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            BoxWithConstraints(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize(),
            ) {
                val columnCount = if (maxWidth >= 600.dp) 3 else 2
                val perCellHorizontalPad = (40f + 12f * (columnCount - 1)) / columnCount

                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(columnCount),
                    contentPadding = PaddingValues(
                        bottom = if (isEmptyLoadedFeed) UpaharDimens.Space32 else 96.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                    verticalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("home_gifts_grid"),
                ) {
                    // 1. Edge-to-edge scrolling BrandGreen header behind status bar (24dp bottom corners)
                    item(span = { GridItemSpan(maxLineSpan) }, key = "home_hero_header") {
                        HomeGreenHeader(
                            radiusPillLabel = radiusPillLabel,
                            query = filter.query,
                            activeFilterCount = filter.activeFilterCount,
                            onOpenAreaSheet = onOpenAreaSheet,
                            onOpenSearchFilters = onOpenSearchFilters,
                        )
                    }

                    // 2. Pill category chips (no outline, solid green when selected)
                    item(span = { GridItemSpan(maxLineSpan) }, key = "home_category_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = UpaharDimens.ScreenHorizontalPadding),
                            horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = UpaharDimens.Space4),
                        ) {
                            item(key = "cat_all") {
                                UpaharSelectableChip(
                                    label = stringResource(R.string.home_category_all),
                                    selected = filter.categoryId == null,
                                    onClick = { onSelectCategory(null) },
                                    modifier = Modifier.testTag("home_category_all"),
                                )
                            }
                            items(categories, key = { it.id }) { category ->
                                val selected = filter.categoryId == category.id
                                UpaharSelectableChip(
                                    label = category.name,
                                    selected = selected,
                                    onClick = {
                                        onSelectCategory(if (selected) null else category.id)
                                    },
                                    modifier = Modifier.testTag("home_category_${category.id}"),
                                )
                            }
                        }
                    }

                    // 3. Feed content states
                    when (feed) {
                        HomeFeedState.Loading -> {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "home_loading_skeleton") {
                                UpaharGiftGridSkeleton(
                                    itemCount = 6,
                                    modifier = Modifier.padding(
                                        horizontal = UpaharDimens.ScreenHorizontalPadding,
                                        vertical = UpaharDimens.Space8,
                                    ),
                                )
                            }
                        }

                        is HomeFeedState.Error -> {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "home_error_state") {
                                ErrorState(
                                    message = stringResource(feed.error.toStringRes()),
                                    onRetry = onRefresh,
                                    modifier = Modifier.padding(top = UpaharDimens.Space16),
                                )
                            }
                        }

                        is HomeFeedState.Loaded -> {
                            // Gentle area prompt when no approximate area is chosen yet
                            if (filter.centerLat == null || filter.centerLng == null) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "area_prompt") {
                                    UpaharCard(
                                        containerColor = SoftGreen,
                                        elevation = 0.dp,
                                        contentPadding = PaddingValues(
                                            horizontal = UpaharDimens.Space16,
                                            vertical = UpaharDimens.Space12,
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = UpaharDimens.ScreenHorizontalPadding),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space2),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.home_location_banner_title),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = BrandGreenDark,
                                                )
                                                Text(
                                                    text = stringResource(R.string.home_location_banner_body),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            UpaharTextButton(
                                                text = stringResource(R.string.home_location_banner_cta),
                                                onClick = onOpenAreaSheet,
                                                modifier = Modifier.testTag("home_choose_area_banner_button"),
                                            )
                                        }
                                    }
                                }
                            }

                            // Section title + available count
                            item(span = { GridItemSpan(maxLineSpan) }, key = "section_header") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            horizontal = UpaharDimens.ScreenHorizontalPadding,
                                            vertical = UpaharDimens.Space4,
                                        ),
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space2),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.home_section_title),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onBackground,
                                        )
                                        if (filter.areaLabel.isNotBlank()) {
                                            Text(
                                                text = filter.areaLabel,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(UpaharDimens.Space8))
                                    Text(
                                        text = stringResource(R.string.home_available_count, feed.items.size),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            if (feed.visibleItems.isEmpty()) {
                                // Friendly empty feed: single clear action, no duplicate floating button
                                item(span = { GridItemSpan(maxLineSpan) }, key = "empty_state") {
                                    val isFiltered = filter.activeFilterCount > 0
                                    EmptyState(
                                        icon = Icons.Outlined.CardGiftcard,
                                        title = stringResource(
                                            if (isFiltered) {
                                                R.string.home_empty_filtered_title
                                            } else {
                                                R.string.home_empty_title
                                            },
                                        ),
                                        subtitle = stringResource(
                                            if (isFiltered) {
                                                R.string.home_empty_filtered_subtitle
                                            } else {
                                                R.string.home_empty_subtitle
                                            },
                                        ),
                                        actionLabel = stringResource(
                                            if (isFiltered) {
                                                R.string.home_clear_filters
                                            } else {
                                                R.string.home_fab_give
                                            },
                                        ),
                                        onActionClick = if (isFiltered) onResetFilters else onGiveItemClick,
                                        actionTestTag = if (isFiltered) {
                                            "home_empty_reset_filters_button"
                                        } else {
                                            "home_give_item_fab"
                                        },
                                        modifier = Modifier.padding(top = UpaharDimens.Space8),
                                    )
                                }
                            } else {
                                itemsIndexed(
                                    items = feed.visibleItems,
                                    key = { _, entry -> entry.item.id },
                                ) { index, entry ->
                                    val col = index % columnCount
                                    val startPad = (20f - col * (perCellHorizontalPad - 12f)).dp
                                    val endPad = (perCellHorizontalPad - startPad.value).dp
                                    UpaharGiftCard(
                                        entry = entry,
                                        onClick = { onGiftClick(entry.item.id) },
                                        modifier = Modifier.padding(start = startPad, end = endPad),
                                    )
                                }

                                if (feed.hasMore) {
                                    item(span = { GridItemSpan(maxLineSpan) }, key = "load_more") {
                                        UpaharButtonSecondary(
                                            text = stringResource(R.string.home_load_more),
                                            onClick = onLoadMore,
                                            modifier = Modifier
                                                .padding(
                                                    horizontal = UpaharDimens.ScreenHorizontalPadding,
                                                    vertical = UpaharDimens.Space8,
                                                )
                                                .testTag("home_load_more_button"),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Show floating "Give an item" button only when the feed is not showing an empty state
        // so there is never a duplicate "Give an item" button on screen.
        val animationsEnabled = rememberAnimationsEnabled()
        AnimatedVisibility(
            visible = !isEmptyLoadedFeed,
            enter = if (animationsEnabled) {
                fadeIn(tween(UpaharMotion.STATE_MS)) + scaleIn(
                    initialScale = 0.92f,
                    animationSpec = tween(UpaharMotion.STATE_MS),
                )
            } else {
                EnterTransition.None
            },
            exit = if (animationsEnabled) {
                fadeOut(tween(UpaharMotion.STATE_MS / 2)) + scaleOut(
                    targetScale = 0.92f,
                    animationSpec = tween(UpaharMotion.STATE_MS / 2),
                )
            } else {
                ExitTransition.None
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(UpaharDimens.ScreenHorizontalPadding),
        ) {
            ExtendedFloatingActionButton(
                onClick = onGiveItemClick,
                containerColor = BrandGreen,
                contentColor = SurfaceWhite,
                shape = PillShape,
                icon = {
                    Icon(
                        imageVector = Icons.Outlined.VolunteerActivism,
                        contentDescription = null,
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.home_fab_give),
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
                modifier = Modifier.testTag("home_give_item_fab"),
            )
        }
    }

    if (uiState.showAreaSheet) {
        AreaPickerBottomSheet(
            currentAreaLabel = filter.areaLabel,
            currentRadiusKm = filter.radiusKm,
            showRadiusPicker = true,
            isLocating = uiState.isLocating,
            locationFailureReason = uiState.locationFailureReason,
            onDismiss = onDismissAreaSheet,
            onRequestCurrentLocation = onRequestCurrentLocation,
            onPermissionDenied = onLocationPermissionDenied,
            onSelectPreset = onSelectAreaPreset,
            onSelectRadius = onSelectRadius,
        )
    }
}

@Composable
private fun HomeGreenHeader(
    radiusPillLabel: String,
    query: String,
    activeFilterCount: Int,
    onOpenAreaSheet: () -> Unit,
    onOpenSearchFilters: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(HeaderBottomShape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(BrandGreen, BrandGreenDark),
                ),
            ),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space16),
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(
                    start = UpaharDimens.ScreenHorizontalPadding,
                    end = UpaharDimens.ScreenHorizontalPadding,
                    top = UpaharDimens.Space12,
                    bottom = UpaharDimens.Space20,
                ),
        ) {
            // Top bar row: UPAHAR logo + radius selector pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = LauncherGreen,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(id = R.drawable.upahar_mark),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = SurfaceWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.width(UpaharDimens.Space8))

                Surface(
                    onClick = onOpenAreaSheet,
                    shape = PillShape,
                    color = SurfaceWhite.copy(alpha = 0.16f),
                    contentColor = SurfaceWhite,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("home_radius_pill"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space4),
                        modifier = Modifier.padding(
                            horizontal = UpaharDimens.Space12,
                            vertical = UpaharDimens.Space8,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = SurfaceWhite,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = radiusPillLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = SurfaceWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = null,
                            tint = SurfaceWhite,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            // Hero community tagline
            Text(
                text = stringResource(R.string.home_header_tagline),
                style = MaterialTheme.typography.headlineSmall,
                color = SurfaceWhite,
            )

            // Crisp white pill search trigger bar
            Surface(
                onClick = onOpenSearchFilters,
                shape = PillShape,
                color = SurfaceWhite,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = UpaharDimens.PrimaryButtonHeight)
                    .testTag("home_search_bar"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = UpaharDimens.Space16, vertical = UpaharDimens.Space12),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = BrandGreen,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = query.ifBlank { stringResource(R.string.home_search_placeholder) },
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (query.isBlank()) InkMuted else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (activeFilterCount > 0) {
                            Surface(
                                shape = CircleShape,
                                color = BrandGreen,
                                contentColor = SurfaceWhite,
                                modifier = Modifier.size(22.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = activeFilterCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = SurfaceWhite,
                                    )
                                }
                            }
                        }
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = stringResource(R.string.home_filter_button_cd),
                            tint = if (activeFilterCount > 0) BrandGreen else InkMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
