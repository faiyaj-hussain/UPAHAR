package com.example.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppConfig
import com.example.domain.model.DiscoveryFilter
import com.example.domain.model.DiscoverySortOrder
import com.example.domain.model.GiftCategory
import com.example.domain.model.ItemCondition
import com.example.ui.components.UpaharButtonPrimary
import com.example.ui.components.UpaharTextField
import com.example.ui.components.labelRes
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.UpaharDimens

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = stringResource(R.string.search_filters_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onNavigateBack,
                                modifier = Modifier.testTag("search_filters_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.action_back),
                                )
                            }
                        },
                        actions = {
                            TextButton(
                                onClick = {
                                    query = ""
                                    radiusKm = AppConfig.DEFAULT_RADIUS_KM
                                    categoryId = null
                                    condition = null
                                    sortOrder = DiscoverySortOrder.NEAREST
                                },
                                modifier = Modifier.testTag("search_filters_reset_button"),
                            ) {
                                Text(stringResource(R.string.action_reset))
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    UpaharButtonPrimary(
                        text = stringResource(R.string.filters_apply_button),
                        onClick = {
                            onApply(query, radiusKm, categoryId, condition, sortOrder)
                        },
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(
                                horizontal = UpaharDimens.ScreenHorizontalPadding,
                                vertical = UpaharDimens.Space12,
                            )
                            .testTag("search_filters_apply_button"),
                    )
                }
            }
        },
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space20),
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(
                        horizontal = UpaharDimens.ScreenHorizontalPadding,
                        vertical = UpaharDimens.Space20,
                    ),
            ) {
                // Keyword token search
                UpaharTextField(
                    label = stringResource(R.string.search_input_label),
                    value = query,
                    onValueChange = { query = it },
                    placeholder = stringResource(R.string.search_input_hint),
                    supportingText = stringResource(R.string.search_token_note),
                    modifier = Modifier.testTag("search_filters_query_input"),
                )

                // Removable active filters summary
                val hasActiveDraft = query.isNotBlank() || categoryId != null || condition != null
                if (hasActiveDraft) {
                    Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                        Text(
                            text = stringResource(R.string.filters_active_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                        ) {
                            if (query.isNotBlank()) {
                                InputChip(
                                    selected = true,
                                    onClick = { query = "" },
                                    label = { Text("\"${query.trim()}\"") },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = stringResource(R.string.action_clear),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    colors = InputChipDefaults.inputChipColors(
                                        selectedContainerColor = SoftGreen,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                                    ),
                                )
                            }
                            if (categoryId != null) {
                                InputChip(
                                    selected = true,
                                    onClick = { categoryId = null },
                                    label = { Text(GiftCategory.nameForId(categoryId!!, categories)) },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = stringResource(R.string.action_clear),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    colors = InputChipDefaults.inputChipColors(
                                        selectedContainerColor = SoftGreen,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                                    ),
                                )
                            }
                            if (condition != null) {
                                InputChip(
                                    selected = true,
                                    onClick = { condition = null },
                                    label = { Text(stringResource(condition!!.labelRes())) },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = stringResource(R.string.action_clear),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    colors = InputChipDefaults.inputChipColors(
                                        selectedContainerColor = SoftGreen,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                                    ),
                                )
                            }
                        }
                    }
                }

                // Radius options (1, 3, 5, 10, 20 km + Entire area per PRD F4)
                Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                    Text(
                        text = stringResource(R.string.filters_radius_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                    ) {
                        AppConfig.RADIUS_OPTIONS_KM.forEach { km ->
                            FilterChip(
                                selected = radiusKm == km,
                                onClick = { radiusKm = km },
                                label = { Text(stringResource(R.string.home_radius_badge, km)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SoftGreen,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.testTag("filter_radius_$km"),
                            )
                        }
                        FilterChip(
                            selected = radiusKm == null,
                            onClick = { radiusKm = null },
                            label = { Text(stringResource(R.string.home_radius_entire_area)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SoftGreen,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("filter_radius_entire"),
                        )
                    }
                }

                // Categories (All 8 PRD categories)
                Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                    Text(
                        text = stringResource(R.string.filters_category_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                    ) {
                        FilterChip(
                            selected = categoryId == null,
                            onClick = { categoryId = null },
                            label = { Text(stringResource(R.string.home_category_all)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SoftGreen,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("filter_category_all"),
                        )
                        categories.forEach { cat ->
                            FilterChip(
                                selected = categoryId == cat.id,
                                onClick = {
                                    categoryId = if (categoryId == cat.id) null else cat.id
                                },
                                label = { Text(cat.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SoftGreen,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.testTag("filter_category_${cat.id}"),
                            )
                        }
                    }
                }

                // Conditions (All 5 PRD options confirmed by product owner)
                Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                    Text(
                        text = stringResource(R.string.filters_condition_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                    ) {
                        FilterChip(
                            selected = condition == null,
                            onClick = { condition = null },
                            label = { Text(stringResource(R.string.filters_condition_any)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SoftGreen,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("filter_condition_any"),
                        )
                        ItemCondition.entries.forEach { cond ->
                            FilterChip(
                                selected = condition == cond,
                                onClick = {
                                    condition = if (condition == cond) null else cond
                                },
                                label = { Text(stringResource(cond.labelRes())) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SoftGreen,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.testTag("filter_condition_${cond.wireValue}"),
                            )
                        }
                    }
                }

                // Sort Order
                Column(verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
                    Text(
                        text = stringResource(R.string.filters_sort_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                    ) {
                        FilterChip(
                            selected = sortOrder == DiscoverySortOrder.NEAREST,
                            onClick = { sortOrder = DiscoverySortOrder.NEAREST },
                            label = { Text(stringResource(R.string.filters_sort_nearest)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SoftGreen,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("filter_sort_nearest"),
                        )
                        FilterChip(
                            selected = sortOrder == DiscoverySortOrder.MOST_RECENT,
                            onClick = { sortOrder = DiscoverySortOrder.MOST_RECENT },
                            label = { Text(stringResource(R.string.filters_sort_recent)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SoftGreen,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("filter_sort_recent"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(UpaharDimens.Space16))
            }
        }
    }
}
