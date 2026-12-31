package com.example.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppConfig
import com.example.domain.model.DiscoveryFilter
import com.example.domain.model.DiscoverySortOrder
import com.example.domain.model.GiftCategory
import com.example.domain.model.ItemCondition
import com.example.ui.components.UpaharBottomActionBar
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharCard
import com.example.ui.components.UpaharSectionHeader
import com.example.ui.components.UpaharSelectableChip
import com.example.ui.components.UpaharTextButton
import com.example.ui.components.UpaharTextField
import com.example.ui.components.UpaharTopBar
import com.example.ui.components.labelRes
import com.example.ui.components.upaharBrutalShadow
import com.example.ui.theme.BrutalBorder
import com.example.ui.theme.ChipShape
import com.example.ui.theme.InkOnWarm
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.WarmYellow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchFiltersScreen(
    initialFilter: DiscoveryFilter,
    categories: List<GiftCategory>,
    onApply: (
        query: String,
        radiusKm: Int?,
        categoryId: String?,
        condition: ItemCondition?,
        sortOrder: DiscoverySortOrder,
    ) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember(initialFilter) { mutableStateOf(initialFilter.query) }
    var radiusKm by remember(initialFilter) { mutableStateOf(initialFilter.radiusKm) }
    var categoryId by remember(initialFilter) { mutableStateOf(initialFilter.categoryId) }
    var condition by remember(initialFilter) { mutableStateOf(initialFilter.condition) }
    var sortOrder by remember(initialFilter) { mutableStateOf(initialFilter.sortOrder) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            UpaharTopBar(
                title = stringResource(R.string.search_filters_title),
                onNavigateBack = onNavigateBack,
                backTestTag = "search_filters_back_button",
                actions = {
                    UpaharTextButton(
                        text = stringResource(R.string.action_reset),
                        onClick = {
                            query = ""
                            radiusKm = AppConfig.DEFAULT_RADIUS_KM
                            categoryId = null
                            condition = null
                            sortOrder = DiscoverySortOrder.NEAREST
                        },
                        modifier = Modifier.testTag("search_filters_reset_button"),
                    )
                },
            )
        },
        bottomBar = {
            UpaharBottomActionBar {
                UpaharButtonPrimary(
                    text = stringResource(R.string.filters_apply_button),
                    onClick = {
                        onApply(query, radiusKm, categoryId, condition, sortOrder)
                    },
                    modifier = Modifier.testTag("search_filters_apply_button"),
                )
            }
        },
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(UpaharDimens.SectionSpacing),
                modifier = Modifier
                    .widthIn(max = UpaharDimens.MaxContentWidth)
                    .fillMaxWidth()
                    .padding(
                        horizontal = UpaharDimens.ScreenHorizontalPadding,
                        vertical = UpaharDimens.Space16,
                    ),
            ) {
                // Grouped Search & Active Filters card
                UpaharCard(modifier = Modifier.fillMaxWidth()) {
                    UpaharTextField(
                        label = stringResource(R.string.search_input_label),
                        value = query,
                        onValueChange = { query = it },
                        placeholder = stringResource(R.string.search_input_hint),
                        supportingText = stringResource(R.string.search_token_note),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        modifier = Modifier.testTag("search_filters_query_input"),
                    )

                    val hasActiveDraft = query.isNotBlank() || categoryId != null || condition != null
                    if (hasActiveDraft) {
                        Spacer(modifier = Modifier.height(UpaharDimens.Space16))
                        Text(
                            text = stringResource(R.string.filters_active_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(UpaharDimens.Space8))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                        ) {
                            if (query.isNotBlank()) {
                                RemovableFilterPill(
                                    label = "\"${query.trim()}\"",
                                    onClear = { query = "" },
                                )
                            }
                            if (categoryId != null) {
                                RemovableFilterPill(
                                    label = GiftCategory.nameForId(categoryId!!, categories),
                                    onClear = { categoryId = null },
                                )
                            }
                            if (condition != null) {
                                RemovableFilterPill(
                                    label = stringResource(condition!!.labelRes()),
                                    onClear = { condition = null },
                                )
                            }
                        }
                    }
                }

                // Distance Radius section
                UpaharCard(modifier = Modifier.fillMaxWidth()) {
                    UpaharSectionHeader(title = stringResource(R.string.filters_radius_label))
                    Spacer(modifier = Modifier.height(UpaharDimens.ItemSpacing))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                    ) {
                        AppConfig.RADIUS_OPTIONS_KM.forEach { km ->
                            UpaharSelectableChip(
                                label = stringResource(R.string.home_radius_badge, km),
                                selected = radiusKm == km,
                                onClick = { radiusKm = km },
                                onCard = true,
                                modifier = Modifier.testTag("filter_radius_$km"),
                            )
                        }
                        UpaharSelectableChip(
                            label = stringResource(R.string.home_radius_entire_area),
                            selected = radiusKm == null,
                            onClick = { radiusKm = null },
                            onCard = true,
                            modifier = Modifier.testTag("filter_radius_entire"),
                        )
                    }
                }

                // Categories section
                UpaharCard(modifier = Modifier.fillMaxWidth()) {
                    UpaharSectionHeader(title = stringResource(R.string.filters_category_label))
                    Spacer(modifier = Modifier.height(UpaharDimens.ItemSpacing))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                    ) {
                        UpaharSelectableChip(
                            label = stringResource(R.string.home_category_all),
                            selected = categoryId == null,
                            onClick = { categoryId = null },
                            onCard = true,
                            modifier = Modifier.testTag("filter_category_all"),
                        )
                        categories.forEach { cat ->
                            UpaharSelectableChip(
                                label = cat.name,
                                selected = categoryId == cat.id,
                                onClick = {
                                    categoryId = if (categoryId == cat.id) null else cat.id
                                },
                                onCard = true,
                                modifier = Modifier.testTag("filter_category_${cat.id}"),
                            )
                        }
                    }
                }

                // Condition section
                UpaharCard(modifier = Modifier.fillMaxWidth()) {
                    UpaharSectionHeader(title = stringResource(R.string.filters_condition_label))
                    Spacer(modifier = Modifier.height(UpaharDimens.ItemSpacing))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                    ) {
                        UpaharSelectableChip(
                            label = stringResource(R.string.filters_condition_any),
                            selected = condition == null,
                            onClick = { condition = null },
                            onCard = true,
                            modifier = Modifier.testTag("filter_condition_any"),
                        )
                        ItemCondition.entries.forEach { cond ->
                            UpaharSelectableChip(
                                label = stringResource(cond.labelRes()),
                                selected = condition == cond,
                                onClick = {
                                    condition = if (condition == cond) null else cond
                                },
                                onCard = true,
                                modifier = Modifier.testTag("filter_condition_${cond.wireValue}"),
                            )
                        }
                    }
                }

                // Sort Order section
                UpaharCard(modifier = Modifier.fillMaxWidth()) {
                    UpaharSectionHeader(title = stringResource(R.string.filters_sort_label))
                    Spacer(modifier = Modifier.height(UpaharDimens.ItemSpacing))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                    ) {
                        UpaharSelectableChip(
                            label = stringResource(R.string.filters_sort_nearest),
                            selected = sortOrder == DiscoverySortOrder.NEAREST,
                            onClick = { sortOrder = DiscoverySortOrder.NEAREST },
                            onCard = true,
                            modifier = Modifier.testTag("filter_sort_nearest"),
                        )
                        UpaharSelectableChip(
                            label = stringResource(R.string.filters_sort_recent),
                            selected = sortOrder == DiscoverySortOrder.MOST_RECENT,
                            onClick = { sortOrder = DiscoverySortOrder.MOST_RECENT },
                            onCard = true,
                            modifier = Modifier.testTag("filter_sort_recent"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(UpaharDimens.Space8))
            }
        }
    }
}

@Composable
private fun RemovableFilterPill(
    label: String,
    onClear: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClear,
        interactionSource = interactionSource,
        shape = ChipShape,
        color = WarmYellow,
        contentColor = InkOnWarm,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(UpaharDimens.BrutalBorderWidth, BrutalBorder),
        modifier = Modifier
            .upaharBrutalShadow(
                shape = ChipShape,
                shadowOffset = UpaharDimens.BrutalShadowOffsetSmall,
                interactionSource = interactionSource,
            )
            .minimumInteractiveComponentSize(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .defaultMinSize(minHeight = 36.dp)
                .padding(horizontal = UpaharDimens.Space12, vertical = 6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = InkOnWarm,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.action_clear),
                tint = InkOnWarm,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
