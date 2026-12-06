package com.hardysaint.webclaw.data.repository

import com.hardysaint.webclaw.core.util.MediaClassifier
import com.hardysaint.webclaw.data.database.dao.HistoryDao
import com.hardysaint.webclaw.data.database.dao.SavedMediaDao
import com.hardysaint.webclaw.data.database.entity.SavedMediaEntity
import com.hardysaint.webclaw.domain.model.AggregatedMediaPage
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaOrientation
import com.hardysaint.webclaw.domain.model.ProviderError
import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.domain.model.ProviderInfo
import com.hardysaint.webclaw.domain.model.ProviderResult
import com.hardysaint.webclaw.domain.model.SearchFilters
import com.hardysaint.webclaw.domain.model.SortOption
import com.hardysaint.webclaw.domain.provider.MediaProvider
import com.hardysaint.webclaw.domain.provider.ProviderRegistry
import com.hardysaint.webclaw.domain.repository.MediaDiscoveryRepository
import com.hardysaint.webclaw.domain.repository.PreferencesRepository
import com.hardysaint.webclaw.domain.usecase.DeduplicateMediaUseCase
import com.hardysaint.webclaw.domain.usecase.InterleavePagesUseCase
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeout
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaDiscoveryRepositoryImpl @Inject constructor(
    private val registry: ProviderRegistry,
    private val preferencesRepository: PreferencesRepository,
    private val sessionStore: MediaSessionStore,
    private val savedMediaDao: SavedMediaDao,
    private val historyDao: HistoryDao,
    private val deduplicateUseCase: DeduplicateMediaUseCase,
    private val interleaveUseCase: InterleavePagesUseCase
) : MediaDiscoveryRepository {

    override suspend fun discover(
        filters: SearchFilters,
        cursors: Map<ProviderId, String?>,
        pageSizePerProvider: Int
    ): AggregatedMediaPage = executeAcrossProviders(
        filters = filters,
        cursors = cursors,
        isInitialPage = cursors.isEmpty()
    ) { provider, cursor ->
        provider.discover(filters = filters, cursor = cursor, pageSize = pageSizePerProvider)
    }

    override suspend fun search(
        query: String,
        filters: SearchFilters,
        cursors: Map<ProviderId, String?>,
        pageSizePerProvider: Int
    ): AggregatedMediaPage {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) {
            return discover(filters, cursors, pageSizePerProvider)
        }
        return executeAcrossProviders(
            filters = filters,
            cursors = cursors,
            isInitialPage = cursors.isEmpty()
        ) { provider, cursor ->
            provider.search(query = cleanQuery, filters = filters, cursor = cursor, pageSize = pageSizePerProvider)
        }
    }

    private suspend fun executeAcrossProviders(
        filters: SearchFilters,
        cursors: Map<ProviderId, String?>,
        isInitialPage: Boolean,
        call: suspend (MediaProvider, String?) -> ProviderResult<com.hardysaint.webclaw.domain.model.MediaPage>
    ): AggregatedMediaPage {
        val prefs = preferencesRepository.preferences.first()
        val configuredProviders = registry.activeProviders(prefs.enabledProviders, filters.providers)
        val skippedKeyProviders = registry.missingKeyProviders(prefs.enabledProviders, filters.providers)

        val candidates = configuredProviders.filter { provider ->
            val supportsType = filters.mediaType == null || filters.mediaType in provider.info.supportedMediaTypes
            val hasCursorForNextPage = isInitialPage || !cursors[provider.id].isNullOrBlank()
            supportsType && hasCursorForNextPage
        }

        if (candidates.isEmpty()) {
            return AggregatedMediaPage(
                items = emptyList(),
                nextCursors = emptyMap(),
                providerErrors = emptyList(),
                activeProviders = configuredProviders.map { it.id },
                skippedKeyProviders = skippedKeyProviders
            )
        }

        val outcomes = supervisorScope {
            candidates.map { provider ->
                async {
                    val cursor = cursors[provider.id]
                    val result = try {
                        withTimeout(PROVIDER_TIMEOUT_MS) {
                            call(provider, cursor)
                        }
                    } catch (e: Exception) {
                        ProviderResult.Failure(
                            if (e is kotlinx.coroutines.TimeoutCancellationException) {
                                ProviderError.Timeout(provider.id)
                            } else {
                                ProviderError.Network(provider.id, e.message)
                            }
                        )
                    }
                    provider.id to result
                }
            }.awaitAll()
        }

        val perProviderLists = mutableListOf<List<MediaItem>>()
        val nextCursors = LinkedHashMap<ProviderId, String?>()
        val errors = mutableListOf<ProviderError>()

        for ((providerId, outcome) in outcomes) {
            when (outcome) {
                is ProviderResult.Success -> {
                    val filtered = applyClientSideFilters(outcome.data.items, filters)
                    perProviderLists.add(filtered)
                    nextCursors[providerId] = outcome.data.nextCursor
                }
                is ProviderResult.Failure -> {
                    errors.add(outcome.error)
                    // Keep cursor nil on error for initial page, preserve previous on load-more retry
                    if (!isInitialPage) {
                        nextCursors[providerId] = cursors[providerId]
                    }
                }
            }
        }

        val interleaved = interleaveUseCase(
            lists = perProviderLists,
            preferredTypes = if (filters.mediaType == null) prefs.preferredMediaTypes else emptySet(),
            shuffle = filters.sortOption == SortOption.RANDOM
        )
        val deduplicated = deduplicateUseCase(interleaved)
        sessionStore.putAll(deduplicated)

        return AggregatedMediaPage(
            items = deduplicated,
            nextCursors = nextCursors,
            providerErrors = errors,
            activeProviders = candidates.map { it.id },
            skippedKeyProviders = skippedKeyProviders
        )
    }

    private fun applyClientSideFilters(items: List<MediaItem>, filters: SearchFilters): List<MediaItem> {
        return items.filter { item ->
            val matchesOrientation = if (filters.orientation == MediaOrientation.ANY) {
                true
            } else {
                val detected = MediaClassifier.orientationOf(item.width, item.height)
                detected == MediaOrientation.ANY || detected == filters.orientation
            }
            val matchesResolution = MediaClassifier.matchesResolution(item.width, item.height, filters.resolution)
            val matchesRatio = MediaClassifier.matchesAspectRatio(item.width, item.height, filters.aspectRatio)
            matchesOrientation && matchesResolution && matchesRatio
        }
    }

    override suspend fun getMediaDetails(mediaId: String): MediaItem? {
        val local = sessionStore.get(mediaId)
            ?: savedMediaDao.getById(mediaId)?.toDomain()
            ?: historyDao.getViewById(mediaId)?.toMediaItem()

        if (local != null && local.detailsResolved) {
            return local
        }

        val providerPrefix = mediaId.substringBefore(':', "")
        val externalId = mediaId.substringAfter(':', "")
        val providerId = local?.providerId ?: ProviderId.fromId(providerPrefix) ?: return local
        val resolvedExternalId = local?.externalId ?: externalId.ifBlank { return local }
        val provider = registry.getProvider(providerId) ?: return local

        if (!provider.isConfigured()) return local

        val fetched = try {
            withTimeout(DETAILS_TIMEOUT_MS) {
                provider.getMediaDetails(resolvedExternalId, local)
            }
        } catch (_: Exception) {
            return local
        }

        return when (fetched) {
            is ProviderResult.Success -> {
                val resolved = fetched.data
                sessionStore.put(resolved)
                // Persist enriched metadata (e.g. resolved video streamUrl, dimensions, duration)
                // back into saved_media if the user already bookmarked or collected this item.
                runCatching {
                    val saved = savedMediaDao.getById(resolved.id)
                    if (saved != null) {
                        savedMediaDao.upsert(
                            SavedMediaEntity.fromDomain(
                                item = resolved,
                                isBookmarked = saved.isBookmarked,
                                isFavorite = saved.isFavorite,
                                savedAt = saved.savedAt,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                }
                resolved
            }
            is ProviderResult.Failure -> local
        }
    }

    override suspend fun testProviderConnection(providerId: ProviderId): ProviderResult<Int> {
        val provider = registry.getProvider(providerId)
            ?: return ProviderResult.Failure(ProviderError.Network(providerId, "Provider not registered."))
        if (!provider.isConfigured()) {
            return ProviderResult.Failure(ProviderError.MissingApiKey(providerId))
        }
        return try {
            withTimeout(PROVIDER_TIMEOUT_MS) {
                when (val result = provider.discover(SearchFilters(), cursor = null, pageSize = 5)) {
                    is ProviderResult.Success -> ProviderResult.Success(result.data.items.size)
                    is ProviderResult.Failure -> result
                }
            }
        } catch (e: Exception) {
            ProviderResult.Failure(
                if (e is kotlinx.coroutines.TimeoutCancellationException) {
                    ProviderError.Timeout(providerId)
                } else {
                    ProviderError.Network(providerId, e.message)
                }
            )
        }
    }

    override fun getCachedMedia(mediaId: String): MediaItem? = sessionStore.get(mediaId)

    override fun cacheMediaList(items: List<MediaItem>, setAsActiveQueue: Boolean) {
        sessionStore.putAll(items, setAsActiveQueue)
    }

    override fun getActiveQueue(): List<MediaItem> = sessionStore.getQueue()

    override fun observeProviderInfos(): Flow<List<ProviderInfo>> =
        preferencesRepository.preferences.map { prefs ->
            registry.getProviderInfos(prefs.enabledProviders)
        }

    companion object {
        private const val PROVIDER_TIMEOUT_MS = 15_000L
        private const val DETAILS_TIMEOUT_MS = 18_000L
    }
}
