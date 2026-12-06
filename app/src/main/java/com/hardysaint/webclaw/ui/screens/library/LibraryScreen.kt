package com.hardysaint.webclaw.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hardysaint.webclaw.ui.components.WebClawMediaImage
import com.hardysaint.webclaw.core.util.ExternalActions
import com.hardysaint.webclaw.core.util.FormatUtils
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.SavedSortOrder
import com.hardysaint.webclaw.ui.components.EmptyStateView
import com.hardysaint.webclaw.ui.components.MediaStaggeredGrid
import com.hardysaint.webclaw.ui.components.MediaTypeFilterRow

private enum class LibraryTab(val title: String) {
    BOOKMARKS("Bookmarks"),
    DOWNLOADS("Downloaded"),
    FAVORITES("Favorites"),
    RECENT("Recent"),
    BOARDS("Boards")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    initialTab: Int = 0,
    onConsumeInitialTab: () -> Unit = {},
    onOpenViewer: (MediaItem) -> Unit,
    onOpenDetails: (MediaItem) -> Unit,
    onOpenDownloadsManager: () -> Unit,
    onOpenCollection: (Long) -> Unit,
    onOpenHistory: () -> Unit,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val savedMedia by viewModel.savedMedia.collectAsStateWithLifecycle()
    val savedIds by viewModel.savedIds.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val downloads by viewModel.completedDownloads.collectAsStateWithLifecycle()
    val history by viewModel.viewHistory.collectAsStateWithLifecycle()
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val typeFilter by viewModel.mediaTypeFilter.collectAsStateWithLifecycle()
    val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, LibraryTab.entries.lastIndex)) }
    var sortMenuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(initialTab) {
        if (initialTab > 0) {
            selectedTab = initialTab.coerceIn(0, LibraryTab.entries.lastIndex)
            onConsumeInitialTab()
        }
    }

    Scaffold(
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
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Library", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "Online bookmarks vs. local device files",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onOpenHistory) {
                        Icon(Icons.Outlined.History, contentDescription = "Full browsing history")
                    }
                    IconButton(onClick = onOpenDownloadsManager) {
                        Icon(Icons.Outlined.Download, contentDescription = "Download manager")
                    }
                }

                SecondaryScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    edgePadding = 12.dp,
                    containerColor = MaterialTheme.colorScheme.background
                ) {
                    LibraryTab.entries.forEachIndexed { idx, tab ->
                        val count = when (tab) {
                            LibraryTab.BOOKMARKS -> savedMedia.size
                            LibraryTab.DOWNLOADS -> downloads.size
                            LibraryTab.FAVORITES -> favorites.size
                            LibraryTab.RECENT -> history.size
                            LibraryTab.BOARDS -> collections.size
                        }
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = { Text("${tab.title} ($count)") }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (LibraryTab.entries[selectedTab]) {
                LibraryTab.BOOKMARKS -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = viewModel::setSearchQuery,
                            placeholder = { Text("Search online bookmarks…") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Box {
                            IconButton(onClick = { sortMenuOpen = true }) {
                                Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = "Sort bookmarks")
                            }
                            DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                                SavedSortOrder.entries.forEach { order ->
                                    DropdownMenuItem(
                                        text = { Text(order.label + if (order == sortOrder) " ✓" else "") },
                                        onClick = { sortMenuOpen = false; viewModel.setSortOrder(order) }
                                    )
                                }
                            }
                        }
                    }

                    MediaTypeFilterRow(
                        selected = typeFilter,
                        onSelect = viewModel::setMediaTypeFilter,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )

                    StorageDistinctionPill(
                        icon = Icons.Outlined.CloudQueue,
                        text = "Online references — stored as metadata & source URLs (not downloaded files)."
                    )

                    if (savedMedia.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Outlined.BookmarkBorder,
                            title = "No saved online media",
                            subtitle = "Tap the bookmark icon on any card to save a lightweight link here."
                        )
                    } else {
                        MediaStaggeredGrid(
                            items = savedMedia,
                            savedIds = savedIds,
                            gridDensity = prefs.gridDensity,
                            autoplayGifs = prefs.autoplayGifs,
                            isLoadingMore = false,
                            hasMore = false,
                            onLoadMore = {},
                            onItemClick = { item ->
                                viewModel.prepareQueue(savedMedia)
                                onOpenViewer(item)
                            },
                            onBookmarkClick = viewModel::toggleBookmark,
                            onMoreClick = onOpenDetails
                        )
                    }
                }

                LibraryTab.DOWNLOADS -> {
                    Spacer(Modifier.height(8.dp))
                    StorageDistinctionPill(
                        icon = Icons.Outlined.DownloadDone,
                        text = "Local files saved to device storage — available offline."
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        OutlinedButton(onClick = onOpenDownloadsManager) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open download queue")
                        }
                    }
                    if (downloads.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Outlined.Folder,
                            title = "No downloaded files",
                            subtitle = "Files you download from authorized sources appear here separately from bookmarks."
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(downloads, key = { it.id }) { record ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainer)
                                        .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                                        .clickable {
                                            record.localUri?.let { uri ->
                                                ExternalActions.openLocalUri(context, uri, record.mimeType)
                                            }
                                        }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    WebClawMediaImage(
                                        candidateUrls = listOfNotNull(record.localUri, record.thumbnailUrl),
                                        contentDescription = record.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(record.fileName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            listOfNotNull(
                                                record.providerId.shortName,
                                                FormatUtils.formatFileSize(record.downloadedBytes),
                                                record.destinationFolder
                                            ).joinToString(" · "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteDownload(record.id, deleteFile = true) }) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "Delete file", modifier = Modifier.size(19.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                LibraryTab.FAVORITES -> {
                    if (favorites.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Outlined.FavoriteBorder,
                            title = "No favorites yet",
                            subtitle = "Heart your favorite images, videos, or GIFs in the viewer or details page."
                        )
                    } else {
                        MediaStaggeredGrid(
                            items = favorites,
                            savedIds = savedIds,
                            gridDensity = prefs.gridDensity,
                            autoplayGifs = prefs.autoplayGifs,
                            isLoadingMore = false,
                            hasMore = false,
                            onLoadMore = {},
                            onItemClick = { item ->
                                viewModel.prepareQueue(favorites)
                                onOpenViewer(item)
                            },
                            onBookmarkClick = viewModel::toggleFavorite,
                            onMoreClick = onOpenDetails
                        )
                    }
                }

                LibraryTab.RECENT -> {
                    if (history.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Outlined.History,
                            title = "No recently viewed media",
                            subtitle = "Items you open in the viewer appear here. History stays strictly local on your device."
                        )
                    } else {
                        val recentItems = history.map { it.media }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Stored locally", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(onClick = viewModel::clearViewHistory) { Text("Clear history") }
                        }
                        MediaStaggeredGrid(
                            items = recentItems,
                            savedIds = savedIds,
                            gridDensity = prefs.gridDensity,
                            autoplayGifs = prefs.autoplayGifs,
                            isLoadingMore = false,
                            hasMore = false,
                            onLoadMore = {},
                            onItemClick = { item ->
                                viewModel.prepareQueue(recentItems)
                                onOpenViewer(item)
                            },
                            onBookmarkClick = viewModel::toggleBookmark,
                            onMoreClick = onOpenDetails
                        )
                    }
                }

                LibraryTab.BOARDS -> {
                    if (collections.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Outlined.CollectionsBookmark,
                            title = "No collections created",
                            subtitle = "Switch to the Boards tab to create custom collections."
                        )
                    } else {
                        LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(collections, key = { it.id }) { col ->
                                ListItem(
                                    headlineContent = { Text(col.name) },
                                    supportingContent = { Text("${col.itemCount} items") },
                                    leadingContent = {
                                        if (col.coverImageUrl != null) {
                                            WebClawMediaImage(
                                                candidateUrls = listOf(col.coverImageUrl),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp))
                                            )
                                        } else {
                                            Icon(Icons.Outlined.CollectionsBookmark, contentDescription = null)
                                        }
                                    },
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainer)
                                        .clickable { onOpenCollection(col.id) },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageDistinctionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    onOpenViewer: (MediaItem) -> Unit,
    onRunSearch: (String) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val views by viewModel.viewHistory.collectAsStateWithLifecycle()
    val searches by viewModel.searchHistory.collectAsStateWithLifecycle()
    val providers by viewModel.recentProviders.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Browsing History") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (views.isNotEmpty() || searches.isNotEmpty()) {
                        TextButton(onClick = {
                            viewModel.clearViewHistory()
                            viewModel.clearSearchHistory()
                        }) {
                            Text("Clear all")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (views.isEmpty() && searches.isEmpty()) {
            EmptyStateView(
                icon = Icons.Outlined.History,
                title = "History is empty",
                subtitle = "Your browsing and search history is stored locally only and never sent to analytics.",
                modifier = Modifier.padding(innerPadding)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (providers.isNotEmpty()) {
                    item(key = "recent_providers") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Recently visited providers", style = MaterialTheme.typography.titleMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(providers, key = { it.id }) { p ->
                                    AssistChip(onClick = {}, label = { Text(p.displayName) })
                                }
                            }
                        }
                    }
                }

                if (searches.isNotEmpty()) {
                    item(key = "search_hdr") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Past searches", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = viewModel::clearSearchHistory) { Text("Clear") }
                        }
                    }
                    items(searches, key = { "sq_${it.id}" }) { entry ->
                        ListItem(
                            headlineContent = { Text(entry.query) },
                            leadingContent = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            trailingContent = {
                                IconButton(onClick = { viewModel.deleteSearchEntry(entry.id) }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Delete search", modifier = Modifier.size(18.dp))
                                }
                            },
                            modifier = Modifier.clickable { onRunSearch(entry.query) }
                        )
                    }
                    item(key = "sep") { HorizontalDivider() }
                }

                if (views.isNotEmpty()) {
                    item(key = "views_hdr") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Recently opened media", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = viewModel::clearViewHistory) { Text("Clear") }
                        }
                    }
                    items(views, key = { "vw_${it.media.id}" }) { entry ->
                        ListItem(
                            headlineContent = { Text(entry.media.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text("${entry.media.providerId.displayName} · ${entry.media.mediaType.shortBadge}") },
                            leadingContent = {
                                WebClawMediaImage(
                                    candidateUrls = entry.media.imageCandidateUrls(preferAnimated = false),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp))
                                )
                            },
                            trailingContent = {
                                IconButton(onClick = { viewModel.deleteViewEntry(entry.media.id) }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Delete entry", modifier = Modifier.size(18.dp))
                                }
                            },
                            modifier = Modifier.clickable {
                                viewModel.prepareQueue(views.map { it.media })
                                onOpenViewer(entry.media)
                            }
                        )
                    }
                }
            }
        }
    }
}
