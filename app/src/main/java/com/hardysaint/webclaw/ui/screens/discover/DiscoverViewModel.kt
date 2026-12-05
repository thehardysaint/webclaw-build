package com.hardysaint.webclaw.ui.screens.discover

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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DiscoverUiState(
    val items: List<MediaItem> = emptyList(),
    val filter: MediaFilter = MediaFilter.ALL,
    val sort: MediaSort = MediaSort.RANDOM,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val nextPageToken: String? = null,
    val error: String? = null,
    val providerIssues: List<ProviderIssue> = emptyList(),
)

@HiltViewModel
class DiscoverViewModel @Inject constructor(
    private val repository: MediaRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(DiscoverUiState())
    val state: StateFlow<DiscoverUiState> = mutableState.asStateFlow()
    private var requestJob: Job? = null

    init {
        refresh()
    }

    fun selectFilter(filter: MediaFilter) {
        if (mutableState.value.filter == filter) return
        mutableState.update { it.copy(filter = filter) }
        refresh()
    }

    fun selectSort(sort: MediaSort) {
        if (mutableState.value.sort == sort) return
        mutableState.update { it.copy(sort = sort) }
        refresh()
    }

    fun refresh() {
        requestJob?.cancel()
        requestJob = viewModelScope.launch {
            val old = mutableState.value
            mutableState.update {
                it.copy(
                    isLoading = it.items.isEmpty(),
                    isRefreshing = it.items.isNotEmpty(),
                    isLoadingMore = false,
                    nextPageToken = null,
                    error = null,
                    providerIssues = emptyList(),
                )
            }
            try {
                val page = repository.search(
                    query = "",
                    filter = old.filter,
                    sort = old.sort,
                )
                mutableState.update {
                    it.copy(
                        items = page.items,
                        nextPageToken = page.nextPageToken,
                        providerIssues = page.providerIssues,
                        isLoading = false,
                        isRefreshing = false,
                        error = null,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutableState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        error = error.message ?: "Could not load media. Check your connection and try again.",
                    )
                }
            }
        }
    }

    fun loadMore() {
        val snapshot = mutableState.value
        val token = snapshot.nextPageToken ?: return
        if (snapshot.isLoading || snapshot.isRefreshing || snapshot.isLoadingMore) return
        requestJob = viewModelScope.launch {
            mutableState.update { it.copy(isLoadingMore = true) }
            try {
                val page: MediaSearchPage = repository.search(
                    query = "",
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
}
