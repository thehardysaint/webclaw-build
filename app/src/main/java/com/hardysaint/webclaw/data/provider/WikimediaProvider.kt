package com.hardysaint.webclaw.data.provider

import com.hardysaint.webclaw.data.mapper.WikimediaMapper
import com.hardysaint.webclaw.data.network.ProviderErrorMapper
import com.hardysaint.webclaw.data.network.api.WikimediaApi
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
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import javax.inject.Inject

class WikimediaProvider @Inject constructor(
    private val api: WikimediaApi
) : com.hardysaint.webclaw.domain.provider.MediaProvider {

    override val id: ProviderId = ProviderId.WIKIMEDIA

    override val info: ProviderInfo = ProviderInfo(
        id = id,
        description = "Openly licensed photographs, historical media, SVG illustrations, GIFs, and videos.",
        supportedMediaTypes = setOf(
            MediaType.IMAGE,
            MediaType.VIDEO,
            MediaType.GIF,
            MediaType.ANIMATION,
            MediaType.ILLUSTRATION,
            MediaType.WALLPAPER,
            MediaType.OTHER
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
        licenseSummary = "Creative Commons & Public Domain (item-specific)"
    )

    override fun isConfigured(): Boolean = true

    override suspend fun search(
        query: String,
        filters: SearchFilters,
        cursor: String?,
        pageSize: Int
    ): ProviderResult<MediaPage> = runCatching {
        val composedQuery = buildSearchQuery(query, filters.mediaType)
        val offset = cursor?.toIntOrNull()
        val sort = when (filters.sortOption) {
            SortOption.RECENT -> "create_timestamp_desc"
            SortOption.RANDOM -> "random"
            else -> "relevance"
        }
        val response = api.searchFiles(
            search = composedQuery,
            limit = pageSize.coerceIn(1, 50),
            offset = offset,
            sort = sort
        )
        val items = response.query?.pages
            .orEmpty()
            .mapNotNull { WikimediaMapper.mapPage(it) }
        val nextOffset = (response.continueMap?.get("gsroffset") as? JsonPrimitive)?.contentOrNull
        MediaPage(
            providerId = id,
            items = items,
            nextCursor = nextOffset,
            totalCount = response.query?.searchinfo?.totalhits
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
        val category = when (filters.mediaType) {
            MediaType.VIDEO -> "Category:Featured_videos_on_Wikimedia_Commons"
            MediaType.GIF -> return search("animated", filters, cursor, pageSize)
            MediaType.ANIMATION -> return search("animation", filters, cursor, pageSize)
            MediaType.ILLUSTRATION -> "Category:Featured_pictures_of_illustrations"
            MediaType.WALLPAPER -> "Category:Featured_pictures_of_landscapes"
            MediaType.OTHER -> return search("diagram map", filters, cursor, pageSize)
            MediaType.IMAGE, null -> when (filters.sortOption) {
                SortOption.RECENT -> "Category:Quality_images"
                SortOption.RANDOM -> return search("featured nature architecture", filters, cursor, pageSize)
                else -> "Category:Featured_pictures_on_Wikimedia_Commons"
            }
        }
        return runCatching {
            val useTimestamp = filters.sortOption == SortOption.RECENT
            val response = api.getCategoryFiles(
                categoryTitle = category,
                limit = pageSize.coerceIn(1, 50),
                continueToken = cursor,
                sort = if (useTimestamp) "timestamp" else "sortkey",
                dir = if (useTimestamp) "descending" else "ascending"
            )
            val items = response.query?.pages
                .orEmpty()
                .mapNotNull { WikimediaMapper.mapPage(it) }
            val nextToken = (response.continueMap?.get("gcmcontinue") as? JsonPrimitive)?.contentOrNull
            MediaPage(
                providerId = id,
                items = items,
                nextCursor = nextToken
            )
        }.fold(
            onSuccess = { page ->
                if (page.items.isEmpty() && cursor == null) {
                    search(defaultFallbackQuery(filters.mediaType), filters, null, pageSize)
                } else {
                    ProviderResult.Success(page)
                }
            },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )
    }

    override suspend fun getMediaDetails(externalId: String, existing: MediaItem?): ProviderResult<MediaItem> =
        runCatching {
            val normalizedTitle = if (externalId.startsWith("File:", ignoreCase = true)) {
                externalId
            } else {
                "File:$externalId"
            }
            val response = api.getFileDetails(titles = normalizedTitle)
            val page = response.query?.pages?.firstOrNull()
                ?: return ProviderResult.Failure(ProviderError.Http(id, 404, "File not found on Wikimedia Commons."))
            val mapped = WikimediaMapper.mapPage(page, detailsResolved = true)
                ?: return ProviderResult.Failure(ProviderError.Parsing(id, "Unsupported or empty Wikimedia file."))
            mapped
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )

    private fun buildSearchQuery(rawQuery: String, mediaType: MediaType?): String {
        val base = rawQuery.trim()
        val qualifier = when (mediaType) {
            MediaType.IMAGE -> "filetype:bitmap"
            MediaType.VIDEO -> "filetype:video"
            MediaType.GIF -> "filemime:image/gif"
            MediaType.ANIMATION -> "filetype:video OR filemime:image/gif"
            MediaType.ILLUSTRATION -> "filetype:drawing OR illustration"
            MediaType.WALLPAPER -> "filetype:bitmap landscape OR panorama"
            MediaType.OTHER -> "filetype:office OR filetype:drawing"
            null -> ""
        }
        return if (qualifier.isBlank()) base else "$base $qualifier".trim()
    }

    private fun defaultFallbackQuery(mediaType: MediaType?): String = when (mediaType) {
        MediaType.VIDEO -> "earth time lapse"
        MediaType.ILLUSTRATION -> "botanical illustration"
        MediaType.WALLPAPER -> "mountain landscape panorama"
        else -> "featured photography"
    }
}
