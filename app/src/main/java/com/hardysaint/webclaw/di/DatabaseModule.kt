package com.hardysaint.webclaw.di

import android.content.Context
import androidx.room.Room
import com.hardysaint.webclaw.data.local.WebClawDatabase
import com.hardysaint.webclaw.data.local.dao.BrowsingHistoryDao
import com.hardysaint.webclaw.data.local.dao.CollectionDao
import com.hardysaint.webclaw.data.local.dao.SavedMediaDao
import com.hardysaint.webclaw.data.local.dao.SearchHistoryDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): WebClawDatabase =
        Room.databaseBuilder(context, WebClawDatabase::class.java, "webclaw.db").build()

    @Provides
    fun provideSavedMediaDao(database: WebClawDatabase): SavedMediaDao = database.savedMediaDao()

    @Provides
    fun provideBrowsingHistoryDao(database: WebClawDatabase): BrowsingHistoryDao = database.browsingHistoryDao()

    @Provides
    fun provideCollectionDao(database: WebClawDatabase): CollectionDao = database.collectionDao()

    @Provides
    fun provideSearchHistoryDao(database: WebClawDatabase): SearchHistoryDao = database.searchHistoryDao()
}
