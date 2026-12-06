package com.hardysaint.webclaw.ui.screens.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hardysaint.webclaw.domain.model.AppPreferences
import com.hardysaint.webclaw.domain.model.DownloadRecord
import com.hardysaint.webclaw.domain.model.MediaCollection
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.domain.model.SavedSortOrder
import com.hardysaint.webclaw.domain.model.SearchHistoryItem
import com.hardysaint.webclaw.domain.model.ViewHistoryItem
import com.hardysaint.webclaw.domain.repository.DownloadRepository
import com.hardysaint.webclaw.domain.repository.HistoryRepository
import com.hardysaint.webclaw.domain.repository.LibraryRepository
import com.hardysaint.webclaw.domain.repository.MediaDiscoveryRepository
import com.hardysaint.webclaw.domain.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val historyRepository: HistoryRepository,
    private val downloadRepository: DownloadRepository,
    private val discoveryRepository: MediaDiscoveryRepository,
    preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _mediaTypeFilter = MutableStateFlow<MediaType?>(null)
    val mediaTypeFilter: StateFlow<MediaType?> = _mediaTypeFilter.asStateFlow()

    private val _sortOrder = MutableStateFlow(SavedSortOrder.RECENTLY_SAVED)
    val sortOrder: StateFlow<SavedSortOrder> = _sortOrder.asStateFlow()

    val preferences: StateFlow<AppPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPreferences())

    val savedMedia: StateFlow<List<MediaItem>> = combine(_searchQuery, _mediaTypeFilter, _sortOrder) { q, type, sort ->
        Triple(q, type, sort)
    }.flatMapLatest { (q, type, sort) ->
        libraryRepository.observeSavedMedia(query = q, mediaType = type, sortOrder = sort)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val savedIds: StateFlow<Set<String>> = libraryRepository.observeSavedIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val favorites: StateFlow<List<MediaItem>> = libraryRepository.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val collections: StateFlow<List<MediaCollection>> = libraryRepository.observeCollections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val completedDownloads: StateFlow<List<DownloadRecord>> = downloadRepository.observeCompletedDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val viewHistory: StateFlow<List<ViewHistoryItem>> = historyRepository.observeViewHistory(60)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val searchHistory: StateFlow<List<SearchHistoryItem>> = historyRepository.observeSearchHistory(40)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentProviders: StateFlow<List<ProviderId>> = historyRepository.observeRecentProviders(8)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun setMediaTypeFilter(type: MediaType?) { _mediaTypeFilter.value = type }
    fun setSortOrder(order: SavedSortOrder) { _sortOrder.value = order }

    fun prepareQueue(items: List<MediaItem>) {
        discoveryRepository.cacheMediaList(items, setAsActiveQueue = true)
    }

    fun toggleBookmark(item: MediaItem) {
        viewModelScope.launch { libraryRepository.toggleBookmark(item) }
    }

    fun toggleFavorite(item: MediaItem) {
        viewModelScope.launch { libraryRepository.toggleFavorite(item) }
    }

    fun deleteViewEntry(mediaId: String) {
        viewModelScope.launch { historyRepository.deleteViewEntry(mediaId) }
    }

    fun clearViewHistory() {
        viewModelScope.launch { historyRepository.clearViewHistory() }
    }

    fun deleteSearchEntry(id: Long) {
        viewModelScope.launch { historyRepository.deleteSearchEntry(id) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { historyRepository.clearSearchHistory() }
    }

    fun deleteDownload(id: Long, deleteFile: Boolean) {
        viewModelScope.launch { downloadRepository.deleteDownload(id, deleteFile) }
    }
}
