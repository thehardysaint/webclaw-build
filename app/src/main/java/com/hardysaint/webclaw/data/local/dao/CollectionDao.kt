package com.hardysaint.webclaw.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.hardysaint.webclaw.data.local.entity.CollectionEntity
import com.hardysaint.webclaw.data.local.entity.CollectionMediaCrossRef
import com.hardysaint.webclaw.data.local.entity.CollectionWithCount
import kotlinx.coroutines.flow.Flow

@Dao
interface CollectionDao {
    @Query("SELECT collections.*, (SELECT COUNT(*) FROM collection_media WHERE collectionId = collections.id) AS mediaCount FROM collections ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CollectionWithCount>>

    @Query("SELECT * FROM collections WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CollectionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(collection: CollectionEntity)

    @Update
    suspend fun update(collection: CollectionEntity)

    @Delete
    suspend fun delete(collection: CollectionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addItem(reference: CollectionMediaCrossRef)

    @Query("DELETE FROM collection_media WHERE collectionId = :collectionId AND mediaId = :mediaId")
    suspend fun removeItem(collectionId: String, mediaId: String)
}
