package com.hardysaint.webclaw.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hardysaint.webclaw.data.network.RuntimeCredentialsHolder
import com.hardysaint.webclaw.domain.model.AppPreferences
import com.hardysaint.webclaw.domain.model.ServiceCredentials
import com.hardysaint.webclaw.domain.model.AspectRatioFilter
import com.hardysaint.webclaw.domain.model.DateFilter
import com.hardysaint.webclaw.domain.model.MediaCollection
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaOrientation
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.ProviderError
import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.domain.model.ProviderInfo
import com.hardysaint.webclaw.domain.model.ResolutionFilter
import com.hardysaint.webclaw.domain.model.SearchFilters
import com.hardysaint.webclaw.domain.model.SearchHistoryItem
import com.hardysaint.webclaw.domain.model.SortOption
import com.hardysaint.webclaw.domain.repository.DownloadRepository
import com.hardysaint.webclaw.domain.repository.HistoryRepository
import com.hardysaint.webclaw.domain.repository.LibraryRepository
import com.hardysaint.webclaw.domain.repository.MediaDiscoveryRepository
import com.hardysaint.webclaw.domain.repository.PreferencesRepository
import com.hardysaint.webclaw.domain.usecase.DeduplicateMediaUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUiState(
    val queryInput: String = "",
    val submittedQuery: String = "",
    val hasSearched: Boolean = false,
    val filters: SearchFilters = SearchFilters(),
    val items: List<MediaItem> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val nextCursors: Map<ProviderId, String?> = emptyMap(),
    val activeProviders: List<ProviderId> = emptyList(),
    val skippedKeyProviders: List<ProviderId> = emptyList(),
    val providerErrors: List<ProviderError> = emptyList(),
    val fatalError: String? = null,
    val suggestions: List<String> = emptyList()
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val discoveryRepository: MediaDiscoveryRepository,
    private val libraryRepository: LibraryRepository,
    private val historyRepository: HistoryRepository,
    private val downloadRepository: DownloadRepository,
    preferencesRepository: PreferencesRepository,
    private val deduplicateUseCase: DeduplicateMediaUseCase,
    credentialsHolder: RuntimeCredentialsHolder = RuntimeCredentialsHolder()
) : ViewModel() {

    val credentials: StateFlow<ServiceCredentials> = credentialsHolder.state

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val preferences: StateFlow<AppPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPreferences())

    val providerInfos: StateFlow<List<ProviderInfo>> = discoveryRepository.observeProviderInfos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentSearches: StateFlow<List<SearchHistoryItem>> = historyRepository.observeSearchHistory(20)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val savedIds: StateFlow<Set<String>> = libraryRepository.observeSavedIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val favoriteIds: StateFlow<Set<String>> = libraryRepository.observeFavoriteIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val collections: StateFlow<List<MediaCollection>> = libraryRepository.observeCollections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val collectionSheetMediaId = MutableStateFlow<String?>(null)
    val selectedItemCollectionIds: StateFlow<Set<Long>> = collectionSheetMediaId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptySet()) else libraryRepository.observeCollectionIdsForMedia(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private var searchJob: Job? = null

    fun applyExternalQuery(
        query: String,
        mediaType: MediaType? = null,
        orientation: MediaOrientation = MediaOrientation.ANY,
        providers: Set<ProviderId> = emptySet(),
        sortOption: SortOption = SortOption.RELEVANCE
    ) {
        val clean = query.trim()
        if (clean.isBlank() && providers.isEmpty() && mediaType == null) return
        val newFilters = SearchFilters(
            mediaType = mediaType,
            orientation = orientation,
            providers = providers,
            sortOption = sortOption
        )
        _uiState.update { it.copy(queryInput = clean, filters = newFilters) }
        executeSearch(clean, newFilters, recordHistory = clean.isNotBlank())
    }

    fun onQueryChanged(input: String) {
        val trimmed = input.trim().lowercase()
        val historyMatches = recentSearches.value
            .map { it.query }
            .filter { trimmed.isNotEmpty() && it.lowercase().contains(trimmed) && it.lowercase() != trimmed }
        val topicMatches = curatedSuggestions
            .filter { trimmed.isNotEmpty() && it.lowercase().contains(trimmed) && it.lowercase() != trimmed }
        val merged = (historyMatches + topicMatches).distinctBy { it.lowercase() }.take(6)

        _uiState.update {
            it.copy(
                queryInput = input,
                suggestions = merged
            )
        }
    }

    fun clearQuery() {
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                queryInput = "",
                submittedQuery = "",
                hasSearched = false,
                items = emptyList(),
                isLoading = false,
                isLoadingMore = false,
                hasMore = false,
                nextCursors = emptyMap(),
                providerErrors = emptyList(),
                fatalError = null,
                suggestions = emptyList()
            )
        }
    }

    fun submitSearch(explicitQuery: String? = null) {
        val q = (explicitQuery ?: _uiState.value.queryInput).trim()
        if (q.isBlank()) return
        _uiState.update { it.copy(queryInput = q, suggestions = emptyList()) }
        executeSearch(q, _uiState.value.filters)
    }

    fun updateMediaType(mediaType: MediaType?) {
        val updated = _uiState.value.filters.copy(mediaType = mediaType)
        updateFilters(updated)
    }

    fun updateFilters(
        mediaType: MediaType? = _uiState.value.filters.mediaType,
        providers: Set<ProviderId> = _uiState.value.filters.providers,
        orientation: MediaOrientation = _uiState.value.filters.orientation,
        resolution: ResolutionFilter = _uiState.value.filters.resolution,
        aspectRatio: AspectRatioFilter = _uiState.value.filters.aspectRatio,
        dateFilter: DateFilter = _uiState.value.filters.dateFilter,
        sortOption: SortOption = _uiState.value.filters.sortOption
    ) {
        updateFilters(
            SearchFilters(
                mediaType = mediaType,
                providers = providers,
                orientation = orientation,
                resolution = resolution,
                aspectRatio = aspectRatio,
                dateFilter = dateFilter,
                sortOption = sortOption
            )
        )
    }

    fun updateFilters(filters: SearchFilters) {
        _uiState.update { it.copy(filters = filters) }
        val q = _uiState.value.submittedQuery.ifBlank { _uiState.value.queryInput.trim() }
        if (_uiState.value.hasSearched && (q.isNotBlank() || filters.providers.isNotEmpty() || filters.mediaType != null)) {
            executeSearch(q, filters, recordHistory = false)
        }
    }

    fun resetFilters() {
        updateFilters(SearchFilters())
    }

    fun retry() {
        val q = _uiState.value.submittedQuery.ifBlank { _uiState.value.queryInput.trim() }
        val f = _uiState.value.filters
        if (q.isNotBlank() || f.providers.isNotEmpty() || f.mediaType != null) {
            executeSearch(q, f, recordHistory = false)
        }
    }

    private fun executeSearch(query: String, filters: SearchFilters, recordHistory: Boolean = true) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    submittedQuery = query,
                    hasSearched = true,
                    isLoading = true,
                    isLoadingMore = false,
                    fatalError = null,
                    suggestions = emptyList()
                )
            }
            if (recordHistory && query.isNotBlank()) {
                historyRepository.recordSearch(query)
            }

            val page = discoveryRepository.search(
                query = query,
                filters = filters,
                cursors = emptyMap(),
                pageSizePerProvider = 16
            )

            val fatal = if (page.items.isEmpty()) {
                when {
                    page.activeProviders.isEmpty() && page.skippedKeyProviders.isNotEmpty() ->
                        "Selected provider(s) require API keys: ${page.skippedKeyProviders.joinToString { it.displayName }}."
                    page.activeProviders.isEmpty() ->
                        "No providers enabled. Enable at least one source in Settings → Providers."
                    page.providerErrors.isNotEmpty() ->
                        page.providerErrors.joinToString("\n") { it.message }
                    else -> null
                }
            } else null

            _uiState.update {
                it.copy(
                    items = page.items,
                    isLoading = false,
                    hasMore = page.hasMore,
                    nextCursors = page.nextCursors,
                    activeProviders = page.activeProviders,
                    skippedKeyProviders = page.skippedKeyProviders,
                    providerErrors = page.providerErrors,
                    fatalError = fatal
                )
            }
        }
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || !state.hasMore || state.submittedQuery.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            val page = discoveryRepository.search(
                query = state.submittedQuery,
                filters = state.filters,
                cursors = state.nextCursors,
                pageSizePerProvider = 16
            )
            val unique = deduplicateUseCase(page.items, _uiState.value.items)
            _uiState.update { current ->
                current.copy(
                    items = current.items + unique,
                    isLoadingMore = false,
                    hasMore = page.hasMore,
                    nextCursors = page.nextCursors,
                    providerErrors = page.providerErrors
                )
            }
        }
    }

    fun deleteHistoryEntry(id: Long) {
        viewModelScope.launch { historyRepository.deleteSearchEntry(id) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            historyRepository.clearSearchHistory()
            _messages.tryEmit("Search history cleared")
        }
    }

    fun prepareViewerQueue() {
        discoveryRepository.cacheMediaList(_uiState.value.items, setAsActiveQueue = true)
    }

    fun toggleBookmark(item: MediaItem) {
        viewModelScope.launch {
            val saved = libraryRepository.toggleBookmark(item)
            _messages.tryEmit(if (saved) "Saved bookmark" else "Removed bookmark")
        }
    }

    fun toggleFavorite(item: MediaItem) {
        viewModelScope.launch {
            val fav = libraryRepository.toggleFavorite(item)
            _messages.tryEmit(if (fav) "Added to favorites" else "Removed from favorites")
        }
    }

    fun enqueueDownload(item: MediaItem) {
        viewModelScope.launch {
            downloadRepository.enqueueDownload(item)
                .onSuccess { _messages.tryEmit("Downloading ${it.fileName}") }
                .onFailure { _messages.tryEmit(it.message ?: "Download unavailable") }
        }
    }

    fun setCollectionSheetTarget(mediaId: String?) {
        collectionSheetMediaId.value = mediaId
    }

    fun toggleCollectionMembership(collectionId: Long, item: MediaItem, add: Boolean) {
        viewModelScope.launch {
            if (add) {
                libraryRepository.addMediaToCollection(collectionId, item)
                _messages.tryEmit("Added to collection")
            } else {
                libraryRepository.removeMediaFromCollection(collectionId, item.id)
                _messages.tryEmit("Removed from collection")
            }
        }
    }

    fun createCollectionAndAdd(name: String, description: String?, item: MediaItem) {
        viewModelScope.launch {
            val id = libraryRepository.createCollection(name, description)
            libraryRepository.addMediaToCollection(id, item)
            _messages.tryEmit("Created \"$name\" and saved item")
        }
    }

    companion object {
        val curatedSuggestions = listOf(
            "space photography",
            "aurora borealis",
            "modern architecture",
            "mountain wallpapers",
            "historical photographs",
            "botanical illustration",
            "james webb nebula",
            "nature time lapse",
            "ocean coral reef",
            "classic animation",
            "japanese woodblock art",
            "vintage aviation",
            "volcano lightning",
            "wildlife photography",
            "solar eclipse",
            "cyberpunk neon city",
            "medieval map",
            "orbit earth video"
        )
    }
}
