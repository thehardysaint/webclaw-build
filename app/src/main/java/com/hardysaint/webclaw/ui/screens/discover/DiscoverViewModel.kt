package com.hardysaint.webclaw.ui.screens.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hardysaint.webclaw.domain.model.AppPreferences
import com.hardysaint.webclaw.domain.model.MediaCollection
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.ProviderError
import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.domain.model.SearchFilters
import com.hardysaint.webclaw.domain.model.SortOption
import com.hardysaint.webclaw.domain.repository.DownloadRepository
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DiscoverUiState(
    val items: List<MediaItem> = emptyList(),
    val selectedMediaType: MediaType? = null,
    val sortOption: SortOption = SortOption.POPULAR,
    val isLoading: Boolean = true,
    val isSwitchingFilter: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val nextCursors: Map<ProviderId, String?> = emptyMap(),
    val activeProviders: List<ProviderId> = emptyList(),
    val providerErrors: List<ProviderError> = emptyList(),
    val fatalError: String? = null
)

@HiltViewModel
class DiscoverViewModel @Inject constructor(
    private val discoveryRepository: MediaDiscoveryRepository,
    private val libraryRepository: LibraryRepository,
    private val downloadRepository: DownloadRepository,
    private val preferencesRepository: PreferencesRepository,
    private val deduplicateUseCase: DeduplicateMediaUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(DiscoverUiState())
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val preferences: StateFlow<AppPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPreferences())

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

    private var fetchJob: Job? = null

    init {
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            _uiState.update { it.copy(sortOption = prefs.defaultSort) }
            loadFeed(refresh = false)
        }
        viewModelScope.launch {
            preferencesRepository.preferences
                .map { it.enabledProviders }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    loadFeed(refresh = false)
                }
        }
    }

    fun selectMediaType(mediaType: MediaType?) {
        if (_uiState.value.selectedMediaType == mediaType) return
        _uiState.update { it.copy(selectedMediaType = mediaType) }
        loadFeed(refresh = false)
    }

    fun selectSort(sortOption: SortOption) {
        if (_uiState.value.sortOption == sortOption && sortOption != SortOption.RANDOM) return
        _uiState.update { it.copy(sortOption = sortOption) }
        loadFeed(refresh = false)
    }

    fun refresh() = loadFeed(refresh = true)

    fun retry() = loadFeed(refresh = false)

    private fun loadFeed(refresh: Boolean) {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            val current = _uiState.value
            _uiState.update {
                it.copy(
                    isLoading = !refresh && current.items.isEmpty(),
                    isSwitchingFilter = !refresh && current.items.isNotEmpty(),
                    isRefreshing = refresh,
                    isLoadingMore = false,
                    fatalError = null
                )
            }
            val filters = SearchFilters(
                mediaType = current.selectedMediaType,
                sortOption = current.sortOption
            )
            val page = discoveryRepository.discover(filters = filters, cursors = emptyMap(), pageSizePerProvider = 14)
            val fatal = if (page.items.isEmpty()) {
                when {
                    page.activeProviders.isEmpty() ->
                        "No media providers are currently enabled. Enable at least one provider in Settings."
                    page.providerErrors.isNotEmpty() ->
                        page.providerErrors.joinToString("\n") { it.message }
                    else -> null
                }
            } else {
                null
            }

            _uiState.update {
                it.copy(
                    items = page.items,
                    isLoading = false,
                    isSwitchingFilter = false,
                    isRefreshing = false,
                    hasMore = page.hasMore,
                    nextCursors = page.nextCursors,
                    activeProviders = page.activeProviders,
                    providerErrors = page.providerErrors,
                    fatalError = fatal
                )
            }
        }
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.isLoading || state.isRefreshing || state.isLoadingMore || !state.hasMore) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            val filters = SearchFilters(
                mediaType = state.selectedMediaType,
                sortOption = state.sortOption
            )
            val page = discoveryRepository.discover(
                filters = filters,
                cursors = state.nextCursors,
                pageSizePerProvider = 14
            )
            val uniqueNew = deduplicateUseCase(page.items, _uiState.value.items)
            _uiState.update { current ->
                current.copy(
                    items = current.items + uniqueNew,
                    isLoadingMore = false,
                    hasMore = page.hasMore,
                    nextCursors = page.nextCursors,
                    providerErrors = page.providerErrors
                )
            }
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
                .onSuccess { record -> _messages.tryEmit("Downloading ${record.fileName}") }
                .onFailure { err -> _messages.tryEmit(err.message ?: "Unable to start download") }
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
}
