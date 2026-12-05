package com.hardysaint.webclaw.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.hardysaint.webclaw.data.local.entity.SavedMediaEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedMediaDao {
    @Upsert
    suspend fun upsert(item: SavedMediaEntity)

    @Query("SELECT * FROM saved_media WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SavedMediaEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM saved_media WHERE id = :id)")
    suspend fun exists(id: String): Boolean

    @Query("SELECT * FROM saved_media ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<SavedMediaEntity>>

    @Query("SELECT * FROM saved_media WHERE isFavorite = 1 ORDER BY savedAt DESC")
    fun observeFavorites(): Flow<List<SavedMediaEntity>>

    @Query("UPDATE saved_media SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: String, isFavorite: Boolean)

    @Query("SELECT saved_media.* FROM saved_media INNER JOIN collection_media ON saved_media.id = collection_media.mediaId WHERE collection_media.collectionId = :collectionId ORDER BY collection_media.addedAt DESC")
    fun observeCollectionItems(collectionId: String): Flow<List<SavedMediaEntity>>

    @Query("DELETE FROM saved_media WHERE id = :id")
    suspend fun deleteById(id: String)
}
