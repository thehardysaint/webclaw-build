package com.hardysaint.webclaw.data.provider

import com.hardysaint.webclaw.data.mapper.ClevelandArtMapper
import com.hardysaint.webclaw.data.network.ProviderErrorMapper
import com.hardysaint.webclaw.data.network.api.ClevelandArtApi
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
import kotlin.random.Random

@Singleton
class ClevelandArtProvider @Inject constructor(
    private val api: ClevelandArtApi
) : MediaProvider {

    override val id: ProviderId = ProviderId.CLEVELAND_ART

    override val info: ProviderInfo = ProviderInfo(
        id = ProviderId.CLEVELAND_ART,
        description = "Open-access paintings, drawings, prints, photographs, and museum masterworks (CC0 1.0).",
        supportedMediaTypes = setOf(MediaType.IMAGE, MediaType.ILLUSTRATION, MediaType.WALLPAPER),
        capabilities = setOf(
            ProviderCapability.SEARCH,
            ProviderCapability.POPULAR,
            ProviderCapability.DETAILS,
            ProviderCapability.DIRECT_DOWNLOAD
        ),
        status = ProviderStatus.AVAILABLE,
        licenseSummary = "CC0 1.0 Public Domain (no attribution required)"
    )

    override fun isConfigured(): Boolean = true

    override suspend fun discover(
        filters: SearchFilters,
        cursor: String?,
        pageSize: Int
    ): ProviderResult<MediaPage> {
        val defaultQuery = when (filters.mediaType) {
            MediaType.WALLPAPER -> "landscape"
            MediaType.ILLUSTRATION -> null
            else -> when (filters.sortOption) {
                SortOption.RANDOM -> discoverQueries[Random.nextInt(discoverQueries.size)]
                SortOption.TRENDING -> "impressionism"
                SortOption.RECENT -> "photograph"
                else -> "landscape"
            }
        }
        val initialSkip = if (cursor == null && filters.sortOption == SortOption.RANDOM) {
            Random.nextInt(0, 80)
        } else {
            cursor?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        }
        return queryInternal(
            query = defaultQuery,
            filters = filters,
            skip = initialSkip,
            pageSize = pageSize
        )
    }

    override suspend fun search(
        query: String,
        filters: SearchFilters,
        cursor: String?,
        pageSize: Int
    ): ProviderResult<MediaPage> {
        val skip = cursor?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        return queryInternal(
            query = query.trim().ifBlank { null },
            filters = filters,
            skip = skip,
            pageSize = pageSize
        )
    }

    private suspend fun queryInternal(
        query: String?,
        filters: SearchFilters,
        skip: Int,
        pageSize: Int
    ): ProviderResult<MediaPage> {
        return try {
            val typeParam = when (filters.mediaType) {
                MediaType.ILLUSTRATION -> "Painting"
                else -> null
            }
            val limit = pageSize.coerceIn(1, 30)
            val response = api.searchArtworks(
                query = query,
                cc0 = 1,
                hasImage = 1,
                type = typeParam,
                limit = limit,
                skip = skip
            )
            val mapped = response.data.mapNotNull { dto ->
                ClevelandArtMapper.mapArtwork(dto, detailsResolved = true)
            }.let { items ->
                if (filters.mediaType == MediaType.WALLPAPER) {
                    items.filter { (it.width ?: 0) >= (it.height ?: 0) }
                        .map { it.copy(mediaType = MediaType.WALLPAPER) }
                } else {
                    items
                }
            }
            val nextSkip = skip + response.data.size
            val total = response.info?.total
            val hasMore = response.data.size >= limit && (total == null || nextSkip < total) && nextSkip < 600
            ProviderResult.Success(
                MediaPage(
                    providerId = id,
                    items = mapped,
                    nextCursor = if (hasMore) nextSkip.toString() else null,
                    totalCount = total
                )
            )
        } catch (t: Throwable) {
            ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, t))
        }
    }

    override suspend fun getMediaDetails(externalId: String, existing: MediaItem?): ProviderResult<MediaItem> {
        if (existing != null && existing.detailsResolved) {
            return ProviderResult.Success(existing)
        }
        return try {
            val resp = api.getArtwork(externalId)
            val mapped = resp.data?.let { ClevelandArtMapper.mapArtwork(it, detailsResolved = true) }
                ?: existing
                ?: return ProviderResult.Failure(
                    com.hardysaint.webclaw.domain.model.ProviderError.Network(id, "Artwork not found.")
                )
            ProviderResult.Success(mapped)
        } catch (t: Throwable) {
            ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, t))
        }
    }

    companion object {
        private val discoverQueries = listOf(
            "landscape", "botanical", "ocean", "mountain", "portrait",
            "architecture", "night", "garden", "japanese print", "astronomy"
        )
    }
}
