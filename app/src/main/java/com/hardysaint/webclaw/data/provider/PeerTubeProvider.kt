package com.hardysaint.webclaw.data.provider

import com.hardysaint.webclaw.data.mapper.PeerTubeMapper
import com.hardysaint.webclaw.data.network.ProviderErrorMapper
import com.hardysaint.webclaw.data.network.api.PeerTubeApi
import com.hardysaint.webclaw.domain.model.DateFilter
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaPage
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.ProviderCapability
import com.hardysaint.webclaw.domain.model.ProviderError
import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.domain.model.ProviderInfo
import com.hardysaint.webclaw.domain.model.ProviderResult
import com.hardysaint.webclaw.domain.model.ProviderStatus
import com.hardysaint.webclaw.domain.model.SearchFilters
import com.hardysaint.webclaw.domain.model.SortOption
import com.hardysaint.webclaw.domain.provider.MediaProvider
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

@Singleton
class PeerTubeProvider @Inject constructor(
    private val api: PeerTubeApi
) : MediaProvider {

    override val id: ProviderId = ProviderId.PEERTUBE

    override val info: ProviderInfo = ProviderInfo(
        id = id,
        description = "Federated open-source video search across independent PeerTube instances via SepiaSearch.",
        supportedMediaTypes = setOf(MediaType.VIDEO),
        capabilities = setOf(
            ProviderCapability.SEARCH,
            ProviderCapability.POPULAR,
            ProviderCapability.RECENT,
            ProviderCapability.TRENDING
        ),
        status = ProviderStatus.AVAILABLE,
        licenseSummary = "Creator & Creative Commons licenses per instance",
        playbackNote = "Opens directly on the video's hosting PeerTube instance with no registration.",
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
        val query = if (filters.sortOption == SortOption.RANDOM) {
            discoverTopics[Random.nextInt(discoverTopics.size)]
        } else {
            null
        }
        val start = cursor?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val sort = when (filters.sortOption) {
            SortOption.RECENT -> "-publishedAt"
            SortOption.TRENDING -> "-likes"
            SortOption.POPULAR -> "-views"
            else -> "-views"
        }
        return executeQuery(query, start, pageSize, sort, filters.dateFilter)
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
        val start = cursor?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val sort = when (filters.sortOption) {
            SortOption.RECENT -> "-publishedAt"
            SortOption.POPULAR -> "-views"
            SortOption.TRENDING -> "-likes"
            else -> "-match"
        }
        return executeQuery(query.trim().ifBlank { null }, start, pageSize, sort, filters.dateFilter)
    }

    private suspend fun executeQuery(
        query: String?,
        start: Int,
        pageSize: Int,
        sort: String,
        dateFilter: DateFilter
    ): ProviderResult<MediaPage> {
        val startDate = when (dateFilter) {
            DateFilter.SINCE_2025 -> "2025-01-01T00:00:00Z"
            DateFilter.SINCE_2020 -> "2020-01-01T00:00:00Z"
            DateFilter.SINCE_2010 -> "2010-01-01T00:00:00Z"
            else -> null
        }
        val count = pageSize.coerceIn(1, 25)
        return runCatching {
            val response = api.searchVideos(
                search = query,
                start = start,
                count = count,
                sort = sort,
                nsfw = "false",
                startDate = startDate
            )
            val items = response.data.mapNotNull(PeerTubeMapper::mapVideo)
            val nextStart = start + response.data.size
            val total = response.total
            val hasMore = response.data.size >= count && (total == null || nextStart < total) && nextStart < 400
            MediaPage(
                providerId = id,
                items = items,
                nextCursor = if (hasMore) nextStart.toString() else null,
                totalCount = total
            )
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )
    }

    override suspend fun getMediaDetails(externalId: String, existing: MediaItem?): ProviderResult<MediaItem> =
        existing?.let { ProviderResult.Success(it) }
            ?: ProviderResult.Failure(ProviderError.Network(id, "Video metadata is already complete on origin host."))

    companion object {
        private val discoverTopics = listOf(
            "blender", "nature", "music", "science", "space", "linux", "documentary", "animation"
        )
    }
}
