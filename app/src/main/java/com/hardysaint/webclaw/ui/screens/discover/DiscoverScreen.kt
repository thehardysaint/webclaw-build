package com.hardysaint.webclaw.ui.screens.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.ui.components.BrandHeader
import com.hardysaint.webclaw.ui.components.EmptyState
import com.hardysaint.webclaw.ui.components.ErrorState
import com.hardysaint.webclaw.ui.components.MediaGridSkeleton
import com.hardysaint.webclaw.ui.components.MediaFilterRow
import com.hardysaint.webclaw.ui.components.MediaResultsGrid
import com.hardysaint.webclaw.ui.components.SortMenu

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun DiscoverScreen(
    savedIds: Set<String>,
    gridColumns: Int,
    onOpenMedia: (MediaItem) -> Unit,
    onToggleSaved: (MediaItem) -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DiscoverViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val refreshState = rememberPullRefreshState(
        refreshing = state.isRefreshing,
        onRefresh = viewModel::refresh,
    )

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BrandHeader(
                title = "WebClaw",
                subtitle = "A WINDOW INTO THE VISUAL WEB",
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onOpenSearch) {
                Icon(Icons.Outlined.Search, contentDescription = "Search media")
            }
            IconButton(onClick = viewModel::refresh) {
                Icon(Icons.Outlined.Refresh, contentDescription = "Refresh discovery")
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(50),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Spacer(
                        Modifier
                            .size(7.dp)
                            .background(MaterialTheme.colorScheme.secondary, CircleShape),
                    )
                    Text("Wikimedia Commons · public catalog", style = MaterialTheme.typography.labelSmall)
                }
            }
            Spacer(Modifier.weight(1f))
            SortMenu(selected = state.sort, onSelect = viewModel::selectSort)
        }
        MediaFilterRow(selected = state.filter, onSelect = viewModel::selectFilter)
        Spacer(Modifier.size(8.dp))

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pullRefresh(refreshState),
        ) {
            when {
                state.isLoading && state.items.isEmpty() -> MediaGridSkeleton(columns = gridColumns)
                state.error != null && state.items.isEmpty() -> ErrorState(
                    message = state.error.orEmpty(),
                    onRetry = viewModel::refresh,
                )
                state.items.isEmpty() -> EmptyState(
                    title = "Nothing surfaced yet",
                    message = "Try another media filter or refresh the Commons catalog.",
                    actionLabel = "Refresh",
                    onAction = viewModel::refresh,
                )
                else -> Column(Modifier.fillMaxSize()) {
                    state.error?.let { message ->
                        Text(
                            text = message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                        )
                    }
                    state.providerIssues.firstOrNull()?.let { issue ->
                        Text(
                            text = "${issue.providerName}: ${issue.message}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                        )
                    }
                    MediaResultsGrid(
                        items = state.items,
                        savedIds = savedIds,
                        columns = gridColumns,
                        onOpen = onOpenMedia,
                        onToggleSaved = onToggleSaved,
                        onLoadMore = viewModel::loadMore,
                        isLoadingMore = state.isLoadingMore,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            PullRefreshIndicator(
                refreshing = state.isRefreshing,
                state = refreshState,
                modifier = Modifier.align(Alignment.TopCenter),
                backgroundColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
