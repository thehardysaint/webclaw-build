package com.hardysaint.webclaw.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.hardysaint.webclaw.data.local.dao.BrowsingHistoryDao
import com.hardysaint.webclaw.data.local.dao.CollectionDao
import com.hardysaint.webclaw.data.local.dao.SavedMediaDao
import com.hardysaint.webclaw.data.local.dao.SearchHistoryDao
import com.hardysaint.webclaw.data.local.entity.BrowsingHistoryEntity
import com.hardysaint.webclaw.data.local.entity.CollectionEntity
import com.hardysaint.webclaw.data.local.entity.CollectionMediaCrossRef
import com.hardysaint.webclaw.data.local.entity.SavedMediaEntity
import com.hardysaint.webclaw.data.local.entity.SearchHistoryEntity

@Database(
    entities = [
        SavedMediaEntity::class,
        BrowsingHistoryEntity::class,
        CollectionEntity::class,
        CollectionMediaCrossRef::class,
        SearchHistoryEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class WebClawDatabase : RoomDatabase() {
    abstract fun savedMediaDao(): SavedMediaDao
    abstract fun browsingHistoryDao(): BrowsingHistoryDao
    abstract fun collectionDao(): CollectionDao
    abstract fun searchHistoryDao(): SearchHistoryDao
}
