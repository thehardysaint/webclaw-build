package com.hardysaint.webclaw.domain.repository

import com.hardysaint.webclaw.domain.model.MediaCollection
import com.hardysaint.webclaw.domain.model.MediaFilter
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaSearchPage
import com.hardysaint.webclaw.domain.model.MediaSort
import kotlinx.coroutines.flow.Flow

interface MediaRepository {
    suspend fun search(
        query: String,
        filter: MediaFilter,
        sort: MediaSort,
        pageToken: String? = null,
    ): MediaSearchPage

    suspend fun getMedia(id: String): MediaItem?
    fun cacheMedia(item: MediaItem)

    fun observeSavedMedia(): Flow<List<MediaItem>>
    fun observeFavorites(): Flow<List<MediaItem>>
    fun observeBrowsingHistory(): Flow<List<MediaItem>>
    suspend fun isSaved(id: String): Boolean
    suspend fun toggleSaved(item: MediaItem)
    suspend fun setFavorite(item: MediaItem, isFavorite: Boolean)
    suspend fun recordViewed(item: MediaItem)

    fun observeCollections(): Flow<List<MediaCollection>>
    fun observeCollectionItems(collectionId: String): Flow<List<MediaItem>>
    suspend fun createCollection(name: String, description: String?)
    suspend fun renameCollection(collectionId: String, name: String, description: String?)
    suspend fun deleteCollection(collectionId: String)
    suspend fun addToCollection(collectionId: String, item: MediaItem)
    suspend fun removeFromCollection(collectionId: String, mediaId: String)

    fun observeRecentSearches(): Flow<List<String>>
    suspend fun recordSearch(query: String)
    suspend fun clearBrowsingHistory()
    suspend fun clearSearchHistory()
}
