package com.hardysaint.webclaw.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.hardysaint.webclaw.data.local.entity.SearchHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SearchHistoryDao {
    @Query("DELETE FROM search_history WHERE normalizedQuery = :normalizedQuery")
    suspend fun deleteByNormalizedQuery(normalizedQuery: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: SearchHistoryEntity)

    @Query("SELECT query FROM search_history ORDER BY searchedAt DESC LIMIT 20")
    fun observeRecentQueries(): Flow<List<String>>

    @Query("DELETE FROM search_history")
    suspend fun clear()
}
