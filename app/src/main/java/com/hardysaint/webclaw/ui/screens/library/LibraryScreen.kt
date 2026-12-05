package com.hardysaint.webclaw.ui.screens.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.ui.components.BrandHeader
import com.hardysaint.webclaw.ui.components.EmptyState
import com.hardysaint.webclaw.ui.components.MediaResultsGrid

private enum class LibraryTab(val label: String) {
    SAVED("Saved"),
    FAVORITES("Favorites"),
    RECENT("Recently viewed"),
}

@Composable
fun LibraryScreen(
    savedIds: Set<String>,
    gridColumns: Int,
    onOpenMedia: (MediaItem) -> Unit,
    onToggleSaved: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val saved by viewModel.saved.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableStateOf(LibraryTab.SAVED) }
    val items = when (selectedTab) {
        LibraryTab.SAVED -> saved
        LibraryTab.FAVORITES -> favorites
        LibraryTab.RECENT -> history
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
            BrandHeader(
                title = "Library",
                subtitle = "SAVED LOCALLY, SOURCED ONLINE",
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LibraryTab.entries.forEach { tab ->
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    label = { Text(tab.label) },
                )
            }
        }
        Spacer(Modifier.size(6.dp))
        if (selectedTab == LibraryTab.SAVED) {
            Text(
                "Bookmarks keep a source link and available metadata; they don’t download the file.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
            )
        }
        if (items.isEmpty()) {
            val (title, message) = when (selectedTab) {
                LibraryTab.SAVED -> "Nothing saved yet" to "Use the bookmark button on a tile or media page to keep a source reference here."
                LibraryTab.FAVORITES -> "No favorites yet" to "Mark a saved media item as a favorite from its viewer."
                LibraryTab.RECENT -> "No viewing history" to "Media you open will appear here. History stays on this device."
            }
            EmptyState(title, message, modifier = Modifier.weight(1f))
        } else {
            MediaResultsGrid(
                items = items,
                savedIds = savedIds,
                columns = gridColumns,
                onOpen = onOpenMedia,
                onToggleSaved = onToggleSaved,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
