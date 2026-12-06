package com.hardysaint.webclaw.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.hardysaint.webclaw.data.database.entity.CollectionEntity
import com.hardysaint.webclaw.data.database.entity.CollectionMediaCrossRef
import com.hardysaint.webclaw.data.database.entity.CollectionSummaryRow
import com.hardysaint.webclaw.data.database.entity.DownloadEntity
import com.hardysaint.webclaw.data.database.entity.SavedMediaEntity
import com.hardysaint.webclaw.data.database.entity.SearchHistoryEntity
import com.hardysaint.webclaw.data.database.entity.ViewHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedMediaDao {

    @Upsert
    suspend fun upsert(entity: SavedMediaEntity)

    @Query("SELECT * FROM saved_media WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SavedMediaEntity?

    @Query("SELECT * FROM saved_media WHERE isBookmarked = 1 ORDER BY savedAt DESC")
    fun observeBookmarked(): Flow<List<SavedMediaEntity>>

    @Query("SELECT * FROM saved_media WHERE isFavorite = 1 ORDER BY updatedAt DESC")
    fun observeFavorites(): Flow<List<SavedMediaEntity>>

    @Query("SELECT id FROM saved_media WHERE isBookmarked = 1")
    fun observeBookmarkedIds(): Flow<List<String>>

    @Query("SELECT id FROM saved_media WHERE isFavorite = 1")
    fun observeFavoriteIds(): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM saved_media WHERE id = :id AND isBookmarked = 1)")
    fun observeIsBookmarked(id: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM saved_media WHERE id = :id AND isFavorite = 1)")
    fun observeIsFavorite(id: String): Flow<Boolean>

    @Query("SELECT COUNT(*) FROM collection_media_cross_ref WHERE mediaId = :mediaId")
    suspend fun countCollectionsForMedia(mediaId: String): Int

    @Query("DELETE FROM saved_media WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface CollectionDao {

    @Insert
    suspend fun insertCollection(entity: CollectionEntity): Long

    @Query("UPDATE collections SET name = :name, description = :description, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateCollection(id: Long, name: String, description: String?, updatedAt: Long)

    @Query("UPDATE collections SET coverImageUrl = :coverUrl, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateCover(id: Long, coverUrl: String?, updatedAt: Long)

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun deleteCollection(id: Long)

    @Query("SELECT * FROM collections WHERE id = :id LIMIT 1")
    fun observeCollection(id: Long): Flow<CollectionEntity?>

    @Query(
        """
        SELECT c.id, c.name, c.description,
               COALESCE(c.coverImageUrl, (
                   SELECT sm.thumbnailUrl
                   FROM collection_media_cross_ref x
                   INNER JOIN saved_media sm ON sm.id = x.mediaId
                   WHERE x.collectionId = c.id
                   ORDER BY x.addedAt DESC
                   LIMIT 1
               )) AS coverImageUrl,
               c.createdAt, c.updatedAt,
               COUNT(r.mediaId) AS itemCount
        FROM collections c
        LEFT JOIN collection_media_cross_ref r ON r.collectionId = c.id
        GROUP BY c.id
        ORDER BY c.updatedAt DESC
        """
    )
    fun observeCollectionSummaries(): Flow<List<CollectionSummaryRow>>

    @Query(
        """
        SELECT sm.*
        FROM saved_media sm
        INNER JOIN collection_media_cross_ref r ON r.mediaId = sm.id
        WHERE r.collectionId = :collectionId
        ORDER BY r.addedAt DESC
        """
    )
    fun observeMediaInCollection(collectionId: Long): Flow<List<SavedMediaEntity>>

    @Query("SELECT collectionId FROM collection_media_cross_ref WHERE mediaId = :mediaId")
    fun observeCollectionIdsForMedia(mediaId: String): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addCrossRef(ref: CollectionMediaCrossRef)

    @Query("DELETE FROM collection_media_cross_ref WHERE collectionId = :collectionId AND mediaId = :mediaId")
    suspend fun removeCrossRef(collectionId: Long, mediaId: String)

    @Query(
        """
        SELECT sm.thumbnailUrl
        FROM saved_media sm
        INNER JOIN collection_media_cross_ref r ON r.mediaId = sm.id
        WHERE r.collectionId = :collectionId
        ORDER BY r.addedAt DESC
        LIMIT 1
        """
    )
    suspend fun latestThumbnailForCollection(collectionId: Long): String?
}

@Dao
interface HistoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearch(entity: SearchHistoryEntity)

    @Query("SELECT * FROM search_history ORDER BY timestamp DESC LIMIT :limit")
    fun observeSearchHistory(limit: Int): Flow<List<SearchHistoryEntity>>

    @Query("DELETE FROM search_history WHERE id = :id")
    suspend fun deleteSearch(id: Long)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()

    @Upsert
    suspend fun upsertView(entity: ViewHistoryEntity)

    @Query("SELECT * FROM view_history ORDER BY viewedAt DESC LIMIT :limit")
    fun observeViewHistory(limit: Int): Flow<List<ViewHistoryEntity>>

    @Query("SELECT * FROM view_history WHERE mediaId = :mediaId LIMIT 1")
    suspend fun getViewById(mediaId: String): ViewHistoryEntity?

    @Query(
        """
        SELECT providerId
        FROM view_history
        GROUP BY providerId
        ORDER BY MAX(viewedAt) DESC
        LIMIT :limit
        """
    )
    fun observeRecentProviders(limit: Int): Flow<List<String>>

    @Query("DELETE FROM view_history WHERE mediaId = :mediaId")
    suspend fun deleteView(mediaId: String)

    @Query("DELETE FROM view_history")
    suspend fun clearViewHistory()
}

@Dao
interface DownloadDao {

    @Insert
    suspend fun insert(entity: DownloadEntity): Long

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE mediaId = :mediaId ORDER BY createdAt DESC LIMIT 1")
    suspend fun getLatestForMedia(mediaId: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE mediaId = :mediaId ORDER BY createdAt DESC LIMIT 1")
    fun observeLatestForMedia(mediaId: String): Flow<DownloadEntity?>

    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE status = 'COMPLETED' ORDER BY updatedAt DESC")
    fun observeCompleted(): Flow<List<DownloadEntity>>

    @Query(
        """
        UPDATE downloads
        SET status = :status, downloadedBytes = :downloadedBytes, totalBytes = :totalBytes,
            localUri = COALESCE(:localUri, localUri), errorMessage = :errorMessage, updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun updateProgress(
        id: Long,
        status: String,
        downloadedBytes: Long,
        totalBytes: Long,
        localUri: String? = null,
        errorMessage: String? = null,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE downloads SET workRequestId = :workId, status = :status, errorMessage = NULL, updatedAt = :updatedAt WHERE id = :id")
    suspend fun attachWorkRequest(id: Long, workId: String, status: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM downloads WHERE status IN ('COMPLETED', 'CANCELED', 'FAILED')")
    suspend fun clearFinished()
}
