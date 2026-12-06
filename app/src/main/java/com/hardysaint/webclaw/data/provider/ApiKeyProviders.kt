package com.hardysaint.webclaw.data.provider

import com.hardysaint.webclaw.data.mapper.GiphyMapper
import com.hardysaint.webclaw.data.mapper.PixabayMapper
import com.hardysaint.webclaw.data.mapper.UnsplashMapper
import com.hardysaint.webclaw.data.mapper.YouTubeMapper
import com.hardysaint.webclaw.data.network.ProviderApiCredentials
import com.hardysaint.webclaw.data.network.ProviderErrorMapper
import com.hardysaint.webclaw.data.network.api.GiphyApi
import com.hardysaint.webclaw.data.network.api.PixabayApi
import com.hardysaint.webclaw.data.network.api.UnsplashApi
import com.hardysaint.webclaw.data.network.api.YouTubeApi
import com.hardysaint.webclaw.domain.model.DateFilter
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaOrientation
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

class UnsplashProvider @Inject constructor(
    private val api: UnsplashApi,
    private val credentials: ProviderApiCredentials
) : MediaProvider {

    override val id: ProviderId = ProviderId.UNSPLASH

    override fun isConfigured(): Boolean = credentials.unsplashAccessKey.isNotBlank()

    override val info: ProviderInfo
        get() = ProviderInfo(
            id = id,
            description = "High-resolution photography and curated wallpapers from independent photographers.",
            supportedMediaTypes = setOf(MediaType.IMAGE, MediaType.WALLPAPER),
            capabilities = setOf(
                ProviderCapability.SEARCH,
                ProviderCapability.POPULAR,
                ProviderCapability.RECENT,
                ProviderCapability.DETAILS,
                ProviderCapability.DIRECT_DOWNLOAD
            ),
            status = if (isConfigured()) ProviderStatus.AVAILABLE else ProviderStatus.REQUIRES_API_KEY,
            licenseSummary = "Unsplash License (photographer attribution preserved)"
        )

    private fun authHeader(): String = "Client-ID ${credentials.unsplashAccessKey}"

    override suspend fun search(
        query: String,
        filters: SearchFilters,
        cursor: String?,
        pageSize: Int
    ): ProviderResult<MediaPage> {
        if (!isConfigured()) return ProviderResult.Failure(ProviderError.MissingApiKey(id))
        if (filters.mediaType != null && filters.mediaType != MediaType.IMAGE && filters.mediaType != MediaType.WALLPAPER) {
            return ProviderResult.Success(MediaPage(id, emptyList(), nextCursor = null))
        }
        return runCatching {
            val page = cursor?.toIntOrNull()?.coerceAtLeast(1) ?: 1
            val orientation = when (filters.orientation) {
                MediaOrientation.LANDSCAPE -> "landscape"
                MediaOrientation.PORTRAIT -> "portrait"
                MediaOrientation.SQUARE -> "squarish"
                MediaOrientation.ANY -> null
            }
            val orderBy = if (filters.sortOption == SortOption.RECENT) "latest" else "relevant"
            val effectiveQuery = if (filters.mediaType == MediaType.WALLPAPER && !query.contains("wallpaper", true)) {
                "$query wallpaper".trim()
            } else {
                query.trim()
            }
            val response = api.searchPhotos(
                authorization = authHeader(),
                query = effectiveQuery,
                page = page,
                perPage = pageSize.coerceIn(1, 30),
                orderBy = orderBy,
                orientation = orientation
            )
            val items = response.results.mapNotNull { UnsplashMapper.mapPhoto(it) }
            val totalPages = response.totalPages ?: 1
            MediaPage(
                providerId = id,
                items = items,
                nextCursor = if (page < totalPages) (page + 1).toString() else null,
                totalCount = response.total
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
        if (!isConfigured()) return ProviderResult.Failure(ProviderError.MissingApiKey(id))
        if (filters.mediaType == MediaType.WALLPAPER) {
            return search("wallpaper landscape", filters, cursor, pageSize)
        }
        if (filters.mediaType != null && filters.mediaType != MediaType.IMAGE) {
            return ProviderResult.Success(MediaPage(id, emptyList(), nextCursor = null))
        }
        return runCatching {
            val page = cursor?.toIntOrNull()?.coerceAtLeast(1) ?: 1
            val orderBy = if (filters.sortOption == SortOption.RECENT) "latest" else "popular"
            val photos = api.listPhotos(
                authorization = authHeader(),
                page = page,
                perPage = pageSize.coerceIn(1, 30),
                orderBy = orderBy
            )
            val items = photos.mapNotNull { UnsplashMapper.mapPhoto(it) }
            MediaPage(
                providerId = id,
                items = items,
                nextCursor = if (items.isNotEmpty()) (page + 1).toString() else null
            )
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )
    }

    override suspend fun getMediaDetails(externalId: String, existing: MediaItem?): ProviderResult<MediaItem> {
        if (!isConfigured()) return ProviderResult.Failure(ProviderError.MissingApiKey(id))
        return runCatching {
            val photo = api.getPhoto(authorization = authHeader(), id = externalId)
            UnsplashMapper.mapPhoto(photo, detailsResolved = true)
                ?: throw IllegalStateException("Empty Unsplash response")
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )
    }
}

class PixabayProvider @Inject constructor(
    private val api: PixabayApi,
    private val credentials: ProviderApiCredentials
) : MediaProvider {

    override val id: ProviderId = ProviderId.PIXABAY

    override fun isConfigured(): Boolean = credentials.pixabayApiKey.isNotBlank()

    override val info: ProviderInfo
        get() = ProviderInfo(
            id = id,
            description = "Royalty-free photographs, vector illustrations, animations, and MP4 videos.",
            supportedMediaTypes = setOf(
                MediaType.IMAGE,
                MediaType.ILLUSTRATION,
                MediaType.WALLPAPER,
                MediaType.VIDEO,
                MediaType.ANIMATION
            ),
            capabilities = setOf(
                ProviderCapability.SEARCH,
                ProviderCapability.POPULAR,
                ProviderCapability.RECENT,
                ProviderCapability.DETAILS,
                ProviderCapability.DIRECT_DOWNLOAD,
                ProviderCapability.IN_APP_VIDEO_PLAYBACK
            ),
            status = if (isConfigured()) ProviderStatus.AVAILABLE else ProviderStatus.REQUIRES_API_KEY,
            licenseSummary = "Pixabay Content License"
        )

    override suspend fun search(
        query: String,
        filters: SearchFilters,
        cursor: String?,
        pageSize: Int
    ): ProviderResult<MediaPage> {
        if (!isConfigured()) return ProviderResult.Failure(ProviderError.MissingApiKey(id))
        if (filters.mediaType == MediaType.GIF || filters.mediaType == MediaType.OTHER) {
            return ProviderResult.Success(MediaPage(id, emptyList(), nextCursor = null))
        }
        return runCatching {
            val page = cursor?.toIntOrNull()?.coerceAtLeast(1) ?: 1
            val perPage = pageSize.coerceIn(3, 50)
            val order = if (filters.sortOption == SortOption.RECENT) "latest" else "popular"
            if (filters.mediaType == MediaType.VIDEO || filters.mediaType == MediaType.ANIMATION) {
                val resp = api.searchVideos(
                    apiKey = credentials.pixabayApiKey,
                    query = query.trim().take(100),
                    videoType = if (filters.mediaType == MediaType.ANIMATION) "animation" else "all",
                    order = order,
                    page = page,
                    perPage = perPage
                )
                val items = resp.hits.mapNotNull(PixabayMapper::mapVideo)
                val hasMore = (page * perPage) < (resp.totalHits ?: 0)
                MediaPage(id, items, if (hasMore) (page + 1).toString() else null, resp.totalHits)
            } else {
                val imageType = when (filters.mediaType) {
                    MediaType.ILLUSTRATION -> "illustration"
                    MediaType.IMAGE, MediaType.WALLPAPER -> "photo"
                    else -> "all"
                }
                val orientation = when (filters.orientation) {
                    MediaOrientation.LANDSCAPE -> "horizontal"
                    MediaOrientation.PORTRAIT -> "vertical"
                    else -> "all"
                }
                val resp = api.searchImages(
                    apiKey = credentials.pixabayApiKey,
                    query = query.trim().take(100),
                    imageType = imageType,
                    orientation = orientation,
                    order = order,
                    page = page,
                    perPage = perPage
                )
                val items = resp.hits.mapNotNull(PixabayMapper::mapImage)
                val hasMore = (page * perPage) < (resp.totalHits ?: 0)
                MediaPage(id, items, if (hasMore) (page + 1).toString() else null, resp.totalHits)
            }
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )
    }

    override suspend fun discover(
        filters: SearchFilters,
        cursor: String?,
        pageSize: Int
    ): ProviderResult<MediaPage> = search("", filters, cursor, pageSize)

    override suspend fun getMediaDetails(externalId: String, existing: MediaItem?): ProviderResult<MediaItem> {
        if (!isConfigured()) return ProviderResult.Failure(ProviderError.MissingApiKey(id))
        if (existing != null && existing.detailsResolved) return ProviderResult.Success(existing)
        return runCatching {
            val numericId = externalId.removePrefix("img_").removePrefix("vid_")
            if (externalId.startsWith("vid_")) {
                api.searchVideos(apiKey = credentials.pixabayApiKey, id = numericId)
                    .hits.firstOrNull()?.let(PixabayMapper::mapVideo)
            } else {
                api.searchImages(apiKey = credentials.pixabayApiKey, id = numericId)
                    .hits.firstOrNull()?.let(PixabayMapper::mapImage)
            } ?: throw IllegalStateException("Pixabay media not found")
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )
    }
}

class GiphyProvider @Inject constructor(
    private val api: GiphyApi,
    private val credentials: ProviderApiCredentials
) : MediaProvider {

    override val id: ProviderId = ProviderId.GIPHY

    override fun isConfigured(): Boolean = credentials.giphyApiKey.isNotBlank()

    override val info: ProviderInfo
        get() = ProviderInfo(
            id = id,
            description = "Animated GIF and loop discovery engine via the official GIPHY API.",
            supportedMediaTypes = setOf(MediaType.GIF, MediaType.ANIMATION),
            capabilities = setOf(
                ProviderCapability.SEARCH,
                ProviderCapability.TRENDING,
                ProviderCapability.DETAILS
            ),
            status = if (isConfigured()) ProviderStatus.AVAILABLE else ProviderStatus.REQUIRES_API_KEY,
            licenseSummary = "GIPHY Terms of Service (attribution required; open source to download)"
        )

    override suspend fun search(
        query: String,
        filters: SearchFilters,
        cursor: String?,
        pageSize: Int
    ): ProviderResult<MediaPage> {
        if (!isConfigured()) return ProviderResult.Failure(ProviderError.MissingApiKey(id))
        if (filters.mediaType != null && filters.mediaType != MediaType.GIF && filters.mediaType != MediaType.ANIMATION) {
            return ProviderResult.Success(MediaPage(id, emptyList(), nextCursor = null))
        }
        return runCatching {
            val offset = cursor?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            val limit = pageSize.coerceIn(1, 50)
            val resp = api.searchGifs(
                apiKey = credentials.giphyApiKey,
                query = query.trim(),
                limit = limit,
                offset = offset
            )
            val items = resp.data.mapNotNull(GiphyMapper::mapGif)
            val nextOffset = offset + (resp.pagination?.count ?: items.size)
            val total = resp.pagination?.totalCount ?: 0
            MediaPage(
                providerId = id,
                items = items,
                nextCursor = if (nextOffset < total && items.isNotEmpty()) nextOffset.toString() else null,
                totalCount = total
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
        if (!isConfigured()) return ProviderResult.Failure(ProviderError.MissingApiKey(id))
        if (filters.mediaType != null && filters.mediaType != MediaType.GIF && filters.mediaType != MediaType.ANIMATION) {
            return ProviderResult.Success(MediaPage(id, emptyList(), nextCursor = null))
        }
        return runCatching {
            val offset = cursor?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            val limit = pageSize.coerceIn(1, 50)
            val resp = api.trendingGifs(
                apiKey = credentials.giphyApiKey,
                limit = limit,
                offset = offset
            )
            val items = resp.data.mapNotNull(GiphyMapper::mapGif)
            val nextOffset = offset + (resp.pagination?.count ?: items.size)
            val total = resp.pagination?.totalCount ?: 0
            MediaPage(
                providerId = id,
                items = items,
                nextCursor = if (nextOffset < total && items.isNotEmpty()) nextOffset.toString() else null,
                totalCount = total
            )
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )
    }

    override suspend fun getMediaDetails(externalId: String, existing: MediaItem?): ProviderResult<MediaItem> {
        if (!isConfigured()) return ProviderResult.Failure(ProviderError.MissingApiKey(id))
        return runCatching {
            val dto = api.getGifById(externalId, credentials.giphyApiKey).data
                ?: throw IllegalStateException("GIF not found")
            GiphyMapper.mapGif(dto) ?: throw IllegalStateException("Invalid GIF payload")
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )
    }
}

class YouTubeProvider @Inject constructor(
    private val api: YouTubeApi,
    private val credentials: ProviderApiCredentials
) : MediaProvider {

    override val id: ProviderId = ProviderId.YOUTUBE

    override fun isConfigured(): Boolean = credentials.youtubeApiKey.isNotBlank()

    override val info: ProviderInfo
        get() = ProviderInfo(
            id = id,
            description = "Video discovery, metadata, and thumbnails via the official YouTube Data API v3.",
            supportedMediaTypes = setOf(MediaType.VIDEO),
            capabilities = setOf(
                ProviderCapability.SEARCH,
                ProviderCapability.POPULAR,
                ProviderCapability.RECENT,
                ProviderCapability.DETAILS
            ),
            status = if (isConfigured()) ProviderStatus.AVAILABLE else ProviderStatus.REQUIRES_API_KEY,
            licenseSummary = "YouTube Terms of Service",
            playbackNote = "Opens in the official YouTube app or browser (protected streams are never extracted)."
        )

    override suspend fun search(
        query: String,
        filters: SearchFilters,
        cursor: String?,
        pageSize: Int
    ): ProviderResult<MediaPage> {
        if (!isConfigured()) return ProviderResult.Failure(ProviderError.MissingApiKey(id))
        if (filters.mediaType != null && filters.mediaType != MediaType.VIDEO) {
            return ProviderResult.Success(MediaPage(id, emptyList(), nextCursor = null))
        }
        return runCatching {
            val order = when (filters.sortOption) {
                SortOption.RECENT -> "date"
                SortOption.POPULAR, SortOption.TRENDING -> "viewCount"
                else -> "relevance"
            }
            val publishedAfter = when (filters.dateFilter) {
                DateFilter.SINCE_2025 -> "2025-01-01T00:00:00Z"
                DateFilter.SINCE_2020 -> "2020-01-01T00:00:00Z"
                DateFilter.SINCE_2010 -> "2010-01-01T00:00:00Z"
                else -> null
            }
            val resp = api.searchVideos(
                apiKey = credentials.youtubeApiKey,
                query = query.trim(),
                maxResults = pageSize.coerceIn(1, 25),
                order = order,
                pageToken = cursor,
                publishedAfter = publishedAfter
            )
            val items = resp.items.mapNotNull { YouTubeMapper.mapSearchItem(it) }
            MediaPage(
                providerId = id,
                items = items,
                nextCursor = resp.nextPageToken,
                totalCount = resp.pageInfo?.totalResults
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
        if (!isConfigured()) return ProviderResult.Failure(ProviderError.MissingApiKey(id))
        if (filters.mediaType != null && filters.mediaType != MediaType.VIDEO) {
            return ProviderResult.Success(MediaPage(id, emptyList(), nextCursor = null))
        }
        return runCatching {
            val resp = api.getVideos(
                apiKey = credentials.youtubeApiKey,
                chart = "mostPopular",
                maxResults = pageSize.coerceIn(1, 25),
                pageToken = cursor
            )
            val items = resp.items.mapNotNull(YouTubeMapper::mapVideoItem)
            MediaPage(
                providerId = id,
                items = items,
                nextCursor = resp.nextPageToken,
                totalCount = resp.pageInfo?.totalResults
            )
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )
    }

    override suspend fun getMediaDetails(externalId: String, existing: MediaItem?): ProviderResult<MediaItem> {
        if (!isConfigured()) return ProviderResult.Failure(ProviderError.MissingApiKey(id))
        return runCatching {
            val dto = api.getVideos(
                apiKey = credentials.youtubeApiKey,
                ids = externalId,
                maxResults = 1
            ).items.firstOrNull() ?: throw IllegalStateException("Video not found")
            YouTubeMapper.mapVideoItem(dto) ?: throw IllegalStateException("Invalid YouTube video payload")
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )
    }
}
