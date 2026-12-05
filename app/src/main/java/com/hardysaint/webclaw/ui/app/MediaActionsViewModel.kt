package com.hardysaint.webclaw.ui.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.repository.MediaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MediaActionsViewModel @Inject constructor(
    private val repository: MediaRepository,
) : ViewModel() {
    val savedIds: StateFlow<Set<String>> = repository.observeSavedMedia()
        .map { items -> items.map(MediaItem::id).toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())
    val favoriteIds: StateFlow<Set<String>> = repository.observeFavorites()
        .map { items -> items.map(MediaItem::id).toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    fun open(item: MediaItem) {
        repository.cacheMedia(item)
        viewModelScope.launch { repository.recordViewed(item) }
    }

    fun toggleSaved(item: MediaItem) {
        viewModelScope.launch { repository.toggleSaved(item) }
    }

    fun setFavorite(item: MediaItem, favorite: Boolean) {
        viewModelScope.launch { repository.setFavorite(item, favorite) }
    }
}
