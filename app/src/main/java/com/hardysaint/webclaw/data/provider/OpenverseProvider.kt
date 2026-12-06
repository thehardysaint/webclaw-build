package com.hardysaint.webclaw.data.provider

import com.hardysaint.webclaw.data.mapper.OpenverseMapper
import com.hardysaint.webclaw.data.network.ProviderErrorMapper
import com.hardysaint.webclaw.data.network.api.OpenverseApi
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaOrientation
import com.hardysaint.webclaw.domain.model.MediaPage
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.ProviderCapability
import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.domain.model.ProviderInfo
import com.hardysaint.webclaw.domain.model.ProviderResult
import com.hardysaint.webclaw.domain.model.ProviderStatus
import com.hardysaint.webclaw.domain.model.ResolutionFilter
import com.hardysaint.webclaw.domain.model.SearchFilters
import com.hardysaint.webclaw.domain.model.SortOption
import com.hardysaint.webclaw.domain.provider.MediaProvider
import javax.inject.Inject

class OpenverseProvider @Inject constructor(
    private val api: OpenverseApi
) : MediaProvider {

    override val id: ProviderId = ProviderId.OPENVERSE

    override val info: ProviderInfo = ProviderInfo(
        id = id,
        description = "Openly licensed image catalog aggregating museums, Flickr, StockSnap, Rawpixel, and public domain art.",
        supportedMediaTypes = setOf(
            MediaType.IMAGE,
            MediaType.GIF,
            MediaType.ILLUSTRATION,
            MediaType.WALLPAPER
        ),
        capabilities = setOf(
            ProviderCapability.SEARCH,
            ProviderCapability.DETAILS,
            ProviderCapability.DIRECT_DOWNLOAD
        ),
        status = ProviderStatus.AVAILABLE,
        licenseSummary = "Creative Commons & Public Domain (anonymous rate-limited access)"
    )

    override fun isConfigured(): Boolean = true

    override suspend fun search(
        query: String,
        filters: SearchFilters,
        cursor: String?,
        pageSize: Int
    ): ProviderResult<MediaPage> {
        if (filters.mediaType == MediaType.VIDEO || filters.mediaType == MediaType.ANIMATION || filters.mediaType == MediaType.OTHER) {
            return ProviderResult.Success(MediaPage(id, emptyList(), nextCursor = null))
        }
        return runCatching {
            val page = cursor?.toIntOrNull()?.coerceAtLeast(1) ?: 1
            val aspectRatio = when (filters.orientation) {
                MediaOrientation.LANDSCAPE -> "wide"
                MediaOrientation.PORTRAIT -> "tall"
                MediaOrientation.SQUARE -> "square"
                MediaOrientation.ANY -> null
            }
            val size = when (filters.resolution) {
                ResolutionFilter.ANY -> null
                ResolutionFilter.HD -> "medium"
                ResolutionFilter.FULL_HD, ResolutionFilter.ULTRA_HD -> "large"
            }
            val category = when (filters.mediaType) {
                MediaType.ILLUSTRATION -> "illustration,digitized_artwork"
                MediaType.IMAGE, MediaType.WALLPAPER -> "photograph"
                else -> null
            }
            val extension = if (filters.mediaType == MediaType.GIF) "gif" else null

            val response = api.searchImages(
                query = query.trim(),
                page = page,
                pageSize = pageSize.coerceIn(1, 20),
                aspectRatio = aspectRatio,
                size = size,
                category = category,
                extension = extension
            )
            val items = response.results.mapNotNull { OpenverseMapper.mapImage(it) }
            val pageCount = response.pageCount ?: 1
            // Anonymous Openverse requests are capped around page 10
            val nextPage = if (page < pageCount && page < 10 && items.isNotEmpty()) {
                (page + 1).toString()
            } else {
                null
            }
            MediaPage(
                providerId = id,
                items = items,
                nextCursor = nextPage,
                totalCount = response.resultCount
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
        val topic = when (filters.mediaType) {
            MediaType.ILLUSTRATION -> "botanical illustration art"
            MediaType.WALLPAPER -> "mountain landscape sunset"
            MediaType.GIF -> "animation abstract"
            else -> if (filters.sortOption == SortOption.RANDOM) discoverTopics.random() else "architecture nature"
        }
        return search(topic, filters, cursor, pageSize)
    }

    override suspend fun getMediaDetails(externalId: String, existing: MediaItem?): ProviderResult<MediaItem> =
        runCatching {
            val dto = api.getImageDetail(externalId)
            OpenverseMapper.mapImage(dto, detailsResolved = true)
                ?: throw IllegalStateException("Empty Openverse detail payload")
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )

    private companion object {
        val discoverTopics = listOf(
            "minimal architecture", "aurora landscape", "macro ocean", "vintage poster", "forest fog"
        )
    }
}
