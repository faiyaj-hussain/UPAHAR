package com.example.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.toStringRes
import com.example.domain.model.GiftCategory
import com.example.ui.components.AreaPickerBottomSheet
import com.example.ui.components.EmptyState
import com.example.ui.components.ErrorState
import com.example.ui.components.LoadingState
import com.example.ui.components.UpaharButtonSecondary
import com.example.ui.components.UpaharGiftCard
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SurfaceAlt
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.UpaharShapes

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

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky Header matching Stitch home_nearby_gifts & UPAHAR_DESIGN.md
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = UpaharDimens.Space12),
                ) {
                    // Brand Row + Area/Radius Selector Pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = UpaharDimens.ScreenHorizontalPadding),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SoftGreen,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.CardGiftcard,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        Surface(
                            onClick = onOpenAreaSheet,
                            shape = UpaharShapes.extraLarge,
                            color = SoftGreen,
                            modifier = Modifier.testTag("home_radius_pill"),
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
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = radiusPillLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    // Search & Filters trigger bar
                    Surface(
                        onClick = onOpenSearchFilters,
                        shape = RoundedCornerShape(24.dp),
                        color = SurfaceAlt,
                        border = BorderStroke(UpaharDimens.CardBorderWidth, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = UpaharDimens.ScreenHorizontalPadding)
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
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = filter.query.ifBlank { stringResource(R.string.home_search_placeholder) },
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (filter.query.isBlank()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = stringResource(R.string.home_filter_button_cd),
                                tint = if (filter.activeFilterCount > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    // Horizontal Category Chips
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = UpaharDimens.ScreenHorizontalPadding),
                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = UpaharDimens.Space8),
                    ) {
                        item(key = "cat_all") {
                            val allSelected = filter.categoryId == null
                            FilterChip(
                                selected = allSelected,
                                onClick = { onSelectCategory(null) },
                                label = { Text(stringResource(R.string.home_category_all)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SoftGreen,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.testTag("home_category_all"),
                            )
                        }
                        items(categories, key = { it.id }) { category ->
                            val selected = filter.categoryId == category.id
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onSelectCategory(if (selected) null else category.id)
                                },
                                label = { Text(category.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SoftGreen,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.testTag("home_category_${category.id}"),
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }

            // Main Feed Area with Pull-to-Refresh
            when (val feed = uiState.feedState) {
                HomeFeedState.Loading -> {
                    LoadingState()
                }
                is HomeFeedState.Error -> {
                    ErrorState(
                        message = stringResource(feed.error.toStringRes()),
                        onRetry = onRefresh,
                    )
                }
                is HomeFeedState.Loaded -> {
                    PullToRefreshBox(
                        isRefreshing = feed.isRefreshing,
                        onRefresh = onRefresh,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        BoxWithConstraints(
                            contentAlignment = Alignment.TopCenter,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            val columns = if (maxWidth >= 600.dp) {
                                GridCells.Adaptive(minSize = 180.dp)
                            } else {
                                GridCells.Fixed(2)
                            }
                            val maxContentWidth = if (maxWidth >= 840.dp) 840.dp else maxWidth

                            LazyVerticalGrid(
                                columns = columns,
                                contentPadding = PaddingValues(
                                    start = UpaharDimens.ScreenHorizontalPadding,
                                    end = UpaharDimens.ScreenHorizontalPadding,
                                    top = UpaharDimens.Space16,
                                    bottom = 96.dp,
                                ),
                                horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
                                verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space12),
                                modifier = Modifier
                                    .widthIn(max = maxContentWidth)
                                    .fillMaxSize()
                                    .testTag("home_gifts_grid"),
                            ) {
                                // Gentle prompt when no approximate area is chosen yet
                                if (filter.centerLat == null || filter.centerLng == null) {
                                    item(span = { GridItemSpan(maxLineSpan) }, key = "area_prompt") {
                                        Surface(
                                            shape = UpaharShapes.medium,
                                            color = SoftGreen,
                                            border = BorderStroke(UpaharDimens.CardBorderWidth, MaterialTheme.colorScheme.outline),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(UpaharDimens.Space12),
                                            ) {
                                                Column(
                                                    verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space2),
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.home_location_banner_title),
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                    )
                                                    Text(
                                                        text = stringResource(R.string.home_location_banner_body),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                TextButton(
                                                    onClick = onOpenAreaSheet,
                                                    modifier = Modifier.testTag("home_choose_area_banner_button"),
                                                ) {
                                                    Text(stringResource(R.string.home_location_banner_cta))
                                                }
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
                                            .padding(vertical = UpaharDimens.Space4),
                                    ) {
                                        Column {
                                            Text(
                                                text = stringResource(R.string.home_section_title),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onBackground,
                                            )
                                            if (filter.areaLabel.isNotBlank()) {
                                                Text(
                                                    text = filter.areaLabel,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        Text(
                                            text = stringResource(R.string.home_available_count, feed.items.size),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                if (feed.visibleItems.isEmpty()) {
                                    item(span = { GridItemSpan(maxLineSpan) }, key = "empty_state") {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = UpaharDimens.Space24),
                                        ) {
                                            EmptyState(
                                                icon = Icons.Outlined.CardGiftcard,
                                                title = stringResource(
                                                    if (filter.activeFilterCount > 0) {
                                                        R.string.home_empty_filtered_title
                                                    } else {
                                                        R.string.home_empty_title
                                                    }
                                                ),
                                                subtitle = stringResource(
                                                    if (filter.activeFilterCount > 0) {
                                                        R.string.home_empty_filtered_subtitle
                                                    } else {
                                                        R.string.home_empty_subtitle
                                                    }
                                                ),
                                            )
                                            if (filter.activeFilterCount > 0) {
                                                Spacer(modifier = Modifier.height(UpaharDimens.Space8))
                                                UpaharButtonSecondary(
                                                    text = stringResource(R.string.home_clear_filters),
                                                    onClick = onResetFilters,
                                                    modifier = Modifier
                                                        .widthIn(max = 220.dp)
                                                        .testTag("home_empty_reset_filters_button"),
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    items(
                                        items = feed.visibleItems,
                                        key = { it.item.id },
                                    ) { entry ->
                                        UpaharGiftCard(
                                            entry = entry,
                                            onClick = { onGiftClick(entry.item.id) },
                                        )
                                    }

                                    if (feed.hasMore) {
                                        item(span = { GridItemSpan(maxLineSpan) }, key = "load_more") {
                                            UpaharButtonSecondary(
                                                text = stringResource(R.string.home_load_more),
                                                onClick = onLoadMore,
                                                modifier = Modifier
                                                    .padding(top = UpaharDimens.Space8)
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
        }

        // Brand Green Extended FAB ("Give an item") per UPAHAR_DESIGN.md & Stitch
        ExtendedFloatingActionButton(
            onClick = onGiveItemClick,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = UpaharShapes.extraLarge,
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
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(UpaharDimens.Space20)
                .testTag("home_give_item_fab"),
        )
    }

    if (uiState.showAreaSheet) {
        AreaPickerBottomSheet(
            currentAreaLabel = filter.areaLabel,
            currentRadiusKm = filter.radiusKm,
            showRadiusPicker = true,
            isLocating = uiState.isLocating,
            locationErrorRes = uiState.locationErrorRes,
            onDismiss = onDismissAreaSheet,
            onRequestCurrentLocation = onRequestCurrentLocation,
            onPermissionDenied = onLocationPermissionDenied,
            onSelectPreset = onSelectAreaPreset,
            onSelectRadius = onSelectRadius,
        )
    }
}
