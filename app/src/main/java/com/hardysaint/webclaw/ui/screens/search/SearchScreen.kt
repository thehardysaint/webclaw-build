package com.hardysaint.webclaw.ui.screens.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hardysaint.webclaw.core.util.ExternalActions
import com.hardysaint.webclaw.domain.model.AspectRatioFilter
import com.hardysaint.webclaw.domain.model.DateFilter
import com.hardysaint.webclaw.domain.model.DownloadPermission
import com.hardysaint.webclaw.domain.model.ExternalPlatformCatalog
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaOrientation
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.domain.model.ProviderInfo
import com.hardysaint.webclaw.domain.model.ProviderStatus
import com.hardysaint.webclaw.domain.model.ResolutionFilter
import com.hardysaint.webclaw.domain.model.SearchFilters
import com.hardysaint.webclaw.domain.model.SortOption
import com.hardysaint.webclaw.ui.components.AddToCollectionSheet
import com.hardysaint.webclaw.ui.components.EmptyStateView
import com.hardysaint.webclaw.ui.components.ErrorStateView
import com.hardysaint.webclaw.ui.components.LoadingSkeletonGrid
import com.hardysaint.webclaw.ui.components.MediaQuickActionSheet
import com.hardysaint.webclaw.ui.components.MediaStaggeredGrid
import com.hardysaint.webclaw.ui.components.MediaTypeFilterRow
import com.hardysaint.webclaw.ui.components.PartialProviderErrorBanner

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    initialQuery: String? = null,
    initialMediaType: MediaType? = null,
    initialOrientation: MediaOrientation = MediaOrientation.ANY,
    initialProviders: Set<ProviderId> = emptySet(),
    initialSort: SortOption = SortOption.RELEVANCE,
    onConsumeInitialQuery: () -> Unit = {},
    onOpenViewer: (MediaItem) -> Unit,
    onOpenDetails: (MediaItem) -> Unit,
    onOpenVisualSearch: () -> Unit,
    onOpenProviders: () -> Unit,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val providerInfos by viewModel.providerInfos.collectAsStateWithLifecycle()
    val credentials by viewModel.credentials.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val savedIds by viewModel.savedIds.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val selectedCollectionIds by viewModel.selectedItemCollectionIds.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showFiltersSheet by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<MediaItem?>(null) }
    var collectionTarget by remember { mutableStateOf<MediaItem?>(null) }

    LaunchedEffect(initialQuery, initialMediaType, initialOrientation, initialProviders, initialSort) {
        val hasTarget = !initialQuery.isNullOrBlank() ||
            initialProviders.isNotEmpty() ||
            initialMediaType != null
        if (hasTarget) {
            viewModel.applyExternalQuery(
                query = initialQuery.orEmpty(),
                mediaType = initialMediaType,
                orientation = initialOrientation,
                providers = initialProviders,
                sortOption = initialSort
            )
            onConsumeInitialQuery()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .padding(top = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = state.queryInput,
                        onValueChange = viewModel::onQueryChanged,
                        placeholder = {
                            Text(
                                "Search images, videos, GIFs, art…",
                                maxLines = 1
                            )
                        },
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Outlined.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (state.queryInput.isNotEmpty()) {
                                    IconButton(onClick = viewModel::clearQuery, modifier = Modifier.size(36.dp)) {
                                        Icon(Icons.Outlined.Close, contentDescription = "Clear query", modifier = Modifier.size(18.dp))
                                    }
                                }
                                IconButton(onClick = onOpenVisualSearch, modifier = Modifier.size(36.dp)) {
                                    Icon(
                                        Icons.Outlined.CenterFocusStrong,
                                        contentDescription = "Visual image search",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                focusManager.clearFocus()
                                viewModel.submitSearch()
                            }
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    IconButton(onClick = { showFiltersSheet = true }) {
                        val badgeCount = state.filters.activeFilterCount
                        BadgedBox(
                            badge = {
                                if (badgeCount > 0) {
                                    Badge { Text("$badgeCount") }
                                }
                            }
                        ) {
                            Icon(Icons.Outlined.Tune, contentDescription = "Search filters")
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                MediaTypeFilterRow(
                    selected = state.filters.mediaType,
                    onSelect = viewModel::updateMediaType,
                    modifier = Modifier.padding(bottom = 6.dp)
                )

                val f = state.filters
                val hasSecondaryFilters = f.orientation != MediaOrientation.ANY ||
                    f.resolution != ResolutionFilter.ANY ||
                    f.aspectRatio != AspectRatioFilter.ANY ||
                    f.dateFilter != DateFilter.ANY ||
                    f.providers.isNotEmpty() ||
                    f.sortOption != SortOption.RELEVANCE
                if (hasSecondaryFilters) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        if (f.sortOption != SortOption.RELEVANCE) {
                            item(key = "f_sort") {
                                ActiveFilterPill("Sort: ${f.sortOption.label}") {
                                    viewModel.updateFilters(sortOption = SortOption.RELEVANCE)
                                }
                            }
                        }
                        if (f.orientation != MediaOrientation.ANY) {
                            item(key = "f_orient") {
                                ActiveFilterPill(f.orientation.label) {
                                    viewModel.updateFilters(orientation = MediaOrientation.ANY)
                                }
                            }
                        }
                        if (f.resolution != ResolutionFilter.ANY) {
                            item(key = "f_res") {
                                ActiveFilterPill(f.resolution.label) {
                                    viewModel.updateFilters(resolution = ResolutionFilter.ANY)
                                }
                            }
                        }
                        if (f.aspectRatio != AspectRatioFilter.ANY) {
                            item(key = "f_ratio") {
                                ActiveFilterPill(f.aspectRatio.label) {
                                    viewModel.updateFilters(aspectRatio = AspectRatioFilter.ANY)
                                }
                            }
                        }
                        if (f.dateFilter != DateFilter.ANY) {
                            item(key = "f_date") {
                                ActiveFilterPill(f.dateFilter.label) {
                                    viewModel.updateFilters(dateFilter = DateFilter.ANY)
                                }
                            }
                        }
                        f.providers.forEach { pid ->
                            item(key = "f_prov_${pid.id}") {
                                ActiveFilterPill(pid.shortName) {
                                    viewModel.updateFilters(providers = f.providers - pid)
                                }
                            }
                        }
                        item(key = "f_clear_all") {
                            TextButton(
                                onClick = viewModel::resetFilters,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("Reset", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // Direct one-tap search launch strip for YouTube, TikTok, X, Reddit, Instagram & more
                val activeQueryText = state.submittedQuery.ifBlank { state.queryInput.trim() }
                if (activeQueryText.isNotBlank()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        item(key = "ext_label") {
                            Text(
                                text = "Open on:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(ExternalPlatformCatalog.quickSearchStrip, key = { "ext_${it.id}" }) { plat ->
                            val customBase = credentials.customFrontendFor(plat.id)
                            Surface(
                                onClick = {
                                    ExternalActions.openExternalUrl(
                                        context,
                                        plat.buildSearchUrl(activeQueryText, customBase)
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(Color(plat.accentHex))
                                    )
                                    Text(
                                        text = plat.shortName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                state.suggestions.isNotEmpty() && state.queryInput != state.submittedQuery -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(state.suggestions, key = { it }) { suggestion ->
                            ListItem(
                                headlineContent = { Text(suggestion) },
                                leadingContent = { Icon(Icons.Outlined.Search, contentDescription = null) },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier.clickable {
                                    focusManager.clearFocus()
                                    viewModel.submitSearch(suggestion)
                                }
                            )
                        }
                    }
                }

                !state.hasSearched -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (recentSearches.isNotEmpty()) {
                            item(key = "recent_header") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Recent searches", style = MaterialTheme.typography.titleMedium)
                                    TextButton(onClick = viewModel::clearSearchHistory) {
                                        Text("Clear all")
                                    }
                                }
                            }
                            items(recentSearches, key = { "hist_${it.id}" }) { entry ->
                                ListItem(
                                    headlineContent = { Text(entry.query) },
                                    leadingContent = {
                                        Icon(
                                            Icons.Outlined.History,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    trailingContent = {
                                        IconButton(onClick = { viewModel.deleteHistoryEntry(entry.id) }) {
                                            Icon(
                                                Icons.Outlined.Close,
                                                contentDescription = "Remove search",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    modifier = Modifier.clickable {
                                        focusManager.clearFocus()
                                        viewModel.submitSearch(entry.query)
                                    }
                                )
                            }
                            item(key = "divider") { HorizontalDivider() }
                        }

                        item(key = "suggestions") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Try searching", style = MaterialTheme.typography.titleMedium)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SearchViewModel.curatedSuggestions.take(12).forEach { topic ->
                                        AssistChip(
                                            onClick = {
                                                focusManager.clearFocus()
                                                viewModel.submitSearch(topic)
                                            },
                                            label = { Text(topic) }
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "visual_search_card") {
                            OutlinedButton(
                                onClick = onOpenVisualSearch,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Outlined.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Search using an image or URL")
                            }
                        }
                    }
                }

                state.isLoading -> LoadingSkeletonGrid(gridDensity = prefs.gridDensity)

                state.fatalError != null -> ErrorStateView(
                    title = "Search couldn't complete",
                    message = state.fatalError.orEmpty(),
                    onRetry = viewModel::retry,
                    secondaryLabel = "Providers",
                    onSecondary = onOpenProviders
                )

                state.items.isEmpty() -> EmptyStateView(
                    icon = Icons.Outlined.SearchOff,
                    title = "No results for \"${state.submittedQuery}\"",
                    subtitle = "Try broader keywords, switch media type, or relax resolution/aspect filters.",
                    actionLabel = if (state.filters.activeFilterCount > 0) "Reset filters" else null,
                    onAction = if (state.filters.activeFilterCount > 0) viewModel::resetFilters else null
                )

                else -> MediaStaggeredGrid(
                    items = state.items,
                    savedIds = savedIds,
                    gridDensity = prefs.gridDensity,
                    autoplayGifs = prefs.autoplayGifs,
                    isLoadingMore = state.isLoadingMore,
                    hasMore = state.hasMore,
                    onLoadMore = viewModel::loadMore,
                    onItemClick = { item ->
                        viewModel.prepareViewerQueue()
                        onOpenViewer(item)
                    },
                    onBookmarkClick = viewModel::toggleBookmark,
                    onMoreClick = { actionTarget = it },
                    headerContent = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp, start = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${state.items.size} loaded · ${state.activeProviders.joinToString(" · ") { it.shortName }}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                if (state.filters.activeFilterCount > 0) {
                                    TextButton(
                                        onClick = viewModel::resetFilters,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Text("Reset", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                            if (state.providerErrors.isNotEmpty()) {
                                PartialProviderErrorBanner(
                                    errors = state.providerErrors,
                                    onRetry = viewModel::retry
                                )
                            }
                        }
                    }
                )
            }
        }
    }

    if (showFiltersSheet) {
        SearchFiltersSheet(
            current = state.filters,
            providerInfos = providerInfos,
            onDismiss = { showFiltersSheet = false },
            onApply = { updated ->
                showFiltersSheet = false
                viewModel.updateFilters(updated)
            },
            onReset = {
                showFiltersSheet = false
                viewModel.resetFilters()
            }
        )
    }

    actionTarget?.let { item ->
        MediaQuickActionSheet(
            item = item,
            isBookmarked = item.id in savedIds,
            isFavorite = item.id in favoriteIds,
            onDismiss = { actionTarget = null },
            onViewDetails = {
                viewModel.prepareViewerQueue()
                onOpenDetails(item)
            },
            onToggleBookmark = { viewModel.toggleBookmark(item) },
            onToggleFavorite = { viewModel.toggleFavorite(item) },
            onAddToCollection = {
                viewModel.setCollectionSheetTarget(item.id)
                collectionTarget = item
            },
            onDownload = {
                if (item.downloadPermission == DownloadPermission.ALLOWED) {
                    viewModel.enqueueDownload(item)
                } else {
                    ExternalActions.openExternalUrl(context, item.sourceUrl)
                }
            },
            onShare = { ExternalActions.shareMedia(context, item) },
            onCopyUrl = {
                ExternalActions.copyToClipboard(context, "Media URL", item.fullUrl ?: item.streamUrl ?: item.sourceUrl)
            },
            onOpenSource = { ExternalActions.openExternalUrl(context, item.sourceUrl) }
        )
    }

    collectionTarget?.let { item ->
        AddToCollectionSheet(
            collections = collections,
            selectedCollectionIds = selectedCollectionIds,
            onDismiss = {
                collectionTarget = null
                viewModel.setCollectionSheetTarget(null)
            },
            onToggleCollection = { colId, add -> viewModel.toggleCollectionMembership(colId, item, add) },
            onCreateCollection = { name, desc -> viewModel.createCollectionAndAdd(name, desc, item) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SearchFiltersSheet(
    current: SearchFilters,
    providerInfos: List<ProviderInfo>,
    onDismiss: () -> Unit,
    onApply: (SearchFilters) -> Unit,
    onReset: () -> Unit
) {
    var draft by remember(current) { mutableStateOf(current) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Search Filters", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onReset) { Text("Reset all") }
            }

            FilterSection("Sort by") {
                SortOption.entries.forEach { sort ->
                    FilterChip(
                        selected = draft.sortOption == sort,
                        onClick = { draft = draft.copy(sortOption = sort) },
                        label = { Text(sort.label) }
                    )
                }
            }

            FilterSection("Sources (empty = all enabled)") {
                providerInfos.forEach { info ->
                    val needsKey = info.status == ProviderStatus.REQUIRES_API_KEY
                    val selected = info.id in draft.providers
                    FilterChip(
                        selected = selected,
                        enabled = !needsKey,
                        onClick = {
                            val next = draft.providers.toMutableSet()
                            if (!next.add(info.id)) next.remove(info.id)
                            draft = draft.copy(providers = next)
                        },
                        leadingIcon = if (needsKey) {
                            { Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        } else null,
                        label = { Text(info.id.shortName) }
                    )
                }
            }

            FilterSection("Orientation") {
                MediaOrientation.entries.forEach { orientation ->
                    FilterChip(
                        selected = draft.orientation == orientation,
                        onClick = { draft = draft.copy(orientation = orientation) },
                        label = { Text(orientation.label) }
                    )
                }
            }

            FilterSection("Minimum resolution (when supplied)") {
                ResolutionFilter.entries.forEach { res ->
                    FilterChip(
                        selected = draft.resolution == res,
                        onClick = { draft = draft.copy(resolution = res) },
                        label = { Text(res.label) }
                    )
                }
            }

            FilterSection("Aspect ratio") {
                AspectRatioFilter.entries.forEach { ratio ->
                    FilterChip(
                        selected = draft.aspectRatio == ratio,
                        onClick = { draft = draft.copy(aspectRatio = ratio) },
                        label = { Text(ratio.label) }
                    )
                }
            }

            FilterSection("Date range (where supported)") {
                DateFilter.entries.forEach { date ->
                    FilterChip(
                        selected = draft.dateFilter == date,
                        onClick = { draft = draft.copy(dateFilter = date) },
                        label = { Text(date.label) }
                    )
                }
            }

            Button(
                onClick = { onApply(draft) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Apply filters")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun ActiveFilterPill(
    label: String,
    onRemove: () -> Unit
) {
    InputChip(
        selected = true,
        onClick = onRemove,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        trailingIcon = {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Remove $label filter",
                modifier = Modifier.size(14.dp)
            )
        },
        shape = RoundedCornerShape(16.dp)
    )
}

