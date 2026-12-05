package com.hardysaint.webclaw.ui.screens.viewer

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.repository.MediaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MediaViewerUiState(
    val item: MediaItem? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
)

@HiltViewModel
class MediaViewerViewModel @Inject constructor(
    private val repository: MediaRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val mediaId = savedStateHandle.get<String>("mediaId")
    private val mutableState = MutableStateFlow(MediaViewerUiState())
    val state: StateFlow<MediaViewerUiState> = mutableState.asStateFlow()

    init {
        retry()
    }

    fun retry() {
        viewModelScope.launch {
            mutableState.value = MediaViewerUiState(isLoading = true)
            try {
                val item = if (mediaId == null) null else repository.getMedia(mediaId)
                if (item == null) {
                    mutableState.value = MediaViewerUiState(
                        isLoading = false,
                        error = "This media item is no longer available. Try opening it from search again.",
                    )
                } else {
                    repository.recordViewed(item)
                    mutableState.value = MediaViewerUiState(item = item, isLoading = false)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutableState.value = MediaViewerUiState(
                    isLoading = false,
                    error = error.message ?: "Could not open this media item.",
                )
            }
        }
    }
}
