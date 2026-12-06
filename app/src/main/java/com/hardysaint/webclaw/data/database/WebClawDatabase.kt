package com.hardysaint.webclaw.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.hardysaint.webclaw.data.database.dao.CollectionDao
import com.hardysaint.webclaw.data.database.dao.DownloadDao
import com.hardysaint.webclaw.data.database.dao.HistoryDao
import com.hardysaint.webclaw.data.database.dao.SavedMediaDao
import com.hardysaint.webclaw.data.database.entity.CollectionEntity
import com.hardysaint.webclaw.data.database.entity.CollectionMediaCrossRef
import com.hardysaint.webclaw.data.database.entity.DownloadEntity
import com.hardysaint.webclaw.data.database.entity.SavedMediaEntity
import com.hardysaint.webclaw.data.database.entity.SearchHistoryEntity
import com.hardysaint.webclaw.data.database.entity.ViewHistoryEntity

@Database(
    entities = [
        SavedMediaEntity::class,
        CollectionEntity::class,
        CollectionMediaCrossRef::class,
        SearchHistoryEntity::class,
        ViewHistoryEntity::class,
        DownloadEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class WebClawDatabase : RoomDatabase() {
    abstract fun savedMediaDao(): SavedMediaDao
    abstract fun collectionDao(): CollectionDao
    abstract fun historyDao(): HistoryDao
    abstract fun downloadDao(): DownloadDao

    companion object {
        const val DATABASE_NAME = "webclaw.db"
    }
}
