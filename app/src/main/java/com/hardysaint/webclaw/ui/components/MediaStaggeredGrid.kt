package com.hardysaint.webclaw.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.hardysaint.webclaw.domain.model.GridDensity
import com.hardysaint.webclaw.domain.model.MediaItem
import kotlinx.coroutines.launch

@Composable
fun rememberGridColumnCount(density: GridDensity): Int {
    val widthPx = LocalWindowInfo.current.containerSize.width
    val widthDp = with(LocalDensity.current) { widthPx.toDp() }
    return when {
        widthDp >= 840.dp -> density.expandedColumns
        widthDp >= 600.dp -> density.mediumColumns
        else -> density.compactColumns
    }
}

@Composable
fun MediaStaggeredGrid(
    items: List<MediaItem>,
    savedIds: Set<String>,
    gridDensity: GridDensity,
    autoplayGifs: Boolean,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    onLoadMore: () -> Unit,
    onItemClick: (MediaItem) -> Unit,
    onBookmarkClick: (MediaItem) -> Unit,
    onMoreClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    gridState: LazyStaggeredGridState = rememberLazyStaggeredGridState(),
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    showScrollToTop: Boolean = true,
    headerContent: (@Composable () -> Unit)? = null
) {
    val columns = rememberGridColumnCount(gridDensity)
    val isCompactCards = columns >= 3
    val scope = rememberCoroutineScope()

    val shouldLoadMore by remember(items.size, hasMore, isLoadingMore) {
        derivedStateOf {
            if (!hasMore || isLoadingMore || items.isEmpty()) return@derivedStateOf false
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= (items.size - (columns * 3)).coerceAtLeast(0)
        }
    }

    val canScrollToTop by remember {
        derivedStateOf { gridState.firstVisibleItemIndex >= 8 }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore()
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(columns),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(if (isCompactCards) 7.dp else 10.dp),
            verticalItemSpacing = if (isCompactCards) 7.dp else 10.dp
        ) {
            if (headerContent != null) {
                item(key = "grid_header", span = StaggeredGridItemSpan.FullLine) {
                    headerContent()
                }
            }

            items(
                items = items,
                key = { it.id },
                contentType = { it.mediaType.ordinal * 8 + it.playbackMode.ordinal }
            ) { item ->
                val isSaved = item.id in savedIds
                val handleClick = remember(item, onItemClick) { { onItemClick(item) } }
                val handleBookmark = remember(item, onBookmarkClick) { { onBookmarkClick(item) } }
                val handleMore = remember(item, onMoreClick) { { onMoreClick(item) } }
                MediaCard(
                    item = item,
                    isBookmarked = isSaved,
                    autoplayGifs = autoplayGifs,
                    onClick = handleClick,
                    onBookmarkClick = handleBookmark,
                    onMoreClick = handleMore,
                    compact = isCompactCards
                )
            }

            if (isLoadingMore) {
                item(key = "loading_more", span = StaggeredGridItemSpan.FullLine) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(9.dp))
                                Text(
                                    text = "Loading more media…",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else if (hasMore && items.isNotEmpty()) {
                item(key = "load_more_trigger", span = StaggeredGridItemSpan.FullLine) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        TextButton(onClick = onLoadMore) {
                            Text("Load more results")
                        }
                    }
                }
            } else if (items.isNotEmpty()) {
                item(key = "end_of_feed", span = StaggeredGridItemSpan.FullLine) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "End of feed · ${items.size} items",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }

        if (showScrollToTop) {
            AnimatedVisibility(
                visible = canScrollToTop,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 14.dp, bottom = 14.dp)
            ) {
                Surface(
                    onClick = { scope.launch { gridState.animateScrollToItem(0) } },
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.94f),
                    shadowElevation = 6.dp,
                    modifier = Modifier.border(
                        0.75.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(20.dp)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ArrowUpward,
                            contentDescription = "Back to top",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Top",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
