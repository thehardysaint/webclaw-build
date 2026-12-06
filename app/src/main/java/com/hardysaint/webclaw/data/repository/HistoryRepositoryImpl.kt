package com.hardysaint.webclaw.data.repository

import com.hardysaint.webclaw.data.database.dao.HistoryDao
import com.hardysaint.webclaw.data.database.entity.SearchHistoryEntity
import com.hardysaint.webclaw.data.database.entity.ViewHistoryEntity
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.domain.model.SearchHistoryItem
import com.hardysaint.webclaw.domain.model.ViewHistoryItem
import com.hardysaint.webclaw.domain.repository.HistoryRepository
import com.hardysaint.webclaw.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HistoryRepositoryImpl @Inject constructor(
    private val historyDao: HistoryDao,
    private val preferencesRepository: PreferencesRepository
) : HistoryRepository {

    override fun observeSearchHistory(limit: Int): Flow<List<SearchHistoryItem>> =
        historyDao.observeSearchHistory(limit).map { rows ->
            rows.map { SearchHistoryItem(id = it.id, query = it.query, timestamp = it.timestamp) }
        }

    override fun observeViewHistory(limit: Int): Flow<List<ViewHistoryItem>> =
        historyDao.observeViewHistory(limit).map { rows ->
            rows.map { ViewHistoryItem(media = it.toMediaItem(), viewedAt = it.viewedAt) }
        }

    override fun observeRecentProviders(limit: Int): Flow<List<ProviderId>> =
        historyDao.observeRecentProviders(limit).map { ids ->
            ids.mapNotNull(ProviderId::fromId)
        }

    override suspend fun recordSearch(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        if (!preferencesRepository.preferences.first().recordSearchHistory) return
        historyDao.upsertSearch(
            SearchHistoryEntity(
                query = clean,
                normalizedQuery = clean.lowercase(Locale.US),
                timestamp = System.currentTimeMillis()
            )
        )
    }

    override suspend fun deleteSearchEntry(id: Long) {
        historyDao.deleteSearch(id)
    }

    override suspend fun clearSearchHistory() {
        historyDao.clearSearchHistory()
    }

    override suspend fun recordView(item: MediaItem) {
        if (!preferencesRepository.preferences.first().recordBrowsingHistory) return
        historyDao.upsertView(ViewHistoryEntity.fromDomain(item))
    }

    override suspend fun deleteViewEntry(mediaId: String) {
        historyDao.deleteView(mediaId)
    }

    override suspend fun clearViewHistory() {
        historyDao.clearViewHistory()
    }
}
