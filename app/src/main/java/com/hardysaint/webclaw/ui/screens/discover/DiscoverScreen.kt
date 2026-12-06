package com.hardysaint.webclaw.ui.screens.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hardysaint.webclaw.core.util.ExternalActions
import com.hardysaint.webclaw.domain.model.DownloadPermission
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.SortOption
import com.hardysaint.webclaw.ui.components.AddToCollectionSheet
import com.hardysaint.webclaw.ui.components.EmptyStateView
import com.hardysaint.webclaw.ui.components.ErrorStateView
import com.hardysaint.webclaw.ui.components.LoadingSkeletonGrid
import com.hardysaint.webclaw.ui.components.MediaQuickActionSheet
import com.hardysaint.webclaw.ui.components.MediaStaggeredGrid
import com.hardysaint.webclaw.ui.components.MediaTypeFilterRow
import com.hardysaint.webclaw.ui.components.PartialProviderErrorBanner
import com.hardysaint.webclaw.ui.components.WebClawWordmark

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    reselectToken: Int = 0,
    onOpenViewer: (MediaItem) -> Unit,
    onOpenDetails: (MediaItem) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenProviders: () -> Unit,
    viewModel: DiscoverViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val savedIds by viewModel.savedIds.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val selectedCollectionIds by viewModel.selectedItemCollectionIds.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val gridState = rememberLazyStaggeredGridState()

    var sortMenuOpen by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<MediaItem?>(null) }
    var collectionTarget by remember { mutableStateOf<MediaItem?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(state.selectedMediaType, state.sortOption) {
        if (gridState.firstVisibleItemIndex > 0) {
            gridState.animateScrollToItem(0)
        }
    }

    LaunchedEffect(reselectToken) {
        if (reselectToken > 0) {
            gridState.animateScrollToItem(0)
        }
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
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WebClawWordmark(modifier = Modifier.weight(1f))
                    IconButton(onClick = onOpenSearch) {
                        Icon(Icons.Outlined.Search, contentDescription = "Search media")
                    }
                    Box {
                        IconButton(onClick = { sortMenuOpen = true }) {
                            Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = "Sort feed")
                        }
                        DropdownMenu(
                            expanded = sortMenuOpen,
                            onDismissRequest = { sortMenuOpen = false }
                        ) {
                            SortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    trailingIcon = {
                                        if (option == state.sortOption) {
                                            Icon(
                                                Icons.Outlined.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    },
                                    onClick = {
                                        sortMenuOpen = false
                                        viewModel.selectSort(option)
                                    }
                                )
                            }
                        }
                    }
                    IconButton(onClick = onOpenDownloads) {
                        Icon(Icons.Outlined.Download, contentDescription = "Downloads")
                    }
                }

                MediaTypeFilterRow(
                    selected = state.selectedMediaType,
                    onSelect = viewModel::selectMediaType,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                if (state.isSwitchingFilter) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                }
            }
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                state.isLoading -> LoadingSkeletonGrid(gridDensity = prefs.gridDensity)

                state.fatalError != null -> ErrorStateView(
                    title = "Couldn't load feed",
                    message = state.fatalError.orEmpty(),
                    onRetry = viewModel::retry,
                    secondaryLabel = "Providers",
                    onSecondary = onOpenProviders
                )

                state.items.isEmpty() -> EmptyStateView(
                    icon = Icons.Outlined.ImageSearch,
                    title = "No media matches this filter",
                    subtitle = "Try switching media type or enabling additional providers.",
                    actionLabel = "Show all media",
                    onAction = { viewModel.selectMediaType(null) }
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
                    gridState = gridState,
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 16.dp),
                    headerContent = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp, start = 2.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${state.sortOption.label} · ${state.activeProviders.size} active sources",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    onClick = onOpenProviders,
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Outlined.Tune,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "Sources",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                            if (state.providerErrors.isNotEmpty()) {
                                PartialProviderErrorBanner(
                                    errors = state.providerErrors,
                                    onRetry = viewModel::refresh
                                )
                            }
                        }
                    }
                )
            }
        }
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
                ExternalActions.copyToClipboard(
                    context,
                    "Media URL",
                    item.fullUrl ?: item.streamUrl ?: item.sourceUrl
                )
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
            onToggleCollection = { colId, add ->
                viewModel.toggleCollectionMembership(colId, item, add)
            },
            onCreateCollection = { name, desc ->
                viewModel.createCollectionAndAdd(name, desc, item)
            }
        )
    }
}
