package com.hardysaint.webclaw.ui.screens.collections

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hardysaint.webclaw.domain.model.AppPreferences
import com.hardysaint.webclaw.domain.model.CollectionDetail
import com.hardysaint.webclaw.domain.model.MediaCollection
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.SavedSortOrder
import com.hardysaint.webclaw.domain.repository.LibraryRepository
import com.hardysaint.webclaw.domain.repository.MediaDiscoveryRepository
import com.hardysaint.webclaw.domain.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CollectionsViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository
) : ViewModel() {

    val collections: StateFlow<List<MediaCollection>> = libraryRepository.observeCollections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favorites: StateFlow<List<MediaItem>> = libraryRepository.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun createCollection(name: String, description: String?) {
        if (name.isBlank()) return
        viewModelScope.launch {
            libraryRepository.createCollection(name, description)
            _messages.tryEmit("Created \"${name.trim()}\"")
        }
    }

    fun renameCollection(id: Long, name: String, description: String?) {
        if (name.isBlank()) return
        viewModelScope.launch {
            libraryRepository.renameCollection(id, name, description)
            _messages.tryEmit("Updated \"${name.trim()}\"")
        }
    }

    fun deleteCollection(collection: MediaCollection) {
        viewModelScope.launch {
            libraryRepository.deleteCollection(collection.id)
            _messages.tryEmit("Deleted \"${collection.name}\"")
        }
    }
}

data class CollectionDetailUiState(
    val detail: CollectionDetail? = null,
    val filteredItems: List<MediaItem> = emptyList(),
    val searchQuery: String = "",
    val sortOrder: SavedSortOrder = SavedSortOrder.RECENTLY_SAVED,
    val isLoading: Boolean = true
)

@HiltViewModel
class CollectionDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val libraryRepository: LibraryRepository,
    private val discoveryRepository: MediaDiscoveryRepository,
    preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val collectionId: Long = savedStateHandle.get<Long>("collectionId") ?: -1L
    private val _searchQuery = MutableStateFlow("")
    private val _sortOrder = MutableStateFlow(SavedSortOrder.RECENTLY_SAVED)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val preferences: StateFlow<AppPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPreferences())

    val savedIds: StateFlow<Set<String>> = libraryRepository.observeSavedIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val uiState: StateFlow<CollectionDetailUiState> = combine(
        libraryRepository.observeCollectionDetail(collectionId),
        _searchQuery,
        _sortOrder
    ) { detail, query, sort ->
        val raw = detail?.items.orEmpty()
        val q = query.trim().lowercase()
        val filtered = raw.filter { item ->
            q.isBlank() ||
                item.title.lowercase().contains(q) ||
                item.author?.lowercase()?.contains(q) == true ||
                item.providerId.displayName.lowercase().contains(q)
        }
        val sorted = when (sort) {
            SavedSortOrder.RECENTLY_SAVED -> filtered
            SavedSortOrder.TITLE_ASC -> filtered.sortedBy { it.title.lowercase() }
            SavedSortOrder.PROVIDER -> filtered.sortedBy { it.providerId.displayName }
            SavedSortOrder.MEDIA_TYPE -> filtered.sortedBy { it.mediaType.label }
        }
        CollectionDetailUiState(
            detail = detail,
            filteredItems = sorted,
            searchQuery = query,
            sortOrder = sort,
            isLoading = false
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CollectionDetailUiState())

    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun setSortOrder(order: SavedSortOrder) { _sortOrder.value = order }

    fun prepareQueue() {
        discoveryRepository.cacheMediaList(uiState.value.filteredItems, setAsActiveQueue = true)
    }

    fun rename(name: String, description: String?) {
        if (name.isBlank()) return
        viewModelScope.launch {
            libraryRepository.renameCollection(collectionId, name, description)
            _messages.tryEmit("Collection updated")
        }
    }

    fun removeItem(mediaId: String) {
        viewModelScope.launch {
            libraryRepository.removeMediaFromCollection(collectionId, mediaId)
            _messages.tryEmit("Removed from collection")
        }
    }

    fun deleteCollection(onDeleted: () -> Unit) {
        viewModelScope.launch {
            libraryRepository.deleteCollection(collectionId)
            onDeleted()
        }
    }

    fun buildShareSummary(): String {
        val d = uiState.value.detail ?: return ""
        return buildString {
            append(d.collection.name)
            if (!d.collection.description.isNullOrBlank()) {
                append("\n").append(d.collection.description)
            }
            append("\n\n")
            d.items.forEachIndexed { i, item ->
                append("${i + 1}. ${item.title} (${item.providerId.shortName})\n${item.sourceUrl}\n")
            }
        }.trim()
    }
}
