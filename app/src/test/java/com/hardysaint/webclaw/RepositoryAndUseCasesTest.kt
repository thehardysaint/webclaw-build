package com.hardysaint.webclaw

import com.hardysaint.webclaw.data.database.dao.DownloadDao
import com.hardysaint.webclaw.data.database.dao.HistoryDao
import com.hardysaint.webclaw.data.database.dao.SavedMediaDao
import com.hardysaint.webclaw.data.database.entity.DownloadEntity
import com.hardysaint.webclaw.data.database.entity.SavedMediaEntity
import com.hardysaint.webclaw.data.database.entity.SearchHistoryEntity
import com.hardysaint.webclaw.data.database.entity.ViewHistoryEntity
import com.hardysaint.webclaw.data.provider.DefaultProviderRegistry
import com.hardysaint.webclaw.data.repository.DownloadRepositoryImpl
import com.hardysaint.webclaw.data.repository.DuplicateDownloadException
import com.hardysaint.webclaw.data.repository.MediaDiscoveryRepositoryImpl
import com.hardysaint.webclaw.data.repository.MediaSessionStore
import com.hardysaint.webclaw.domain.model.AppPreferences
import com.hardysaint.webclaw.domain.model.DownloadFolderOption
import com.hardysaint.webclaw.domain.model.DownloadPermission
import com.hardysaint.webclaw.domain.model.DownloadStatus
import com.hardysaint.webclaw.domain.model.GridDensity
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaPage
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackQuality
import com.hardysaint.webclaw.domain.model.ProviderCapability
import com.hardysaint.webclaw.domain.model.ProviderError
import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.domain.model.ProviderInfo
import com.hardysaint.webclaw.domain.model.ProviderResult
import com.hardysaint.webclaw.domain.model.ProviderStatus
import com.hardysaint.webclaw.domain.model.ResolutionFilter
import com.hardysaint.webclaw.domain.model.SearchFilters
import com.hardysaint.webclaw.domain.model.SortOption
import com.hardysaint.webclaw.domain.model.ThemeMode
import com.hardysaint.webclaw.domain.provider.MediaProvider
import com.hardysaint.webclaw.domain.repository.PreferencesRepository
import com.hardysaint.webclaw.domain.usecase.BuildSimilarQueryUseCase
import com.hardysaint.webclaw.domain.usecase.DeduplicateMediaUseCase
import com.hardysaint.webclaw.domain.usecase.InterleavePagesUseCase
import com.hardysaint.webclaw.download.DownloadScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RepositoryAndUseCasesTest {

    private fun sampleItem(
        id: String,
        provider: ProviderId = ProviderId.WIKIMEDIA,
        sourceUrl: String = "https://example.org/$id",
        width: Int? = 2000,
        height: Int? = 1200,
        downloadPermission: DownloadPermission = DownloadPermission.ALLOWED,
        tags: List<String> = emptyList()
    ) = MediaItem(
        id = "${provider.id}:$id",
        providerId = provider,
        externalId = id,
        title = "Title $id",
        mediaType = MediaType.IMAGE,
        thumbnailUrl = "https://cdn.example.org/$id-thumb.jpg",
        fullUrl = "https://cdn.example.org/$id-full.jpg",
        sourceUrl = sourceUrl,
        width = width,
        height = height,
        mimeType = "image/jpeg",
        downloadPermission = downloadPermission,
        tags = tags,
        detailsResolved = true
    )

    @Test
    fun deduplicate_removesDuplicateIdsAndNormalizedUrls() {
        val useCase = DeduplicateMediaUseCase()
        val a = sampleItem("1", ProviderId.WIKIMEDIA, sourceUrl = "https://www.example.org/photo/1/")
        val b = sampleItem("2", ProviderId.OPENVERSE, sourceUrl = "http://example.org/photo/1")
        val c = sampleItem("3", ProviderId.NASA, sourceUrl = "https://nasa.gov/photo/3")

        val result = useCase(listOf(a, b, c))
        assertEquals(listOf(a.id, c.id), result.map { it.id })
    }

    @Test
    fun buildSimilarQuery_prefersCleanTagsThenTitle() {
        val useCase = BuildSimilarQueryUseCase()
        val tagged = sampleItem("x", tags = listOf("nebula", "the", "hubble", "space"))
        assertEquals("nebula hubble space", useCase(tagged))

        val untagged = sampleItem("y").copy(title = "The Golden Gate Bridge Photo")
        assertEquals("Golden Gate Bridge", useCase(untagged))
    }

    @Test
    fun discoveryRepository_isolatesProviderFailureAndPreservesHealthyResults() = runTest {
        val healthy = FakeMediaProvider(
            id = ProviderId.WIKIMEDIA,
            configured = true,
            searchResult = { _, _ ->
                ProviderResult.Success(
                    MediaPage(
                        providerId = ProviderId.WIKIMEDIA,
                        items = listOf(sampleItem("w1", ProviderId.WIKIMEDIA), sampleItem("w2", ProviderId.WIKIMEDIA)),
                        nextCursor = "20"
                    )
                )
            }
        )
        val failing = FakeMediaProvider(
            id = ProviderId.OPENVERSE,
            configured = true,
            searchResult = { _, _ ->
                ProviderResult.Failure(ProviderError.RateLimited(ProviderId.OPENVERSE))
            }
        )
        val missingKey = FakeMediaProvider(
            id = ProviderId.UNSPLASH,
            configured = false,
            searchResult = { _, _ -> ProviderResult.Failure(ProviderError.MissingApiKey(ProviderId.UNSPLASH)) }
        )

        val prefs = FakePreferencesRepository(
            AppPreferences(enabledProviders = setOf(ProviderId.WIKIMEDIA, ProviderId.OPENVERSE, ProviderId.UNSPLASH))
        )
        val repo = MediaDiscoveryRepositoryImpl(
            registry = DefaultProviderRegistry(listOf(healthy, failing, missingKey)),
            preferencesRepository = prefs,
            sessionStore = MediaSessionStore(),
            savedMediaDao = NoOpSavedMediaDao(),
            historyDao = NoOpHistoryDao(),
            deduplicateUseCase = DeduplicateMediaUseCase(),
            interleaveUseCase = InterleavePagesUseCase()
        )

        val page = repo.search("nebula", SearchFilters())
        assertEquals(2, page.items.size)
        assertTrue(page.hasMore)
        assertEquals("20", page.nextCursors[ProviderId.WIKIMEDIA])
        assertEquals(1, page.providerErrors.size)
        assertEquals(ProviderId.OPENVERSE, page.providerErrors.first().providerId)
        assertEquals(listOf(ProviderId.UNSPLASH), page.skippedKeyProviders)
    }

    @Test
    fun discoveryRepository_appliesResolutionFilterAndPaginationCursor() = runTest {
        var lastCursor: String? = "unset"
        val provider = FakeMediaProvider(
            id = ProviderId.NASA,
            configured = true,
            searchResult = { _, cursor ->
                lastCursor = cursor
                ProviderResult.Success(
                    MediaPage(
                        providerId = ProviderId.NASA,
                        items = listOf(
                            sampleItem("sd", ProviderId.NASA, width = 800, height = 600),
                            sampleItem("uhd", ProviderId.NASA, width = 4096, height = 2160)
                        ),
                        nextCursor = if (cursor == null) "2" else null
                    )
                )
            }
        )
        val repo = MediaDiscoveryRepositoryImpl(
            registry = DefaultProviderRegistry(listOf(provider)),
            preferencesRepository = FakePreferencesRepository(AppPreferences(enabledProviders = setOf(ProviderId.NASA))),
            sessionStore = MediaSessionStore(),
            savedMediaDao = NoOpSavedMediaDao(),
            historyDao = NoOpHistoryDao(),
            deduplicateUseCase = DeduplicateMediaUseCase(),
            interleaveUseCase = InterleavePagesUseCase()
        )

        val page1 = repo.search("mars", SearchFilters(resolution = ResolutionFilter.ULTRA_HD))
        assertEquals(listOf("nasa:uhd"), page1.items.map { it.id })
        assertEquals(null, lastCursor)

        val page2 = repo.search("mars", SearchFilters(resolution = ResolutionFilter.ULTRA_HD), cursors = page1.nextCursors)
        assertEquals("2", lastCursor)
        assertFalse(page2.hasMore)
    }

    @Test
    fun downloadRepository_enforcesPermissionsPreventsDuplicatesAndHandlesCancelRetry() = runTest {
        val dao = InMemoryDownloadDao()
        val scheduler = FakeDownloadScheduler()
        val discoveryRepo = MediaDiscoveryRepositoryImpl(
            registry = DefaultProviderRegistry(emptyList()),
            preferencesRepository = FakePreferencesRepository(),
            sessionStore = MediaSessionStore(),
            savedMediaDao = NoOpSavedMediaDao(),
            historyDao = NoOpHistoryDao(),
            deduplicateUseCase = DeduplicateMediaUseCase(),
            interleaveUseCase = InterleavePagesUseCase()
        )
        val repo = DownloadRepositoryImpl(dao, discoveryRepo, FakePreferencesRepository(), scheduler)

        // Restricted item (e.g. YouTube) must be rejected
        val ytItem = sampleItem("yt1", ProviderId.YOUTUBE, downloadPermission = DownloadPermission.OPEN_SOURCE_REQUIRED)
        val rejected = repo.enqueueDownload(ytItem)
        assertTrue(rejected.isFailure)

        // Allowed item succeeds and schedules worker
        val openItem = sampleItem("ok1", ProviderId.WIKIMEDIA)
        val queued = repo.enqueueDownload(openItem).getOrThrow()
        assertEquals(DownloadStatus.QUEUED, queued.status)
        assertEquals(1, scheduler.scheduledIds.size)

        // Cancel transitions to CANCELED and cancels work request
        repo.cancelDownload(queued.id)
        assertEquals(DownloadStatus.CANCELED.name, dao.getById(queued.id)?.status)
        assertEquals(1, scheduler.canceledWorkIds.size)

        // Retry schedules again
        repo.retryDownload(queued.id).getOrThrow()
        assertEquals(DownloadStatus.QUEUED.name, dao.getById(queued.id)?.status)
        assertEquals(2, scheduler.scheduledIds.size)

        // Completed item blocks duplicate re-download
        dao.updateProgress(queued.id, DownloadStatus.COMPLETED.name, 1024, 1024, localUri = "content://media/1")
        val dup = repo.enqueueDownload(openItem)
        assertTrue(dup.exceptionOrNull() is DuplicateDownloadException)
    }
}

// --- Test Fakes ---

internal class FakeMediaProvider(
    override val id: ProviderId,
    private val configured: Boolean = true,
    private val searchResult: suspend (String, String?) -> ProviderResult<MediaPage>
) : MediaProvider {
    override val info: ProviderInfo = ProviderInfo(
        id = id,
        description = "Fake",
        supportedMediaTypes = MediaType.entries.toSet(),
        capabilities = setOf(ProviderCapability.SEARCH),
        status = if (configured) ProviderStatus.AVAILABLE else ProviderStatus.REQUIRES_API_KEY,
        licenseSummary = "CC0"
    )
    override fun isConfigured(): Boolean = configured
    override suspend fun search(query: String, filters: SearchFilters, cursor: String?, pageSize: Int) =
        searchResult(query, cursor)
    override suspend fun discover(filters: SearchFilters, cursor: String?, pageSize: Int) =
        searchResult("discover", cursor)
    override suspend fun getMediaDetails(externalId: String, existing: MediaItem?) =
        existing?.let { ProviderResult.Success(it.copy(detailsResolved = true)) }
            ?: ProviderResult.Failure(ProviderError.Http(id, 404))
}

internal class FakePreferencesRepository(initial: AppPreferences = AppPreferences()) : PreferencesRepository {
    private val state = MutableStateFlow(initial)
    override val preferences: Flow<AppPreferences> = state
    override suspend fun setThemeMode(mode: ThemeMode) { state.value = state.value.copy(themeMode = mode) }
    override suspend fun setGridDensity(density: GridDensity) { state.value = state.value.copy(gridDensity = density) }
    override suspend fun setReduceMotion(reduce: Boolean) { state.value = state.value.copy(reduceMotion = reduce) }
    override suspend fun setProviderEnabled(providerId: ProviderId, enabled: Boolean) {
        val next = state.value.enabledProviders.toMutableSet()
        if (enabled) next.add(providerId) else next.remove(providerId)
        state.value = state.value.copy(enabledProviders = next)
    }
    override suspend fun setPreferredMediaTypes(types: Set<MediaType>) { state.value = state.value.copy(preferredMediaTypes = types) }
    override suspend fun setDefaultSort(sort: SortOption) { state.value = state.value.copy(defaultSort = sort) }
    override suspend fun setAutoplayGifs(enabled: Boolean) { state.value = state.value.copy(autoplayGifs = enabled) }
    override suspend fun setAutoplayVideoPreviews(enabled: Boolean) { state.value = state.value.copy(autoplayVideoPreviews = enabled) }
    override suspend fun setPlaybackQuality(quality: PlaybackQuality) { state.value = state.value.copy(playbackQuality = quality) }
    override suspend fun setMuteVideosByDefault(muted: Boolean) { state.value = state.value.copy(muteVideosByDefault = muted) }
    override suspend fun setDownloadFolder(folder: DownloadFolderOption) { state.value = state.value.copy(downloadFolder = folder) }
    override suspend fun setDownloadNotifications(enabled: Boolean) { state.value = state.value.copy(downloadNotifications = enabled) }
    override suspend fun setRecordSearchHistory(enabled: Boolean) { state.value = state.value.copy(recordSearchHistory = enabled) }
    override suspend fun setRecordBrowsingHistory(enabled: Boolean) { state.value = state.value.copy(recordBrowsingHistory = enabled) }
    override suspend fun toggleHiddenCategory(categoryId: String) {
        val next = state.value.hiddenCategories.toMutableSet()
        if (!next.add(categoryId)) next.remove(categoryId)
        state.value = state.value.copy(hiddenCategories = next)
    }
}

private class NoOpSavedMediaDao : SavedMediaDao {
    override suspend fun upsert(entity: SavedMediaEntity) {}
    override suspend fun getById(id: String): SavedMediaEntity? = null
    override fun observeBookmarked(): Flow<List<SavedMediaEntity>> = MutableStateFlow(emptyList())
    override fun observeFavorites(): Flow<List<SavedMediaEntity>> = MutableStateFlow(emptyList())
    override fun observeBookmarkedIds(): Flow<List<String>> = MutableStateFlow(emptyList())
    override fun observeFavoriteIds(): Flow<List<String>> = MutableStateFlow(emptyList())
    override fun observeIsBookmarked(id: String): Flow<Boolean> = MutableStateFlow(false)
    override fun observeIsFavorite(id: String): Flow<Boolean> = MutableStateFlow(false)
    override suspend fun countCollectionsForMedia(mediaId: String): Int = 0
    override suspend fun deleteById(id: String) {}
}

private class NoOpHistoryDao : HistoryDao {
    override suspend fun upsertSearch(entity: SearchHistoryEntity) {}
    override fun observeSearchHistory(limit: Int): Flow<List<SearchHistoryEntity>> = MutableStateFlow(emptyList())
    override suspend fun deleteSearch(id: Long) {}
    override suspend fun clearSearchHistory() {}
    override suspend fun upsertView(entity: ViewHistoryEntity) {}
    override fun observeViewHistory(limit: Int): Flow<List<ViewHistoryEntity>> = MutableStateFlow(emptyList())
    override suspend fun getViewById(mediaId: String): ViewHistoryEntity? = null
    override fun observeRecentProviders(limit: Int): Flow<List<String>> = MutableStateFlow(emptyList())
    override suspend fun deleteView(mediaId: String) {}
    override suspend fun clearViewHistory() {}
}

private class InMemoryDownloadDao : DownloadDao {
    private var nextId = 1L
    private val rows = MutableStateFlow<List<DownloadEntity>>(emptyList())

    override suspend fun insert(entity: DownloadEntity): Long {
        val id = nextId++
        rows.value = rows.value + entity.copy(id = id)
        return id
    }
    override suspend fun getById(id: Long): DownloadEntity? = rows.value.firstOrNull { it.id == id }
    override suspend fun getLatestForMedia(mediaId: String): DownloadEntity? =
        rows.value.lastOrNull { it.mediaId == mediaId }
    override fun observeLatestForMedia(mediaId: String): Flow<DownloadEntity?> =
        rows.map { list -> list.lastOrNull { it.mediaId == mediaId } }
    override fun observeAll(): Flow<List<DownloadEntity>> = rows
    override fun observeCompleted(): Flow<List<DownloadEntity>> =
        rows.map { list -> list.filter { it.status == DownloadStatus.COMPLETED.name } }
    override suspend fun updateProgress(
        id: Long, status: String, downloadedBytes: Long, totalBytes: Long,
        localUri: String?, errorMessage: String?, updatedAt: Long
    ) {
        rows.value = rows.value.map {
            if (it.id == id) it.copy(
                status = status, downloadedBytes = downloadedBytes, totalBytes = totalBytes,
                localUri = localUri ?: it.localUri, errorMessage = errorMessage, updatedAt = updatedAt
            ) else it
        }
    }
    override suspend fun attachWorkRequest(id: Long, workId: String, status: String, updatedAt: Long) {
        rows.value = rows.value.map {
            if (it.id == id) it.copy(workRequestId = workId, status = status, errorMessage = null, updatedAt = updatedAt) else it
        }
    }
    override suspend fun deleteById(id: Long) { rows.value = rows.value.filterNot { it.id == id } }
    override suspend fun clearFinished() {
        rows.value = rows.value.filter { it.status == DownloadStatus.QUEUED.name || it.status == DownloadStatus.DOWNLOADING.name }
    }
}

private class FakeDownloadScheduler : DownloadScheduler {
    val scheduledIds = mutableListOf<Long>()
    val canceledWorkIds = mutableListOf<String>()
    override fun schedule(downloadId: Long): String {
        scheduledIds.add(downloadId)
        return "work-$downloadId-${scheduledIds.size}"
    }
    override fun cancel(workRequestId: String) { canceledWorkIds.add(workRequestId) }
    override fun deleteLocalFile(localUri: String) {}
}
