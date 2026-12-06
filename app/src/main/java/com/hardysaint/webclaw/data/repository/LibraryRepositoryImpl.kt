package com.hardysaint.webclaw.data.repository

import com.hardysaint.webclaw.data.database.dao.CollectionDao
import com.hardysaint.webclaw.data.database.dao.SavedMediaDao
import com.hardysaint.webclaw.data.database.entity.CollectionEntity
import com.hardysaint.webclaw.data.database.entity.CollectionMediaCrossRef
import com.hardysaint.webclaw.data.database.entity.SavedMediaEntity
import com.hardysaint.webclaw.domain.model.CollectionDetail
import com.hardysaint.webclaw.domain.model.MediaCollection
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.SavedSortOrder
import com.hardysaint.webclaw.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LibraryRepositoryImpl @Inject constructor(
    private val savedMediaDao: SavedMediaDao,
    private val collectionDao: CollectionDao
) : LibraryRepository {

    override fun observeSavedMedia(
        query: String,
        mediaType: MediaType?,
        sortOrder: SavedSortOrder
    ): Flow<List<MediaItem>> = savedMediaDao.observeBookmarked().map { rows ->
        val q = query.trim().lowercase()
        val filtered = rows.asSequence()
            .map { it.toDomain() to it.savedAt }
            .filter { (item, _) -> mediaType == null || item.mediaType == mediaType }
            .filter { (item, _) ->
                q.isBlank() ||
                    item.title.lowercase().contains(q) ||
                    item.author?.lowercase()?.contains(q) == true ||
                    item.providerId.displayName.lowercase().contains(q) ||
                    item.tags.any { it.lowercase().contains(q) }
            }
            .toList()

        when (sortOrder) {
            SavedSortOrder.RECENTLY_SAVED -> filtered.sortedByDescending { it.second }.map { it.first }
            SavedSortOrder.TITLE_ASC -> filtered.map { it.first }.sortedBy { it.title.lowercase() }
            SavedSortOrder.PROVIDER -> filtered.map { it.first }.sortedBy { it.providerId.displayName }
            SavedSortOrder.MEDIA_TYPE -> filtered.map { it.first }.sortedBy { it.mediaType.label }
        }
    }

    override fun observeFavorites(): Flow<List<MediaItem>> =
        savedMediaDao.observeFavorites().map { rows -> rows.map { it.toDomain() } }

    override fun observeSavedIds(): Flow<Set<String>> =
        savedMediaDao.observeBookmarkedIds().map { it.toSet() }

    override fun observeFavoriteIds(): Flow<Set<String>> =
        savedMediaDao.observeFavoriteIds().map { it.toSet() }

    override fun observeIsSaved(mediaId: String): Flow<Boolean> =
        savedMediaDao.observeIsBookmarked(mediaId)

    override fun observeIsFavorite(mediaId: String): Flow<Boolean> =
        savedMediaDao.observeIsFavorite(mediaId)

    override fun observeCollections(): Flow<List<MediaCollection>> =
        collectionDao.observeCollectionSummaries().map { rows ->
            rows.map { row ->
                MediaCollection(
                    id = row.id,
                    name = row.name,
                    description = row.description,
                    coverImageUrl = row.coverImageUrl,
                    itemCount = row.itemCount,
                    createdAt = row.createdAt,
                    updatedAt = row.updatedAt
                )
            }
        }

    override fun observeCollectionDetail(collectionId: Long): Flow<CollectionDetail?> =
        combine(
            collectionDao.observeCollection(collectionId),
            collectionDao.observeMediaInCollection(collectionId)
        ) { entity, items ->
            entity?.let { c ->
                val domainItems = items.map { it.toDomain() }
                CollectionDetail(
                    collection = MediaCollection(
                        id = c.id,
                        name = c.name,
                        description = c.description,
                        coverImageUrl = c.coverImageUrl ?: domainItems.firstOrNull()?.thumbnailUrl,
                        itemCount = domainItems.size,
                        createdAt = c.createdAt,
                        updatedAt = c.updatedAt
                    ),
                    items = domainItems
                )
            }
        }

    override fun observeCollectionIdsForMedia(mediaId: String): Flow<Set<Long>> =
        collectionDao.observeCollectionIdsForMedia(mediaId).map { it.toSet() }

    override suspend fun toggleBookmark(item: MediaItem): Boolean {
        val now = System.currentTimeMillis()
        val existing = savedMediaDao.getById(item.id)
        return if (existing != null && existing.isBookmarked) {
            val inCollections = savedMediaDao.countCollectionsForMedia(item.id) > 0
            if (existing.isFavorite || inCollections) {
                savedMediaDao.upsert(existing.copy(isBookmarked = false, updatedAt = now))
            } else {
                savedMediaDao.deleteById(item.id)
            }
            false
        } else {
            val entity = SavedMediaEntity.fromDomain(
                item = item,
                isBookmarked = true,
                isFavorite = existing?.isFavorite ?: false,
                savedAt = now,
                updatedAt = now
            )
            savedMediaDao.upsert(entity)
            true
        }
    }

    override suspend fun toggleFavorite(item: MediaItem): Boolean {
        val now = System.currentTimeMillis()
        val existing = savedMediaDao.getById(item.id)
        return if (existing != null && existing.isFavorite) {
            val inCollections = savedMediaDao.countCollectionsForMedia(item.id) > 0
            if (existing.isBookmarked || inCollections) {
                savedMediaDao.upsert(existing.copy(isFavorite = false, updatedAt = now))
            } else {
                savedMediaDao.deleteById(item.id)
            }
            false
        } else {
            val entity = SavedMediaEntity.fromDomain(
                item = item,
                isBookmarked = existing?.isBookmarked ?: false,
                isFavorite = true,
                savedAt = existing?.savedAt ?: now,
                updatedAt = now
            )
            savedMediaDao.upsert(entity)
            true
        }
    }

    override suspend fun saveBookmark(item: MediaItem) {
        val now = System.currentTimeMillis()
        val existing = savedMediaDao.getById(item.id)
        savedMediaDao.upsert(
            SavedMediaEntity.fromDomain(
                item = item,
                isBookmarked = true,
                isFavorite = existing?.isFavorite ?: false,
                savedAt = existing?.savedAt ?: now,
                updatedAt = now
            )
        )
    }

    override suspend fun removeBookmark(mediaId: String) {
        val existing = savedMediaDao.getById(mediaId) ?: return
        val inCollections = savedMediaDao.countCollectionsForMedia(mediaId) > 0
        if (existing.isFavorite || inCollections) {
            savedMediaDao.upsert(existing.copy(isBookmarked = false, updatedAt = System.currentTimeMillis()))
        } else {
            savedMediaDao.deleteById(mediaId)
        }
    }

    override suspend fun getSavedMedia(mediaId: String): MediaItem? =
        savedMediaDao.getById(mediaId)?.toDomain()

    override suspend fun createCollection(name: String, description: String?): Long {
        val now = System.currentTimeMillis()
        return collectionDao.insertCollection(
            CollectionEntity(
                name = name.trim(),
                description = description?.trim()?.ifBlank { null },
                coverImageUrl = null,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    override suspend fun renameCollection(collectionId: Long, name: String, description: String?) {
        collectionDao.updateCollection(
            id = collectionId,
            name = name.trim(),
            description = description?.trim()?.ifBlank { null },
            updatedAt = System.currentTimeMillis()
        )
    }

    override suspend fun deleteCollection(collectionId: Long) {
        collectionDao.deleteCollection(collectionId)
    }

    override suspend fun addMediaToCollection(collectionId: Long, item: MediaItem) {
        val now = System.currentTimeMillis()
        val existing = savedMediaDao.getById(item.id)
        savedMediaDao.upsert(
            SavedMediaEntity.fromDomain(
                item = item,
                isBookmarked = true,
                isFavorite = existing?.isFavorite ?: false,
                savedAt = existing?.savedAt ?: now,
                updatedAt = now
            )
        )
        collectionDao.addCrossRef(
            CollectionMediaCrossRef(
                collectionId = collectionId,
                mediaId = item.id,
                addedAt = now
            )
        )
        collectionDao.updateCover(collectionId, item.thumbnailUrl, now)
    }

    override suspend fun removeMediaFromCollection(collectionId: Long, mediaId: String) {
        val now = System.currentTimeMillis()
        collectionDao.removeCrossRef(collectionId, mediaId)
        val newCover = collectionDao.latestThumbnailForCollection(collectionId)
        collectionDao.updateCover(collectionId, newCover, now)
        val saved = savedMediaDao.getById(mediaId)
        if (saved != null && !saved.isBookmarked && !saved.isFavorite) {
            if (savedMediaDao.countCollectionsForMedia(mediaId) == 0) {
                savedMediaDao.deleteById(mediaId)
            }
        }
    }
}
