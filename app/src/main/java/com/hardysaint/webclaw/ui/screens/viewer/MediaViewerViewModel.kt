package com.hardysaint.webclaw.ui.screens.viewer

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hardysaint.webclaw.domain.model.AppPreferences
import com.hardysaint.webclaw.domain.model.MediaCollection
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.repository.DownloadRepository
import com.hardysaint.webclaw.domain.repository.HistoryRepository
import com.hardysaint.webclaw.domain.repository.LibraryRepository
import com.hardysaint.webclaw.domain.repository.MediaDiscoveryRepository
import com.hardysaint.webclaw.domain.repository.PreferencesRepository
import com.hardysaint.webclaw.player.ExoPlayerFactory
import dagger.hilt.android.lifecycle.HiltViewModel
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
import com.hardysaint.webclaw.core.util.RouteIdCodec
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ViewerUiState(
    val queue: List<MediaItem> = emptyList(),
    val initialIndex: Int = 0,
    val currentIndex: Int = 0,
    val isLoadingInitial: Boolean = true,
    val resolvingIds: Set<String> = emptySet(),
    val error: String? = null
) {
    val currentItem: MediaItem?
        get() = queue.getOrNull(currentIndex)
}

@HiltViewModel
class MediaViewerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val discoveryRepository: MediaDiscoveryRepository,
    private val libraryRepository: LibraryRepository,
    private val historyRepository: HistoryRepository,
    private val downloadRepository: DownloadRepository,
    preferencesRepository: PreferencesRepository,
    val exoPlayerFactory: ExoPlayerFactory
) : ViewModel() {

    private val rawId: String = savedStateHandle.get<String>("mediaId").orEmpty()
    private val mediaId: String = RouteIdCodec.decode(rawId)

    private val _uiState = MutableStateFlow(ViewerUiState())
    val uiState: StateFlow<ViewerUiState> = _uiState.asStateFlow()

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

    init {
        loadInitial()
    }

    private fun loadInitial() {
        viewModelScope.launch {
            val activeQueue = discoveryRepository.getActiveQueue()
            val idxInQueue = activeQueue.indexOfFirst { it.id == mediaId }
            if (idxInQueue >= 0) {
                val initial = activeQueue[idxInQueue]
                val preResolving = if (!initial.detailsResolved) setOf(initial.id) else emptySet()
                _uiState.value = ViewerUiState(
                    queue = activeQueue,
                    initialIndex = idxInQueue,
                    currentIndex = idxInQueue,
                    isLoadingInitial = false,
                    resolvingIds = preResolving
                )
                onPageSettled(idxInQueue, forceResolve = !initial.detailsResolved)
            } else {
                val cached = discoveryRepository.getCachedMedia(mediaId)
                    ?: libraryRepository.getSavedMedia(mediaId)
                if (cached != null) {
                    val preResolving = if (!cached.detailsResolved) setOf(cached.id) else emptySet()
                    _uiState.value = ViewerUiState(
                        queue = listOf(cached),
                        initialIndex = 0,
                        currentIndex = 0,
                        isLoadingInitial = false,
                        resolvingIds = preResolving
                    )
                    onPageSettled(0, forceResolve = !cached.detailsResolved)
                } else {
                    val fetched = discoveryRepository.getMediaDetails(mediaId)
                    if (fetched != null) {
                        _uiState.value = ViewerUiState(
                            queue = listOf(fetched),
                            initialIndex = 0,
                            currentIndex = 0,
                            isLoadingInitial = false
                        )
                        historyRepository.recordView(fetched)
                    } else {
                        _uiState.value = ViewerUiState(
                            isLoadingInitial = false,
                            error = "This media item could not be loaded or is no longer available."
                        )
                    }
                }
            }
        }
    }

    fun onPageSettled(index: Int, forceResolve: Boolean = false) {
        val state = _uiState.value
        val item = state.queue.getOrNull(index) ?: return
        _uiState.update { it.copy(currentIndex = index) }

        viewModelScope.launch {
            historyRepository.recordView(item)
        }

        if (!item.detailsResolved && (forceResolve || item.id !in state.resolvingIds)) {
            resolveItem(item.id)
        }
    }

    fun resolveItem(targetId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(resolvingIds = it.resolvingIds + targetId) }
            val resolved = discoveryRepository.getMediaDetails(targetId)
            _uiState.update { current ->
                val updatedQueue = if (resolved != null) {
                    current.queue.map { if (it.id == targetId) resolved else it }
                } else {
                    current.queue.map {
                        if (it.id == targetId) it.copy(detailsResolved = true) else it
                    }
                }
                current.copy(
                    queue = updatedQueue,
                    resolvingIds = current.resolvingIds - targetId
                )
            }
        }
    }

    fun retryResolve(targetId: String) {
        _uiState.update { current ->
            current.copy(
                queue = current.queue.map {
                    if (it.id == targetId) it.copy(detailsResolved = false) else it
                }
            )
        }
        resolveItem(targetId)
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
}
