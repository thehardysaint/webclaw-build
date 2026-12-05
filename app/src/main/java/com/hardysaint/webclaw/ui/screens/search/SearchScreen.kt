package com.hardysaint.webclaw.ui.screens.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaSort
import com.hardysaint.webclaw.ui.components.BrandHeader
import com.hardysaint.webclaw.ui.components.EmptyState
import com.hardysaint.webclaw.ui.components.ErrorState
import com.hardysaint.webclaw.ui.components.MediaGridSkeleton
import com.hardysaint.webclaw.ui.components.MediaFilterRow
import com.hardysaint.webclaw.ui.components.MediaResultsGrid
import com.hardysaint.webclaw.ui.components.SortMenu

@Composable
fun SearchScreen(
    savedIds: Set<String>,
    gridColumns: Int,
    onOpenMedia: (MediaItem) -> Unit,
    onToggleSaved: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrandHeader(
                title = "Search",
                subtitle = "LOOK ACROSS THE COMMONS CATALOG",
                modifier = Modifier.weight(1f),
            )
            SortMenu(selected = state.sort, onSelect = viewModel::selectSort)
        }
        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::updateQuery,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(18.dp),
            singleLine = true,
            placeholder = { Text("Try space photography or architecture") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateQuery("") }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Clear query")
                        }
                    }
                    IconButton(onClick = {
                        viewModel.submit()
                        keyboard?.hide()
                    }) {
                        Icon(Icons.Outlined.Search, contentDescription = "Search")
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                viewModel.submit()
                keyboard?.hide()
            }),
        )
        Spacer(Modifier.size(12.dp))
        MediaFilterRow(selected = state.filter, onSelect = viewModel::selectFilter)
        Spacer(Modifier.size(8.dp))

        if (!state.hasSearched && state.recentSearches.isNotEmpty()) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Text(
                    text = "RECENT SEARCHES",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                )
                LazyRow(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.recentSearches, key = { it }) { query ->
                        AssistChip(
                            onClick = {
                                viewModel.submit(query)
                                keyboard?.hide()
                            },
                            label = { Text(query, maxLines = 1) },
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.isLoading -> MediaGridSkeleton(columns = gridColumns)
                state.error != null && state.items.isEmpty() -> ErrorState(
                    message = state.error.orEmpty(),
                    onRetry = { viewModel.submit() },
                )
                !state.hasSearched -> EmptyState(
                    title = "Search the open visual web",
                    message = "Search real files indexed by Wikimedia Commons. Source details and available license information stay attached to every result.",
                )
                state.items.isEmpty() -> EmptyState(
                    title = "No results for that query",
                    message = "Try fewer words or another media type. Search results come directly from Wikimedia Commons.",
                )
                else -> Column(Modifier.fillMaxSize()) {
                    Text(
                        text = when (state.sort) {
                            MediaSort.RELEVANCE -> "Wikimedia Commons · relevance"
                            MediaSort.RECENT -> "Wikimedia Commons · recently uploaded"
                            MediaSort.RANDOM -> "Wikimedia Commons · random"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 4.dp),
                    )
                    state.error?.let { message ->
                        Text(message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
                    }
                    state.providerIssues.firstOrNull()?.let { issue ->
                        Text(
                            "${issue.providerName}: ${issue.message}",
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
        }
    }
}
