package com.hardysaint.webclaw.ui.screens.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hardysaint.webclaw.domain.model.MediaFilter
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaSearchPage
import com.hardysaint.webclaw.domain.model.MediaSort
import com.hardysaint.webclaw.domain.model.ProviderIssue
import com.hardysaint.webclaw.domain.repository.MediaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val items: List<MediaItem> = emptyList(),
    val filter: MediaFilter = MediaFilter.ALL,
    val sort: MediaSort = MediaSort.RELEVANCE,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val nextPageToken: String? = null,
    val hasSearched: Boolean = false,
    val error: String? = null,
    val providerIssues: List<ProviderIssue> = emptyList(),
    val recentSearches: List<String> = emptyList(),
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: MediaRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val mutableState = MutableStateFlow(SearchUiState(query = savedStateHandle.get<String>("query").orEmpty()))
    val state: StateFlow<SearchUiState> = mutableState.asStateFlow()
    private var requestJob: Job? = null

    init {
        viewModelScope.launch {
            repository.observeRecentSearches().collect { queries ->
                mutableState.update { it.copy(recentSearches = queries) }
            }
        }
        savedStateHandle.get<String>("query")
            ?.takeIf(String::isNotBlank)
            ?.let(::submit)
    }

    fun updateQuery(query: String) {
        mutableState.update { it.copy(query = query.take(MAX_QUERY_LENGTH)) }
    }

    fun submit(query: String = mutableState.value.query) {
        val cleanQuery = query.trim().take(MAX_QUERY_LENGTH)
        if (cleanQuery.isBlank()) return
        requestJob?.cancel()
        mutableState.update { it.copy(query = cleanQuery) }
        requestJob = viewModelScope.launch {
            val snapshot = mutableState.value
            mutableState.update {
                it.copy(
                    isLoading = true,
                    isLoadingMore = false,
                    items = emptyList(),
                    nextPageToken = null,
                    error = null,
                    providerIssues = emptyList(),
                    hasSearched = true,
                )
            }
            try {
                repository.recordSearch(cleanQuery)
                val page = repository.search(cleanQuery, snapshot.filter, snapshot.sort)
                mutableState.update {
                    it.copy(
                        items = page.items,
                        nextPageToken = page.nextPageToken,
                        providerIssues = page.providerIssues,
                        isLoading = false,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutableState.update {
                    it.copy(isLoading = false, error = error.message ?: "Search failed. Try again.")
                }
            }
        }
    }

    fun selectFilter(filter: MediaFilter) {
        if (mutableState.value.filter == filter) return
        mutableState.update { it.copy(filter = filter) }
        if (mutableState.value.hasSearched) submit()
    }

    fun selectSort(sort: MediaSort) {
        if (mutableState.value.sort == sort) return
        mutableState.update { it.copy(sort = sort) }
        if (mutableState.value.hasSearched) submit()
    }

    fun loadMore() {
        val snapshot = mutableState.value
        val token = snapshot.nextPageToken ?: return
        if (snapshot.isLoading || snapshot.isLoadingMore || snapshot.query.isBlank()) return
        requestJob = viewModelScope.launch {
            mutableState.update { it.copy(isLoadingMore = true, error = null) }
            try {
                val page: MediaSearchPage = repository.search(
                    query = snapshot.query,
                    filter = snapshot.filter,
                    sort = snapshot.sort,
                    pageToken = token,
                )
                mutableState.update { current ->
                    current.copy(
                        items = (current.items + page.items).distinctBy(MediaItem::id),
                        nextPageToken = page.nextPageToken,
                        providerIssues = page.providerIssues,
                        isLoadingMore = false,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutableState.update {
                    it.copy(isLoadingMore = false, error = error.message ?: "Could not load more results.")
                }
            }
        }
    }

    private companion object {
        const val MAX_QUERY_LENGTH = 200
    }
}
