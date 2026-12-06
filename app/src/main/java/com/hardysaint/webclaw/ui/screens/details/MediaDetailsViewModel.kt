package com.hardysaint.webclaw.ui.screens.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hardysaint.webclaw.domain.model.DownloadRecord
import com.hardysaint.webclaw.domain.model.MediaCollection
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.repository.DownloadRepository
import com.hardysaint.webclaw.domain.repository.LibraryRepository
import com.hardysaint.webclaw.domain.repository.MediaDiscoveryRepository
import com.hardysaint.webclaw.domain.usecase.BuildSimilarQueryUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import com.hardysaint.webclaw.core.util.RouteIdCodec
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MediaDetailsUiState(
    val item: MediaItem? = null,
    val isLoading: Boolean = true,
    val error: String? = null
)

@HiltViewModel
class MediaDetailsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val discoveryRepository: MediaDiscoveryRepository,
    private val libraryRepository: LibraryRepository,
    private val downloadRepository: DownloadRepository,
    private val buildSimilarQueryUseCase: BuildSimilarQueryUseCase
) : ViewModel() {

    private val rawId: String = savedStateHandle.get<String>("mediaId").orEmpty()
    private val mediaId: String = RouteIdCodec.decode(rawId)

    private val _uiState = MutableStateFlow(MediaDetailsUiState())
    val uiState: StateFlow<MediaDetailsUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val isBookmarked: StateFlow<Boolean> = libraryRepository.observeIsSaved(mediaId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val isFavorite: StateFlow<Boolean> = libraryRepository.observeIsFavorite(mediaId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val collections: StateFlow<List<MediaCollection>> = libraryRepository.observeCollections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val memberCollectionIds: StateFlow<Set<Long>> = libraryRepository.observeCollectionIdsForMedia(mediaId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val downloadRecord: StateFlow<DownloadRecord?> = downloadRepository.observeDownloadForMedia(mediaId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            val cached = discoveryRepository.getCachedMedia(mediaId)
                ?: libraryRepository.getSavedMedia(mediaId)
            if (cached != null) {
                _uiState.value = MediaDetailsUiState(item = cached, isLoading = !cached.detailsResolved)
            } else {
                _uiState.value = MediaDetailsUiState(isLoading = true)
            }
            val resolved = discoveryRepository.getMediaDetails(mediaId)
            _uiState.update { current ->
                val best = resolved ?: current.item
                MediaDetailsUiState(
                    item = best,
                    isLoading = false,
                    error = if (best == null) "Could not retrieve media metadata." else null
                )
            }
        }
    }

    fun similarQuery(item: MediaItem): String = buildSimilarQueryUseCase(item)

    fun toggleBookmark() {
        val item = _uiState.value.item ?: return
        viewModelScope.launch {
            val saved = libraryRepository.toggleBookmark(item)
            _messages.tryEmit(if (saved) "Saved bookmark" else "Removed bookmark")
        }
    }

    fun toggleFavorite() {
        val item = _uiState.value.item ?: return
        viewModelScope.launch {
            val fav = libraryRepository.toggleFavorite(item)
            _messages.tryEmit(if (fav) "Added to favorites" else "Removed from favorites")
        }
    }

    fun enqueueDownload() {
        val item = _uiState.value.item ?: return
        viewModelScope.launch {
            downloadRepository.enqueueDownload(item)
                .onSuccess { _messages.tryEmit("Downloading ${it.fileName}") }
                .onFailure { _messages.tryEmit(it.message ?: "Unable to start download") }
        }
    }

    fun toggleCollection(collectionId: Long, add: Boolean) {
        val item = _uiState.value.item ?: return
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

    fun createCollectionAndAdd(name: String, description: String?) {
        val item = _uiState.value.item ?: return
        viewModelScope.launch {
            val id = libraryRepository.createCollection(name, description)
            libraryRepository.addMediaToCollection(id, item)
            _messages.tryEmit("Created \"$name\" and saved item")
        }
    }
}
