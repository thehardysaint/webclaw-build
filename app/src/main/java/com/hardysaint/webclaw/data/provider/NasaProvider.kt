package com.hardysaint.webclaw.data.provider

import com.hardysaint.webclaw.data.mapper.NasaMapper
import com.hardysaint.webclaw.data.network.ProviderErrorMapper
import com.hardysaint.webclaw.data.network.api.NasaApi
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

class NasaProvider @Inject constructor(
    private val api: NasaApi
) : MediaProvider {

    override val id: ProviderId = ProviderId.NASA

    override val info: ProviderInfo = ProviderInfo(
        id = id,
        description = "Official NASA Image and Video Library featuring space photography, mission videos, and visualizations.",
        supportedMediaTypes = setOf(
            MediaType.IMAGE,
            MediaType.VIDEO,
            MediaType.ANIMATION,
            MediaType.ILLUSTRATION,
            MediaType.WALLPAPER
        ),
        capabilities = setOf(
            ProviderCapability.SEARCH,
            ProviderCapability.POPULAR,
            ProviderCapability.RECENT,
            ProviderCapability.DETAILS,
            ProviderCapability.DIRECT_DOWNLOAD,
            ProviderCapability.IN_APP_VIDEO_PLAYBACK
        ),
        status = ProviderStatus.AVAILABLE,
        licenseSummary = "NASA Media Usage Guidelines (generally public domain)"
    )

    override fun isConfigured(): Boolean = true

    override suspend fun search(
        query: String,
        filters: SearchFilters,
        cursor: String?,
        pageSize: Int
    ): ProviderResult<MediaPage> {
        if (filters.mediaType == MediaType.GIF || filters.mediaType == MediaType.OTHER) {
            return ProviderResult.Success(MediaPage(id, emptyList(), nextCursor = null))
        }
        return runCatching {
            val page = cursor?.toIntOrNull()?.coerceAtLeast(1) ?: 1
            val apiMediaType = when (filters.mediaType) {
                MediaType.VIDEO, MediaType.ANIMATION -> "video"
                MediaType.IMAGE, MediaType.ILLUSTRATION, MediaType.WALLPAPER -> "image"
                else -> "image,video"
            }
            val effectiveQuery = when (filters.mediaType) {
                MediaType.ANIMATION -> "$query animation".trim()
                MediaType.ILLUSTRATION -> "$query illustration".trim()
                else -> query.trim()
            }
            val (yearStart, yearEnd) = dateRange(filters.dateFilter)
            val response = api.search(
                query = effectiveQuery,
                mediaType = apiMediaType,
                page = page,
                pageSize = pageSize.coerceIn(1, 50),
                yearStart = yearStart,
                yearEnd = yearEnd
            )
            val collection = response.collection
            val items = collection?.items.orEmpty().mapNotNull(NasaMapper::mapItem)
            val hasNext = collection?.links.orEmpty().any { it.rel == "next" }
            MediaPage(
                providerId = id,
                items = items,
                nextCursor = if (hasNext) (page + 1).toString() else null,
                totalCount = collection?.metadata?.totalHits
            )
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )
    }

    override suspend fun discover(
        filters: SearchFilters,
        cursor: String?,
        pageSize: Int
    ): ProviderResult<MediaPage> {
        val topic = when {
            filters.mediaType == MediaType.VIDEO -> "earth orbit launch"
            filters.mediaType == MediaType.ANIMATION -> "visualization orbit"
            filters.sortOption == SortOption.RECENT -> "james webb"
            filters.sortOption == SortOption.RANDOM -> discoverTopics.random()
            else -> "nebula galaxy"
        }
        return search(topic, filters, cursor, pageSize)
    }

    override suspend fun getMediaDetails(externalId: String, existing: MediaItem?): ProviderResult<MediaItem> =
        runCatching {
            val baseItem = existing ?: api.search(nasaId = externalId, pageSize = 1)
                .collection?.items?.firstOrNull()?.let(NasaMapper::mapItem)
                ?: return ProviderResult.Failure(ProviderError.Http(id, 404, "NASA asset not found."))

            val manifest = api.getAssetManifest(externalId)
            val hrefs = manifest.collection?.items.orEmpty().mapNotNull { it.href }
            NasaMapper.enrichWithAssetUrls(baseItem, hrefs)
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )

    private fun dateRange(filter: DateFilter): Pair<String?, String?> = when (filter) {
        DateFilter.ANY -> null to null
        DateFilter.SINCE_2025 -> "2025" to null
        DateFilter.SINCE_2020 -> "2020" to null
        DateFilter.SINCE_2010 -> "2010" to null
        DateFilter.HISTORICAL -> null to "1980"
    }

    private companion object {
        val discoverTopics = listOf(
            "nebula", "saturn rings", "apollo moon", "aurora iss", "mars rover", "james webb"
        )
    }
}
