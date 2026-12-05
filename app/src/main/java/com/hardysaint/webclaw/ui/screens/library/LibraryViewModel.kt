package com.hardysaint.webclaw.ui.screens.library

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
class LibraryViewModel @Inject constructor(
    private val repository: MediaRepository,
) : ViewModel() {
    val saved: StateFlow<List<MediaItem>> = repository.observeSavedMedia()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val favorites: StateFlow<List<MediaItem>> = repository.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val history: StateFlow<List<MediaItem>> = repository.observeBrowsingHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val searchCount: StateFlow<Int> = repository.observeRecentSearches()
        .map { queries -> queries.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun toggleSaved(item: MediaItem) {
        viewModelScope.launch { repository.toggleSaved(item) }
    }

    fun setFavorite(item: MediaItem, favorite: Boolean) {
        viewModelScope.launch { repository.setFavorite(item, favorite) }
    }
}
