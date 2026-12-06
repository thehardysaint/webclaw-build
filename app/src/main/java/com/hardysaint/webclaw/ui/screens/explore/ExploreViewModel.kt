package com.hardysaint.webclaw.ui.screens.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hardysaint.webclaw.data.network.RuntimeCredentialsHolder
import com.hardysaint.webclaw.domain.model.DefaultExploreCategories
import com.hardysaint.webclaw.domain.model.ExploreCategory
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.ProviderInfo
import com.hardysaint.webclaw.domain.model.SearchFilters
import com.hardysaint.webclaw.domain.model.ServiceCredentials
import com.hardysaint.webclaw.domain.repository.MediaDiscoveryRepository
import com.hardysaint.webclaw.domain.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import javax.inject.Inject

data class ExploreSectionPreview(
    val category: ExploreCategory,
    val items: List<MediaItem> = emptyList(),
    val isLoading: Boolean = true
)

data class ExploreUiState(
    val visibleCategories: List<ExploreCategory> = DefaultExploreCategories.all,
    val previews: List<ExploreSectionPreview> = emptyList(),
    val isRefreshing: Boolean = false
)

@HiltViewModel
class ExploreViewModel @Inject constructor(
    private val discoveryRepository: MediaDiscoveryRepository,
    private val preferencesRepository: PreferencesRepository,
    credentialsHolder: RuntimeCredentialsHolder = RuntimeCredentialsHolder()
) : ViewModel() {

    val credentials: StateFlow<ServiceCredentials> = credentialsHolder.state

    private val _previewItems = MutableStateFlow<Map<String, List<MediaItem>>>(emptyMap())
    private val _isRefreshing = MutableStateFlow(false)
    private var spotlightJob: Job? = null

    val providerInfos: StateFlow<List<ProviderInfo>> = discoveryRepository.observeProviderInfos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val uiState: StateFlow<ExploreUiState> = combine(
        preferencesRepository.preferences,
        _previewItems,
        _isRefreshing
    ) { prefs, previewsMap, refreshing ->
        val visible = DefaultExploreCategories.all.filter { it.id !in prefs.hiddenCategories }
        val spotlightIds = listOf("featured", "space", "videos")
        val previews = visible
            .filter { it.id in spotlightIds }
            .map { cat ->
                val list = previewsMap[cat.id]
                ExploreSectionPreview(
                    category = cat,
                    items = list.orEmpty(),
                    isLoading = list == null
                )
            }
        ExploreUiState(
            visibleCategories = visible,
            previews = previews,
            isRefreshing = refreshing
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExploreUiState())

    init {
        loadSpotlights()
    }

    fun refresh() {
        _isRefreshing.value = true
        loadSpotlights()
    }

    private fun loadSpotlights() {
        val spotlightIds = listOf("featured", "space", "videos")
        val targets = DefaultExploreCategories.all.filter { it.id in spotlightIds }
        spotlightJob?.cancel()
        spotlightJob = viewModelScope.launch {
            try {
                supervisorScope {
                    targets.map { cat ->
                        async {
                            val page = runCatching {
                                discoveryRepository.search(
                                    query = cat.query,
                                    filters = SearchFilters(
                                        mediaType = cat.mediaType,
                                        providers = cat.preferredProviders,
                                        sortOption = cat.sortOption
                                    ),
                                    pageSizePerProvider = 6
                                )
                            }.getOrNull()
                            if (page != null) {
                                _previewItems.update { it + (cat.id to page.items.take(10)) }
                            } else {
                                _previewItems.update { current ->
                                    if (cat.id in current) current else current + (cat.id to emptyList())
                                }
                            }
                        }
                    }.awaitAll()
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun pickRandomTopic(): String = DefaultExploreCategories.randomTopics.random()

    fun prepareQueue(items: List<MediaItem>) {
        discoveryRepository.cacheMediaList(items, setAsActiveQueue = true)
    }

    fun hideCategory(categoryId: String) {
        viewModelScope.launch {
            preferencesRepository.toggleHiddenCategory(categoryId)
        }
    }
}
