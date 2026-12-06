package com.hardysaint.webclaw.data.provider

import com.hardysaint.webclaw.data.mapper.DailymotionMapper
import com.hardysaint.webclaw.data.network.ProviderErrorMapper
import com.hardysaint.webclaw.data.network.api.DailymotionApi
import com.hardysaint.webclaw.domain.model.DateFilter
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaPage
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.ProviderCapability
import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.domain.model.ProviderInfo
import com.hardysaint.webclaw.domain.model.ProviderResult
import com.hardysaint.webclaw.domain.model.ProviderStatus
import com.hardysaint.webclaw.domain.model.SearchFilters
import com.hardysaint.webclaw.domain.model.SortOption
import com.hardysaint.webclaw.domain.provider.MediaProvider
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DailymotionProvider @Inject constructor(
    private val api: DailymotionApi
) : MediaProvider {

    override val id: ProviderId = ProviderId.DAILYMOTION

    override val info: ProviderInfo = ProviderInfo(
        id = id,
        description = "Global video discovery via Dailymotion's official keyless public Data API.",
        supportedMediaTypes = setOf(MediaType.VIDEO),
        capabilities = setOf(
            ProviderCapability.SEARCH,
            ProviderCapability.TRENDING,
            ProviderCapability.POPULAR,
            ProviderCapability.RECENT,
            ProviderCapability.DETAILS
        ),
        status = ProviderStatus.AVAILABLE,
        licenseSummary = "Dailymotion Terms of Use",
        playbackNote = "Opens in the official Dailymotion app or browser (no sign-in required).",
        authModeBadge = "No login required"
    )

    override fun isConfigured(): Boolean = true

    override suspend fun discover(
        filters: SearchFilters,
        cursor: String?,
        pageSize: Int
    ): ProviderResult<MediaPage> {
        if (filters.mediaType != null && filters.mediaType != MediaType.VIDEO) {
            return ProviderResult.Success(MediaPage(id, emptyList()))
        }
        val page = cursor?.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val sort = when (filters.sortOption) {
            SortOption.RECENT -> "recent"
            SortOption.POPULAR -> "visited-week"
            SortOption.RANDOM -> "random"
            else -> "trending"
        }
        return executeQuery(search = null, sort = sort, page = page, pageSize = pageSize, dateFilter = filters.dateFilter)
    }

    override suspend fun search(
        query: String,
        filters: SearchFilters,
        cursor: String?,
        pageSize: Int
    ): ProviderResult<MediaPage> {
        if (filters.mediaType != null && filters.mediaType != MediaType.VIDEO) {
            return ProviderResult.Success(MediaPage(id, emptyList()))
        }
        val page = cursor?.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val sort = when (filters.sortOption) {
            SortOption.RECENT -> "recent"
            SortOption.POPULAR -> "visited"
            SortOption.TRENDING -> "trending"
            else -> "relevance"
        }
        return executeQuery(
            search = query.trim().ifBlank { null },
            sort = sort,
            page = page,
            pageSize = pageSize,
            dateFilter = filters.dateFilter
        )
    }

    private suspend fun executeQuery(
        search: String?,
        sort: String,
        page: Int,
        pageSize: Int,
        dateFilter: DateFilter
    ): ProviderResult<MediaPage> {
        val createdAfter = when (dateFilter) {
            DateFilter.SINCE_2025 -> 1_735_689_600L // 2025-01-01T00:00:00Z
            DateFilter.SINCE_2020 -> 1_577_836_800L // 2020-01-01T00:00:00Z
            DateFilter.SINCE_2010 -> 1_262_304_000L // 2010-01-01T00:00:00Z
            else -> null
        }
        val limit = pageSize.coerceIn(1, 25)
        return runCatching {
            val resp = api.listVideos(
                search = search,
                sort = sort,
                limit = limit,
                page = page,
                createdAfter = createdAfter
            )
            val items = resp.list.mapNotNull(DailymotionMapper::mapVideo)
            val nextPage = if (resp.hasMore && page < 25) (page + 1).toString() else null
            MediaPage(
                providerId = id,
                items = items,
                nextCursor = nextPage,
                totalCount = resp.total
            )
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )
    }

    override suspend fun getMediaDetails(externalId: String, existing: MediaItem?): ProviderResult<MediaItem> {
        if (existing != null && existing.detailsResolved) return ProviderResult.Success(existing)
        return runCatching {
            val dto = api.getVideo(externalId)
            DailymotionMapper.mapVideo(dto) ?: existing ?: throw IllegalStateException("Video not found")
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )
    }
}
