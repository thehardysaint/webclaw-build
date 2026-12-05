package com.hardysaint.webclaw.ui.screens.collections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hardysaint.webclaw.domain.model.MediaCollection
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.repository.MediaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CollectionsViewModel @Inject constructor(
    private val repository: MediaRepository,
) : ViewModel() {
    val collections: StateFlow<List<MediaCollection>> = repository.observeCollections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val selectedId = MutableStateFlow<String?>(null)
    val selectedCollectionId: StateFlow<String?> = selectedId.asStateFlow()
    val selectedItems: StateFlow<List<MediaItem>> = selectedId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeCollectionItems(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun openCollection(collection: MediaCollection) {
        selectedId.value = collection.id
    }

    fun closeCollection() {
        selectedId.value = null
    }

    fun create(name: String, description: String?) {
        viewModelScope.launch { repository.createCollection(name, description) }
    }

    fun rename(collection: MediaCollection, name: String, description: String?) {
        viewModelScope.launch { repository.renameCollection(collection.id, name, description) }
    }

    fun delete(collection: MediaCollection) {
        viewModelScope.launch {
            repository.deleteCollection(collection.id)
            if (selectedId.value == collection.id) selectedId.value = null
        }
    }

    fun addItem(collectionId: String, item: MediaItem) {
        viewModelScope.launch { repository.addToCollection(collectionId, item) }
    }

    fun removeItem(collectionId: String, item: MediaItem) {
        viewModelScope.launch { repository.removeFromCollection(collectionId, item.id) }
    }
}
