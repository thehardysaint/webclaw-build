package com.hardysaint.webclaw.data.provider

import com.hardysaint.webclaw.data.mapper.InternetArchiveMapper
import com.hardysaint.webclaw.data.network.ProviderErrorMapper
import com.hardysaint.webclaw.data.network.api.InternetArchiveApi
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

class InternetArchiveProvider @Inject constructor(
    private val api: InternetArchiveApi
) : MediaProvider {

    override val id: ProviderId = ProviderId.INTERNET_ARCHIVE

    override val info: ProviderInfo = ProviderInfo(
        id = id,
        description = "Non-profit digital library of historical films, animations, artwork, posters, and archived photography.",
        supportedMediaTypes = setOf(
            MediaType.IMAGE,
            MediaType.VIDEO,
            MediaType.GIF,
            MediaType.ANIMATION,
            MediaType.ILLUSTRATION,
            MediaType.OTHER
        ),
        capabilities = setOf(
            ProviderCapability.SEARCH,
            ProviderCapability.TRENDING,
            ProviderCapability.POPULAR,
            ProviderCapability.RECENT,
            ProviderCapability.DETAILS,
            ProviderCapability.DIRECT_DOWNLOAD,
            ProviderCapability.IN_APP_VIDEO_PLAYBACK
        ),
        status = ProviderStatus.AVAILABLE,
        licenseSummary = "Public Domain, Creative Commons, & item-specific archive rights"
    )

    override fun isConfigured(): Boolean = true

    override suspend fun search(
        query: String,
        filters: SearchFilters,
        cursor: String?,
        pageSize: Int
    ): ProviderResult<MediaPage> = runCatching {
        val page = cursor?.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val rows = pageSize.coerceIn(1, 50)
        val luceneQuery = buildLuceneQuery(query, filters)
        val sort = when (filters.sortOption) {
            SortOption.POPULAR -> "downloads desc"
            SortOption.TRENDING -> "week desc"
            SortOption.RECENT -> "publicdate desc"
            SortOption.RANDOM -> "random"
            SortOption.RELEVANCE -> null
        }

        val response = api.search(
            query = luceneQuery,
            sort = sort,
            rows = rows,
            page = page
        )
        val body = response.response
        val items = body?.docs.orEmpty().mapNotNull(InternetArchiveMapper::mapDoc)
        val total = body?.numFound ?: 0
        val hasMore = (page * rows) < total && items.isNotEmpty()
        MediaPage(
            providerId = id,
            items = items,
            nextCursor = if (hasMore) (page + 1).toString() else null,
            totalCount = total
        )
    }.fold(
        onSuccess = { ProviderResult.Success(it) },
        onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
    )

    override suspend fun discover(
        filters: SearchFilters,
        cursor: String?,
        pageSize: Int
    ): ProviderResult<MediaPage> {
        val adjusted = if (filters.sortOption == SortOption.RELEVANCE) {
            filters.copy(sortOption = SortOption.POPULAR)
        } else {
            filters
        }
        val query = when (filters.mediaType) {
            MediaType.VIDEO -> "collection:(classic_tv OR feature_films OR prelinger OR nasa)"
            MediaType.ANIMATION -> "subject:(animation OR cartoon)"
            MediaType.GIF -> "format:\"Animated GIF\""
            MediaType.ILLUSTRATION -> "collection:(metropolitanmuseumofart-gallery OR bpl_arts)"
            MediaType.WALLPAPER -> "landscape photograph"
            else -> "collection:(nasa OR metropolitanmuseumofart-gallery OR prelinger)"
        }
        return search(query, adjusted, cursor, pageSize)
    }

    override suspend fun getMediaDetails(externalId: String, existing: MediaItem?): ProviderResult<MediaItem> =
        runCatching {
            val response = api.getMetadata(externalId)
            InternetArchiveMapper.enrichWithMetadata(existing, externalId, response)
                ?: return ProviderResult.Failure(ProviderError.Http(id, 404, "Archive item not found."))
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )

    private fun buildLuceneQuery(rawQuery: String, filters: SearchFilters): String {
        val sanitized = rawQuery.trim()
            .replace(Regex("[\\[\\]{}^~\\\\]"), " ")
            .trim()

        val mediaClause = when (filters.mediaType) {
            MediaType.VIDEO -> "mediatype:movies"
            MediaType.ANIMATION -> "mediatype:movies AND (animation OR cartoon)"
            MediaType.GIF -> "(mediatype:image OR mediatype:movies) AND format:\"Animated GIF\""
            MediaType.IMAGE, MediaType.ILLUSTRATION, MediaType.WALLPAPER -> "mediatype:image"
            MediaType.OTHER, null -> "mediatype:(image OR movies)"
        }

        val dateClause = when (filters.dateFilter) {
            DateFilter.ANY -> null
            DateFilter.SINCE_2025 -> "year:[2025 TO 2030]"
            DateFilter.SINCE_2020 -> "year:[2020 TO 2030]"
            DateFilter.SINCE_2010 -> "year:[2010 TO 2030]"
            DateFilter.HISTORICAL -> "year:[1800 TO 1980]"
        }

        val isRawFieldQuery = sanitized.startsWith("collection:") ||
            sanitized.startsWith("subject:") ||
            sanitized.startsWith("format:")

        val parts = buildList {
            if (sanitized.isNotBlank()) {
                add(if (isRawFieldQuery) sanitized else "($sanitized)")
            }
            add(mediaClause)
            if (dateClause != null) add(dateClause)
            add("-collection:fav-*")
        }
        return parts.joinToString(" AND ")
    }
}
