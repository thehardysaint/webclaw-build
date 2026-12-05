package com.hardysaint.webclaw.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.hardysaint.webclaw.domain.model.MediaItem
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaResultsGrid(
    items: List<MediaItem>,
    savedIds: Set<String>,
    columns: Int,
    onOpen: (MediaItem) -> Unit,
    onToggleSaved: (MediaItem) -> Unit,
    onLoadMore: (() -> Unit)? = null,
    isLoadingMore: Boolean = false,
    modifier: Modifier = Modifier,
    onRemoveFromCollection: ((MediaItem) -> Unit)? = null,
) {
    val gridState = rememberLazyStaggeredGridState()

    LaunchedEffect(gridState, items.size, onLoadMore == null) {
        if (onLoadMore == null) return@LaunchedEffect
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .filterNotNull()
            .distinctUntilChanged()
            .collect { lastVisible ->
                if (onLoadMore != null && items.isNotEmpty() && lastVisible >= items.lastIndex - 5) onLoadMore()
            }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(columns.coerceIn(2, 4)),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalItemSpacing = 12.dp,
        ) {
            items(
                count = items.size,
                key = { index -> items[index].id },
            ) { index ->
                val item = items[index]
                MediaTile(
                    item = item,
                    isSaved = item.id in savedIds,
                    onOpen = { onOpen(item) },
                    onToggleSaved = { onToggleSaved(item) },
                    onRemoveFromCollection = onRemoveFromCollection?.let { remove -> { remove(item) } },
                )
            }
        }
        if (isLoadingMore) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
                color = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}
