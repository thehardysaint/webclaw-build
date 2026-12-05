package com.hardysaint.webclaw.data.repository

import com.hardysaint.webclaw.data.local.dao.BrowsingHistoryDao
import com.hardysaint.webclaw.data.local.dao.CollectionDao
import com.hardysaint.webclaw.data.local.dao.SavedMediaDao
import com.hardysaint.webclaw.data.local.dao.SearchHistoryDao
import com.hardysaint.webclaw.data.local.entity.BrowsingHistoryEntity
import com.hardysaint.webclaw.data.local.entity.CollectionEntity
import com.hardysaint.webclaw.data.local.entity.CollectionMediaCrossRef
import com.hardysaint.webclaw.data.local.entity.SearchHistoryEntity
import com.hardysaint.webclaw.data.local.entity.toDomain
import com.hardysaint.webclaw.data.local.entity.toHistoryEntity
import com.hardysaint.webclaw.data.local.entity.toMediaItem
import com.hardysaint.webclaw.data.local.entity.toSavedEntity
import com.hardysaint.webclaw.domain.model.MediaCollection
import com.hardysaint.webclaw.domain.model.MediaFilter
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaSearchPage
import com.hardysaint.webclaw.domain.model.MediaSort
import com.hardysaint.webclaw.domain.provider.MediaProviderRegistry
import com.hardysaint.webclaw.domain.repository.MediaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultMediaRepository @Inject constructor(
    private val providers: MediaProviderRegistry,
    private val cache: MediaItemCache,
    private val savedMediaDao: SavedMediaDao,
    private val browsingHistoryDao: BrowsingHistoryDao,
    private val collectionDao: CollectionDao,
    private val searchHistoryDao: SearchHistoryDao,
) : MediaRepository {
    override suspend fun search(
        query: String,
        filter: MediaFilter,
        sort: MediaSort,
        pageToken: String?,
    ): MediaSearchPage = providers.search(query, filter, sort, pageToken).also { page ->
        cache.putAll(page.items)
    }

    override suspend fun getMedia(id: String): MediaItem? {
        cache.get(id)?.let { return it }
        savedMediaDao.getById(id)?.toMediaItem()?.let { item ->
            cache.put(item)
            return item
        }
        val separator = id.indexOf(':')
        if (separator <= 0 || separator == id.lastIndex) return null
        return providers.getById(id.substring(0, separator), id.substring(separator + 1)).also { item ->
            item?.let(cache::put)
        }
    }

    override fun cacheMedia(item: MediaItem) = cache.put(item)

    override fun observeSavedMedia(): Flow<List<MediaItem>> =
        savedMediaDao.observeAll().map { rows -> rows.map { it.toMediaItem() } }

    override fun observeFavorites(): Flow<List<MediaItem>> =
        savedMediaDao.observeFavorites().map { rows -> rows.map { it.toMediaItem() } }

    override fun observeBrowsingHistory(): Flow<List<MediaItem>> =
        browsingHistoryDao.observeRecent().map { rows -> rows.map(BrowsingHistoryEntity::toMediaItem) }

    override suspend fun isSaved(id: String): Boolean = savedMediaDao.exists(id)

    override suspend fun toggleSaved(item: MediaItem) {
        if (savedMediaDao.exists(item.id)) {
            savedMediaDao.deleteById(item.id)
        } else {
            savedMediaDao.upsert(item.toSavedEntity())
        }
    }

    override suspend fun setFavorite(item: MediaItem, isFavorite: Boolean) {
        val existing = savedMediaDao.getById(item.id)
        if (existing == null) {
            if (isFavorite) savedMediaDao.upsert(item.toSavedEntity(isFavorite = true))
        } else {
            savedMediaDao.setFavorite(item.id, isFavorite)
        }
    }

    override suspend fun recordViewed(item: MediaItem) {
        browsingHistoryDao.upsert(item.toHistoryEntity())
    }

    override fun observeCollections(): Flow<List<MediaCollection>> =
        collectionDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override fun observeCollectionItems(collectionId: String): Flow<List<MediaItem>> =
        savedMediaDao.observeCollectionItems(collectionId).map { rows -> rows.map { it.toMediaItem() } }

    override suspend fun createCollection(name: String, description: String?) {
        val normalizedName = name.trim().take(MAX_COLLECTION_NAME)
        if (normalizedName.isBlank()) return
        collectionDao.insert(
            CollectionEntity(
                id = UUID.randomUUID().toString(),
                name = normalizedName,
                description = description?.trim()?.take(MAX_COLLECTION_DESCRIPTION)?.ifBlank { null },
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    override suspend fun renameCollection(collectionId: String, name: String, description: String?) {
        val current = collectionDao.getById(collectionId) ?: return
        val normalizedName = name.trim().take(MAX_COLLECTION_NAME)
        if (normalizedName.isBlank()) return
        collectionDao.update(
            current.copy(
                name = normalizedName,
                description = description?.trim()?.take(MAX_COLLECTION_DESCRIPTION)?.ifBlank { null },
            ),
        )
    }

    override suspend fun deleteCollection(collectionId: String) {
        val collection = collectionDao.getById(collectionId) ?: return
        collectionDao.delete(collection)
    }

    override suspend fun addToCollection(collectionId: String, item: MediaItem) {
        val existing = savedMediaDao.getById(item.id)
        savedMediaDao.upsert(existing ?: item.toSavedEntity())
        collectionDao.addItem(
            CollectionMediaCrossRef(
                collectionId = collectionId,
                mediaId = item.id,
                addedAt = System.currentTimeMillis(),
            ),
        )
    }

    override suspend fun removeFromCollection(collectionId: String, mediaId: String) {
        collectionDao.removeItem(collectionId, mediaId)
    }

    override fun observeRecentSearches(): Flow<List<String>> = searchHistoryDao.observeRecentQueries()

    override suspend fun recordSearch(query: String) {
        val cleanQuery = query.trim().take(MAX_QUERY_LENGTH)
        if (cleanQuery.isBlank()) return
        val normalized = cleanQuery.lowercase()
        searchHistoryDao.deleteByNormalizedQuery(normalized)
        searchHistoryDao.insert(
            SearchHistoryEntity(
                query = cleanQuery,
                normalizedQuery = normalized,
                searchedAt = System.currentTimeMillis(),
            ),
        )
    }

    override suspend fun clearBrowsingHistory() = browsingHistoryDao.clear()

    override suspend fun clearSearchHistory() = searchHistoryDao.clear()

    private companion object {
        const val MAX_QUERY_LENGTH = 200
        const val MAX_COLLECTION_NAME = 60
        const val MAX_COLLECTION_DESCRIPTION = 240
    }
}
