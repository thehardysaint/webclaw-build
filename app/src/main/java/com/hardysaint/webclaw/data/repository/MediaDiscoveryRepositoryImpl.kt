package com.hardysaint.webclaw.data.repository

import com.hardysaint.webclaw.core.util.MediaClassifier
import com.hardysaint.webclaw.data.database.dao.HistoryDao
import com.hardysaint.webclaw.data.database.dao.SavedMediaDao
import com.hardysaint.webclaw.data.database.entity.SavedMediaEntity
import com.hardysaint.webclaw.data.network.RuntimeCredentialsHolder
import com.hardysaint.webclaw.domain.model.AggregatedMediaPage
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaOrientation
import com.hardysaint.webclaw.domain.model.MediaPage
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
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
    private val interleaveUseCase: InterleavePagesUseCase,
    private val credentialsHolder: RuntimeCredentialsHolder = RuntimeCredentialsHolder()
) : MediaDiscoveryRepository {

    override suspend fun discover(
        filters: SearchFilters,
        cursors: Map<ProviderId, String?>,
        pageSizePerProvider: Int
    ): AggregatedMediaPage = executeAcrossProviders(
        filters = filters,
        cursors = cursors,
        isInitialPage = cursors.isEmpty(),
        requestedPageSize = pageSizePerProvider
    ) { provider, cursor, adaptivePageSize ->
        provider.discover(filters = filters, cursor = cursor, pageSize = adaptivePageSize)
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
            isInitialPage = cursors.isEmpty(),
            requestedPageSize = pageSizePerProvider
        ) { provider, cursor, adaptivePageSize ->
            provider.search(query = cleanQuery, filters = filters, cursor = cursor, pageSize = adaptivePageSize)
        }
    }

    private suspend fun executeAcrossProviders(
        filters: SearchFilters,
        cursors: Map<ProviderId, String?>,
        isInitialPage: Boolean,
        requestedPageSize: Int,
        call: suspend (MediaProvider, String?, Int) -> ProviderResult<MediaPage>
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

        // Keep per-page item counts lean when many providers run simultaneously so JSON parsing,
        // deduplication, and staggered grid layout stay responsive with minimal memory spikes.
        val adaptivePageSize = when {
            candidates.size >= 9 -> requestedPageSize.coerceAtMost(8)
            candidates.size >= 6 -> requestedPageSize.coerceAtMost(10)
            else -> requestedPageSize
        }

        val hardTimeoutMs = if (candidates.size >= 4) MULTI_PROVIDER_TIMEOUT_MS else PROVIDER_TIMEOUT_MS
        val outcomes: List<Pair<ProviderId, ProviderResult<MediaPage>>> = if (candidates.size < 4) {
            supervisorScope {
                candidates.map { provider ->
                    async {
                        provider.id to executeSingleProvider(provider, cursors[provider.id], adaptivePageSize, hardTimeoutMs, call)
                    }
                }.awaitAll()
            }
        } else {
            // Straggler cutoff: once >= 3 providers return live items and the fast window passes,
            // wait at most SOFT_GRACE_MS for remaining slow hosts so one stalled API never freezes the feed.
            supervisorScope {
                val resultsChannel = Channel<Pair<ProviderId, ProviderResult<MediaPage>>>(candidates.size)
                val jobs = candidates.map { provider ->
                    launch {
                        val res = executeSingleProvider(provider, cursors[provider.id], adaptivePageSize, hardTimeoutMs, call)
                        resultsChannel.trySend(provider.id to res)
                    }
                }
                val collected = LinkedHashMap<ProviderId, ProviderResult<MediaPage>>(candidates.size)
                var nonEmptySuccesses = 0
                val startMs = System.currentTimeMillis()
                var softCutoffAtMs: Long? = null

                while (collected.size < candidates.size) {
                    val now = System.currentTimeMillis()
                    val hardRemaining = (hardTimeoutMs + 400L) - (now - startMs)
                    val waitMs = if (softCutoffAtMs != null) {
                        minOf(hardRemaining, softCutoffAtMs - now)
                    } else {
                        hardRemaining
                    }
                    if (waitMs <= 0L) break

                    val next = withTimeoutOrNull(waitMs) { resultsChannel.receive() } ?: break
                    val outcome = next.second
                    collected[next.first] = outcome
                    if (outcome is ProviderResult.Success && outcome.data.items.isNotEmpty()) {
                        nonEmptySuccesses += 1
                    }
                    if (softCutoffAtMs == null && nonEmptySuccesses >= STRAGGLER_MIN_SUCCESS_PROVIDERS) {
                        val elapsed = System.currentTimeMillis() - startMs
                        val grace = if (elapsed >= STRAGGLER_MIN_WAIT_MS) STRAGGLER_GRACE_MS else (STRAGGLER_MIN_WAIT_MS - elapsed) + STRAGGLER_GRACE_MS
                        softCutoffAtMs = System.currentTimeMillis() + grace
                    }
                }
                jobs.forEach { if (it.isActive) it.cancel() }
                resultsChannel.close()
                // Preserve deterministic provider order
                candidates.mapNotNull { provider ->
                    collected[provider.id]?.let { provider.id to it }
                }
            }
        }

        return withContext(Dispatchers.Default) {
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
                        if (!isInitialPage) {
                            nextCursors[providerId] = cursors[providerId]
                        }
                    }
                }
            }

            // Preserve previous cursors for timed-out stragglers on pagination so retry can catch up
            if (!isInitialPage) {
                val responded = outcomes.map { it.first }.toSet()
                for (provider in candidates) {
                    if (provider.id !in responded) {
                        nextCursors[provider.id] = cursors[provider.id]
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

            AggregatedMediaPage(
                items = deduplicated,
                nextCursors = nextCursors,
                providerErrors = errors,
                activeProviders = candidates.map { it.id },
                skippedKeyProviders = skippedKeyProviders
            )
        }
    }

    private suspend fun executeSingleProvider(
        provider: MediaProvider,
        cursor: String?,
        pageSize: Int,
        timeoutMs: Long,
        call: suspend (MediaProvider, String?, Int) -> ProviderResult<MediaPage>
    ): ProviderResult<MediaPage> = try {
        withTimeout(timeoutMs) {
            call(provider, cursor, pageSize)
        }
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException && e !is kotlinx.coroutines.TimeoutCancellationException) {
            throw e
        }
        ProviderResult.Failure(
            if (e is kotlinx.coroutines.TimeoutCancellationException) {
                ProviderError.Timeout(provider.id)
            } else {
                ProviderError.Network(provider.id, e.message)
            }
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
        combine(preferencesRepository.preferences, credentialsHolder.state) { prefs, _ ->
            registry.getProviderInfos(prefs.enabledProviders)
        }

    companion object {
        private const val PROVIDER_TIMEOUT_MS = 12_000L
        private const val MULTI_PROVIDER_TIMEOUT_MS = 8_500L
        private const val STRAGGLER_MIN_SUCCESS_PROVIDERS = 3
        private const val STRAGGLER_MIN_WAIT_MS = 2_400L
        private const val STRAGGLER_GRACE_MS = 1_100L
        private const val DETAILS_TIMEOUT_MS = 15_000L
    }
}
