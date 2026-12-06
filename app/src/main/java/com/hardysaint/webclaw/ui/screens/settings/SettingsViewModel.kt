package com.hardysaint.webclaw.ui.screens.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.SingletonImageLoader
import com.hardysaint.webclaw.data.datastore.CredentialsRepository
import com.hardysaint.webclaw.domain.model.AppPreferences
import com.hardysaint.webclaw.domain.model.DownloadFolderOption
import com.hardysaint.webclaw.domain.model.GridDensity
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackQuality
import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.domain.model.ProviderInfo
import com.hardysaint.webclaw.domain.model.ProviderResult
import com.hardysaint.webclaw.domain.model.ProviderStatus
import com.hardysaint.webclaw.domain.model.ServiceCredentials
import com.hardysaint.webclaw.domain.model.SortOption
import com.hardysaint.webclaw.domain.model.ThemeMode
import com.hardysaint.webclaw.domain.repository.HistoryRepository
import com.hardysaint.webclaw.domain.repository.MediaDiscoveryRepository
import com.hardysaint.webclaw.domain.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

sealed class ProviderTestState {
    data object Testing : ProviderTestState()
    data class Success(val sampleCount: Int, val latencyMs: Long = 0L) : ProviderTestState()
    data class Failure(val reason: String, val latencyMs: Long = 0L) : ProviderTestState()
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val preferencesRepository: PreferencesRepository,
    private val historyRepository: HistoryRepository,
    private val discoveryRepository: MediaDiscoveryRepository,
    private val credentialsRepository: CredentialsRepository
) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPreferences())

    val providerInfos: StateFlow<List<ProviderInfo>> = discoveryRepository.observeProviderInfos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val userCredentials: StateFlow<ServiceCredentials> = credentialsRepository.userOverrides
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ServiceCredentials())

    val effectiveCredentials: StateFlow<ServiceCredentials> = credentialsRepository.effectiveCredentials
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ServiceCredentials())

    private val _testStates = MutableStateFlow<Map<ProviderId, ProviderTestState>>(emptyMap())
    val testStates: StateFlow<Map<ProviderId, ProviderTestState>> = _testStates.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow<Long?>(null)
    val cacheSizeBytes: StateFlow<Long?> = _cacheSizeBytes.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        refreshCacheSize()
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching {
                    val loaderSize = SingletonImageLoader.get(appContext).diskCache?.size
                    val coilDir = File(appContext.cacheDir, "coil_image_cache")
                    val httpDir = File(appContext.cacheDir, "http_cache")
                    val legacyHttpDir = File(appContext.cacheDir, "webclaw_http_cache")
                    val imageBytes = loaderSize ?: directorySize(coilDir)
                    imageBytes + directorySize(httpDir) + directorySize(legacyHttpDir)
                }.getOrDefault(0L)
            }
            _cacheSizeBytes.value = bytes
        }
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    fun setGridDensity(density: GridDensity) = viewModelScope.launch { preferencesRepository.setGridDensity(density) }
    fun setReduceMotion(reduce: Boolean) = viewModelScope.launch { preferencesRepository.setReduceMotion(reduce) }
    fun setDefaultSort(sort: SortOption) = viewModelScope.launch { preferencesRepository.setDefaultSort(sort) }
    fun setAutoplayGifs(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setAutoplayGifs(enabled) }
    fun setAutoplayVideoPreviews(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setAutoplayVideoPreviews(enabled) }
    fun setPlaybackQuality(quality: PlaybackQuality) = viewModelScope.launch { preferencesRepository.setPlaybackQuality(quality) }
    fun setMuteVideos(muted: Boolean) = viewModelScope.launch { preferencesRepository.setMuteVideosByDefault(muted) }
    fun setDownloadFolder(folder: DownloadFolderOption) = viewModelScope.launch { preferencesRepository.setDownloadFolder(folder) }
    fun setDownloadNotifications(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setDownloadNotifications(enabled) }
    fun setRecordSearchHistory(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setRecordSearchHistory(enabled) }
    fun setRecordBrowsingHistory(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setRecordBrowsingHistory(enabled) }

    fun togglePreferredMediaType(type: MediaType) {
        viewModelScope.launch {
            val current = preferences.value.preferredMediaTypes.toMutableSet()
            if (!current.add(type)) current.remove(type)
            preferencesRepository.setPreferredMediaTypes(current)
        }
    }

    fun setProviderEnabled(id: ProviderId, enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setProviderEnabled(id, enabled)
        }
    }

    fun restoreHiddenCategory(id: String) {
        viewModelScope.launch {
            preferencesRepository.toggleHiddenCategory(id)
            _messages.tryEmit("Category restored in Explore")
        }
    }

    fun testProvider(id: ProviderId) {
        viewModelScope.launch {
            _testStates.update { it + (id to ProviderTestState.Testing) }
            val startMs = System.currentTimeMillis()
            val result = discoveryRepository.testProviderConnection(id)
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            val next = when (result) {
                is ProviderResult.Success -> ProviderTestState.Success(result.data, elapsed)
                is ProviderResult.Failure -> ProviderTestState.Failure(result.error.message, elapsed)
            }
            _testStates.update { it + (id to next) }
        }
    }

    fun testAllActiveProviders() {
        val targets = providerInfos.value.filter { it.status != ProviderStatus.REQUIRES_API_KEY }
        targets.forEach { info ->
            if (_testStates.value[info.id] !is ProviderTestState.Testing) {
                testProvider(info.id)
            }
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            historyRepository.clearSearchHistory()
            _messages.tryEmit("Search history cleared")
        }
    }

    fun clearBrowsingHistory() {
        viewModelScope.launch {
            historyRepository.clearViewHistory()
            _messages.tryEmit("Browsing history cleared")
        }
    }

    fun clearImageCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val loader = SingletonImageLoader.get(appContext)
                    loader.memoryCache?.clear()
                    loader.diskCache?.clear()
                    File(appContext.cacheDir, "http_cache").deleteRecursively()
                    File(appContext.cacheDir, "webclaw_http_cache").deleteRecursively()
                }
            }
            refreshCacheSize()
            _messages.tryEmit("Image & HTTP cache cleared")
        }
    }

    fun updateCredentials(
        autoEnableProvider: ProviderId? = null,
        message: String = "Saved locally on device",
        transform: (ServiceCredentials) -> ServiceCredentials
    ) {
        viewModelScope.launch {
            credentialsRepository.update(transform)
            if (autoEnableProvider != null) {
                preferencesRepository.setProviderEnabled(autoEnableProvider, true)
            }
            _messages.tryEmit(message)
        }
    }

    fun clearAllCredentials() {
        viewModelScope.launch {
            credentialsRepository.clearAll()
            _messages.tryEmit("Cleared all optional keys & sign-ins")
        }
    }

    private fun directorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }
}
