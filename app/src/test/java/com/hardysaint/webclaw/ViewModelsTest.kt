package com.hardysaint.webclaw

import com.hardysaint.webclaw.domain.model.AggregatedMediaPage
import com.hardysaint.webclaw.domain.model.CollectionDetail
import com.hardysaint.webclaw.domain.model.DownloadRecord
import com.hardysaint.webclaw.domain.model.MediaCollection
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.ProviderError
import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.domain.model.ProviderInfo
import com.hardysaint.webclaw.domain.model.ProviderResult
import com.hardysaint.webclaw.domain.model.SavedSortOrder
import com.hardysaint.webclaw.domain.model.SearchFilters
import com.hardysaint.webclaw.domain.model.SearchHistoryItem
import com.hardysaint.webclaw.domain.model.ViewHistoryItem
import com.hardysaint.webclaw.domain.repository.DownloadRepository
import com.hardysaint.webclaw.domain.repository.HistoryRepository
import com.hardysaint.webclaw.domain.repository.LibraryRepository
import com.hardysaint.webclaw.domain.repository.MediaDiscoveryRepository
import com.hardysaint.webclaw.domain.usecase.DeduplicateMediaUseCase
import com.hardysaint.webclaw.ui.screens.discover.DiscoverViewModel
import com.hardysaint.webclaw.ui.screens.explore.ExploreViewModel
import com.hardysaint.webclaw.ui.screens.search.SearchViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelsTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun item(id: String) = MediaItem(
        id = "wikimedia:$id",
        providerId = ProviderId.WIKIMEDIA,
        externalId = id,
        title = "Item $id",
        mediaType = MediaType.IMAGE,
        thumbnailUrl = "https://example.org/$id.jpg",
        sourceUrl = "https://example.org/wiki/$id"
    )

    @Test
    fun discoverViewModel_loadsInitialPaginatesAndHandlesErrorRetry() = runTest {
        var shouldFail = false
        val discovery = object : StubDiscoveryRepository() {
            override suspend fun discover(
                filters: SearchFilters,
                cursors: Map<ProviderId, String?>,
                pageSizePerProvider: Int
            ): AggregatedMediaPage {
                if (shouldFail) {
                    return AggregatedMediaPage(
                        items = emptyList(),
                        nextCursors = emptyMap(),
                        providerErrors = listOf(ProviderError.Network(ProviderId.WIKIMEDIA, "Offline")),
                        activeProviders = listOf(ProviderId.WIKIMEDIA)
                    )
                }
                return if (cursors.isEmpty()) {
                    AggregatedMediaPage(
                        items = listOf(item("1"), item("2")),
                        nextCursors = mapOf(ProviderId.WIKIMEDIA to "p2"),
                        providerErrors = emptyList(),
                        activeProviders = listOf(ProviderId.WIKIMEDIA)
                    )
                } else {
                    AggregatedMediaPage(
                        items = listOf(item("2"), item("3")), // item 2 duplicates page 1
                        nextCursors = mapOf(ProviderId.WIKIMEDIA to null),
                        providerErrors = emptyList(),
                        activeProviders = listOf(ProviderId.WIKIMEDIA)
                    )
                }
            }
        }

        val vm = DiscoverViewModel(
            discoveryRepository = discovery,
            libraryRepository = StubLibraryRepository(),
            downloadRepository = StubDownloadRepository(),
            preferencesRepository = FakePreferencesRepository(),
            deduplicateUseCase = DeduplicateMediaUseCase()
        )
        advanceUntilIdle()

        assertEquals(2, vm.uiState.value.items.size)
        assertTrue(vm.uiState.value.hasMore)
        assertNull(vm.uiState.value.fatalError)

        vm.loadMore()
        advanceUntilIdle()
        assertEquals(listOf("wikimedia:1", "wikimedia:2", "wikimedia:3"), vm.uiState.value.items.map { it.id })
        assertFalse(vm.uiState.value.hasMore)

        shouldFail = true
        vm.selectMediaType(MediaType.VIDEO)
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.fatalError)

        shouldFail = false
        vm.retry()
        advanceUntilIdle()
        assertNull(vm.uiState.value.fatalError)
        assertEquals(2, vm.uiState.value.items.size)
    }

    @Test
    fun searchViewModel_recordsHistoryAndClearsQuery() = runTest {
        val history = RecordingHistoryRepository()
        val discovery = object : StubDiscoveryRepository() {
            override suspend fun search(
                query: String,
                filters: SearchFilters,
                cursors: Map<ProviderId, String?>,
                pageSizePerProvider: Int
            ) = AggregatedMediaPage(
                items = listOf(item(query)),
                nextCursors = emptyMap(),
                providerErrors = emptyList(),
                activeProviders = listOf(ProviderId.WIKIMEDIA)
            )
        }

        val vm = SearchViewModel(
            discoveryRepository = discovery,
            libraryRepository = StubLibraryRepository(),
            historyRepository = history,
            downloadRepository = StubDownloadRepository(),
            preferencesRepository = FakePreferencesRepository(),
            deduplicateUseCase = DeduplicateMediaUseCase()
        )

        vm.submitSearch("aurora")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.hasSearched)
        assertEquals("aurora", vm.uiState.value.submittedQuery)
        assertEquals(1, vm.uiState.value.items.size)
        assertEquals(listOf("aurora"), history.recordedQueries)

        vm.clearQuery()
        assertFalse(vm.uiState.value.hasSearched)
        assertTrue(vm.uiState.value.items.isEmpty())

        vm.clearSearchHistory()
        advanceUntilIdle()
        assertTrue(history.recordedQueries.isEmpty())
    }

    @Test
    fun exploreViewModel_keepsRefreshingUntilAllSpotlightsFinish() = runTest(testDispatcher) {
        val gate = CompletableDeferred<Unit>()
        var searchCalls = 0
        val discovery = object : StubDiscoveryRepository() {
            override suspend fun search(
                query: String,
                filters: SearchFilters,
                cursors: Map<ProviderId, String?>,
                pageSizePerProvider: Int
            ): AggregatedMediaPage {
                searchCalls++
                if (searchCalls > 3) {
                    gate.await()
                }
                return AggregatedMediaPage(
                    items = listOf(item("sp_$searchCalls")),
                    nextCursors = emptyMap(),
                    providerErrors = emptyList(),
                    activeProviders = listOf(ProviderId.WIKIMEDIA)
                )
            }
        }

        val vm = ExploreViewModel(
            discoveryRepository = discovery,
            preferencesRepository = FakePreferencesRepository()
        )
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isRefreshing)
        assertEquals(3, vm.uiState.value.previews.size)

        vm.refresh()
        runCurrent()
        assertTrue("isRefreshing must stay true while spotlight calls are still pending", vm.uiState.value.isRefreshing)

        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isRefreshing)
        collector.cancel()
    }
}

private open class StubDiscoveryRepository : MediaDiscoveryRepository {
    override suspend fun discover(filters: SearchFilters, cursors: Map<ProviderId, String?>, pageSizePerProvider: Int) =
        AggregatedMediaPage(emptyList(), emptyMap(), emptyList(), emptyList())
    override suspend fun search(query: String, filters: SearchFilters, cursors: Map<ProviderId, String?>, pageSizePerProvider: Int) =
        AggregatedMediaPage(emptyList(), emptyMap(), emptyList(), emptyList())
    override suspend fun getMediaDetails(mediaId: String): MediaItem? = null
    override suspend fun testProviderConnection(providerId: ProviderId): ProviderResult<Int> = ProviderResult.Success(1)
    override fun getCachedMedia(mediaId: String): MediaItem? = null
    override fun cacheMediaList(items: List<MediaItem>, setAsActiveQueue: Boolean) {}
    override fun getActiveQueue(): List<MediaItem> = emptyList()
    override fun observeProviderInfos(): Flow<List<ProviderInfo>> = MutableStateFlow(emptyList())
}

private class StubLibraryRepository : LibraryRepository {
    override fun observeSavedMedia(query: String, mediaType: MediaType?, sortOrder: SavedSortOrder) = MutableStateFlow<List<MediaItem>>(emptyList())
    override fun observeFavorites() = MutableStateFlow<List<MediaItem>>(emptyList())
    override fun observeSavedIds() = MutableStateFlow<Set<String>>(emptySet())
    override fun observeFavoriteIds() = MutableStateFlow<Set<String>>(emptySet())
    override fun observeIsSaved(mediaId: String) = MutableStateFlow(false)
    override fun observeIsFavorite(mediaId: String) = MutableStateFlow(false)
    override fun observeCollections() = MutableStateFlow<List<MediaCollection>>(emptyList())
    override fun observeCollectionDetail(collectionId: Long) = MutableStateFlow<CollectionDetail?>(null)
    override fun observeCollectionIdsForMedia(mediaId: String) = MutableStateFlow<Set<Long>>(emptySet())
    override suspend fun toggleBookmark(item: MediaItem) = true
    override suspend fun toggleFavorite(item: MediaItem) = true
    override suspend fun saveBookmark(item: MediaItem) {}
    override suspend fun removeBookmark(mediaId: String) {}
    override suspend fun getSavedMedia(mediaId: String): MediaItem? = null
    override suspend fun createCollection(name: String, description: String?) = 1L
    override suspend fun renameCollection(collectionId: Long, name: String, description: String?) {}
    override suspend fun deleteCollection(collectionId: Long) {}
    override suspend fun addMediaToCollection(collectionId: Long, item: MediaItem) {}
    override suspend fun removeMediaFromCollection(collectionId: Long, mediaId: String) {}
}

private class StubDownloadRepository : DownloadRepository {
    override fun observeDownloads() = MutableStateFlow<List<DownloadRecord>>(emptyList())
    override fun observeCompletedDownloads() = MutableStateFlow<List<DownloadRecord>>(emptyList())
    override fun observeDownloadForMedia(mediaId: String) = MutableStateFlow<DownloadRecord?>(null)
    override suspend fun enqueueDownload(item: MediaItem): Result<DownloadRecord> = Result.failure(UnsupportedOperationException())
    override suspend fun retryDownload(downloadId: Long): Result<Unit> = Result.success(Unit)
    override suspend fun cancelDownload(downloadId: Long) {}
    override suspend fun deleteDownload(downloadId: Long, deleteLocalFile: Boolean) {}
    override suspend fun clearCompletedHistory() {}
}

private class RecordingHistoryRepository : HistoryRepository {
    val recordedQueries = mutableListOf<String>()
    override fun observeSearchHistory(limit: Int) = MutableStateFlow<List<SearchHistoryItem>>(emptyList())
    override fun observeViewHistory(limit: Int) = MutableStateFlow<List<ViewHistoryItem>>(emptyList())
    override fun observeRecentProviders(limit: Int) = MutableStateFlow<List<ProviderId>>(emptyList())
    override suspend fun recordSearch(query: String) { recordedQueries.add(query) }
    override suspend fun deleteSearchEntry(id: Long) {}
    override suspend fun clearSearchHistory() { recordedQueries.clear() }
    override suspend fun recordView(item: MediaItem) {}
    override suspend fun deleteViewEntry(mediaId: String) {}
    override suspend fun clearViewHistory() {}
}
