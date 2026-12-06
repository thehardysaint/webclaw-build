package com.hardysaint.webclaw.domain.repository

import com.hardysaint.webclaw.domain.model.AggregatedMediaPage
import com.hardysaint.webclaw.domain.model.AppPreferences
import com.hardysaint.webclaw.domain.model.CollectionDetail
import com.hardysaint.webclaw.domain.model.DownloadFolderOption
import com.hardysaint.webclaw.domain.model.DownloadRecord
import com.hardysaint.webclaw.domain.model.GridDensity
import com.hardysaint.webclaw.domain.model.MediaCollection
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackQuality
import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.domain.model.ProviderInfo
import com.hardysaint.webclaw.domain.model.ProviderResult
import com.hardysaint.webclaw.domain.model.SavedSortOrder
import com.hardysaint.webclaw.domain.model.SearchFilters
import com.hardysaint.webclaw.domain.model.SearchHistoryItem
import com.hardysaint.webclaw.domain.model.SortOption
import com.hardysaint.webclaw.domain.model.ThemeMode
import com.hardysaint.webclaw.domain.model.ViewHistoryItem
import kotlinx.coroutines.flow.Flow

interface MediaDiscoveryRepository {
    suspend fun discover(
        filters: SearchFilters,
        cursors: Map<ProviderId, String?> = emptyMap(),
        pageSizePerProvider: Int = 16
    ): AggregatedMediaPage

    suspend fun search(
        query: String,
        filters: SearchFilters,
        cursors: Map<ProviderId, String?> = emptyMap(),
        pageSizePerProvider: Int = 16
    ): AggregatedMediaPage

    suspend fun getMediaDetails(mediaId: String): MediaItem?

    suspend fun testProviderConnection(providerId: ProviderId): ProviderResult<Int>

    fun getCachedMedia(mediaId: String): MediaItem?

    fun cacheMediaList(items: List<MediaItem>, setAsActiveQueue: Boolean = false)

    fun getActiveQueue(): List<MediaItem>

    fun observeProviderInfos(): Flow<List<ProviderInfo>>
}

interface LibraryRepository {
    fun observeSavedMedia(
        query: String = "",
        mediaType: MediaType? = null,
        sortOrder: SavedSortOrder = SavedSortOrder.RECENTLY_SAVED
    ): Flow<List<MediaItem>>

    fun observeFavorites(): Flow<List<MediaItem>>
    fun observeSavedIds(): Flow<Set<String>>
    fun observeFavoriteIds(): Flow<Set<String>>
    fun observeIsSaved(mediaId: String): Flow<Boolean>
    fun observeIsFavorite(mediaId: String): Flow<Boolean>
    fun observeCollections(): Flow<List<MediaCollection>>
    fun observeCollectionDetail(collectionId: Long): Flow<CollectionDetail?>
    fun observeCollectionIdsForMedia(mediaId: String): Flow<Set<Long>>

    suspend fun toggleBookmark(item: MediaItem): Boolean
    suspend fun toggleFavorite(item: MediaItem): Boolean
    suspend fun saveBookmark(item: MediaItem)
    suspend fun removeBookmark(mediaId: String)
    suspend fun getSavedMedia(mediaId: String): MediaItem?

    suspend fun createCollection(name: String, description: String? = null): Long
    suspend fun renameCollection(collectionId: Long, name: String, description: String?)
    suspend fun deleteCollection(collectionId: Long)
    suspend fun addMediaToCollection(collectionId: Long, item: MediaItem)
    suspend fun removeMediaFromCollection(collectionId: Long, mediaId: String)
}

interface HistoryRepository {
    fun observeSearchHistory(limit: Int = 30): Flow<List<SearchHistoryItem>>
    fun observeViewHistory(limit: Int = 50): Flow<List<ViewHistoryItem>>
    fun observeRecentProviders(limit: Int = 8): Flow<List<ProviderId>>

    suspend fun recordSearch(query: String)
    suspend fun deleteSearchEntry(id: Long)
    suspend fun clearSearchHistory()

    suspend fun recordView(item: MediaItem)
    suspend fun deleteViewEntry(mediaId: String)
    suspend fun clearViewHistory()
}

interface DownloadRepository {
    fun observeDownloads(): Flow<List<DownloadRecord>>
    fun observeCompletedDownloads(): Flow<List<DownloadRecord>>
    fun observeDownloadForMedia(mediaId: String): Flow<DownloadRecord?>

    suspend fun enqueueDownload(item: MediaItem): Result<DownloadRecord>
    suspend fun retryDownload(downloadId: Long): Result<Unit>
    suspend fun cancelDownload(downloadId: Long)
    suspend fun deleteDownload(downloadId: Long, deleteLocalFile: Boolean = false)
    suspend fun clearCompletedHistory()
}

interface PreferencesRepository {
    val preferences: Flow<AppPreferences>

    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setGridDensity(density: GridDensity)
    suspend fun setReduceMotion(reduce: Boolean)
    suspend fun setProviderEnabled(providerId: ProviderId, enabled: Boolean)
    suspend fun setPreferredMediaTypes(types: Set<MediaType>)
    suspend fun setDefaultSort(sort: SortOption)
    suspend fun setAutoplayGifs(enabled: Boolean)
    suspend fun setAutoplayVideoPreviews(enabled: Boolean)
    suspend fun setPlaybackQuality(quality: PlaybackQuality)
    suspend fun setMuteVideosByDefault(muted: Boolean)
    suspend fun setDownloadFolder(folder: DownloadFolderOption)
    suspend fun setDownloadNotifications(enabled: Boolean)
    suspend fun setRecordSearchHistory(enabled: Boolean)
    suspend fun setRecordBrowsingHistory(enabled: Boolean)
    suspend fun toggleHiddenCategory(categoryId: String)
}
