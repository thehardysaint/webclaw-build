package com.hardysaint.webclaw.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.hardysaint.webclaw.data.local.entity.BrowsingHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BrowsingHistoryDao {
    @Upsert
    suspend fun upsert(item: BrowsingHistoryEntity)

    @Query("SELECT * FROM browsing_history ORDER BY lastViewedAt DESC LIMIT 100")
    fun observeRecent(): Flow<List<BrowsingHistoryEntity>>

    @Query("DELETE FROM browsing_history")
    suspend fun clear()
}
