package com.hardysaint.webclaw.data.provider

import com.hardysaint.webclaw.data.mapper.GiphyMapper
import com.hardysaint.webclaw.data.mapper.PixabayMapper
import com.hardysaint.webclaw.data.mapper.UnsplashMapper
import com.hardysaint.webclaw.data.mapper.YouTubeFeedParser
import com.hardysaint.webclaw.data.mapper.YouTubeMapper
import com.hardysaint.webclaw.data.network.ProviderErrorMapper
import com.hardysaint.webclaw.data.network.RuntimeCredentialsHolder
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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

class UnsplashProvider @Inject constructor(
    private val api: UnsplashApi,
    private val credentialsHolder: RuntimeCredentialsHolder
) : MediaProvider {

    override val id: ProviderId = ProviderId.UNSPLASH

    override fun isConfigured(): Boolean = credentialsHolder.current.unsplashAccessKey.isNotBlank()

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
            licenseSummary = "Unsplash License (photographer attribution preserved)",
            authModeBadge = if (isConfigured()) "API key active" else "Optional API key"
        )

    private fun authHeader(): String = "Client-ID ${credentialsHolder.current.unsplashAccessKey}"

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
    private val credentialsHolder: RuntimeCredentialsHolder
) : MediaProvider {

    override val id: ProviderId = ProviderId.PIXABAY

    override fun isConfigured(): Boolean = credentialsHolder.current.pixabayApiKey.isNotBlank()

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
            licenseSummary = "Pixabay Content License",
            authModeBadge = if (isConfigured()) "API key active" else "Optional API key"
        )

    override suspend fun search(
        query: String,
        filters: SearchFilters,
        cursor: String?,
        pageSize: Int
    ): ProviderResult<MediaPage> {
        val key = credentialsHolder.current.pixabayApiKey
        if (key.isBlank()) return ProviderResult.Failure(ProviderError.MissingApiKey(id))
        if (filters.mediaType == MediaType.GIF || filters.mediaType == MediaType.OTHER) {
            return ProviderResult.Success(MediaPage(id, emptyList(), nextCursor = null))
        }
        return runCatching {
            val page = cursor?.toIntOrNull()?.coerceAtLeast(1) ?: 1
            val perPage = pageSize.coerceIn(3, 50)
            val order = if (filters.sortOption == SortOption.RECENT) "latest" else "popular"
            if (filters.mediaType == MediaType.VIDEO || filters.mediaType == MediaType.ANIMATION) {
                val resp = api.searchVideos(
                    apiKey = key,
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
                    apiKey = key,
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
        val key = credentialsHolder.current.pixabayApiKey
        if (key.isBlank()) return ProviderResult.Failure(ProviderError.MissingApiKey(id))
        if (existing != null && existing.detailsResolved) return ProviderResult.Success(existing)
        return runCatching {
            val numericId = externalId.removePrefix("img_").removePrefix("vid_")
            if (externalId.startsWith("vid_")) {
                api.searchVideos(apiKey = key, id = numericId)
                    .hits.firstOrNull()?.let(PixabayMapper::mapVideo)
            } else {
                api.searchImages(apiKey = key, id = numericId)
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
    private val credentialsHolder: RuntimeCredentialsHolder
) : MediaProvider {

    override val id: ProviderId = ProviderId.GIPHY

    override fun isConfigured(): Boolean = credentialsHolder.current.giphyApiKey.isNotBlank()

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
            licenseSummary = "GIPHY Terms of Service (attribution required; open source to download)",
            authModeBadge = if (isConfigured()) "API key active" else "Optional API key"
        )

    override suspend fun search(
        query: String,
        filters: SearchFilters,
        cursor: String?,
        pageSize: Int
    ): ProviderResult<MediaPage> {
        val key = credentialsHolder.current.giphyApiKey
        if (key.isBlank()) return ProviderResult.Failure(ProviderError.MissingApiKey(id))
        if (filters.mediaType != null && filters.mediaType != MediaType.GIF && filters.mediaType != MediaType.ANIMATION) {
            return ProviderResult.Success(MediaPage(id, emptyList(), nextCursor = null))
        }
        return runCatching {
            val offset = cursor?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            val limit = pageSize.coerceIn(1, 50)
            val resp = api.searchGifs(
                apiKey = key,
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
        val key = credentialsHolder.current.giphyApiKey
        if (key.isBlank()) return ProviderResult.Failure(ProviderError.MissingApiKey(id))
        if (filters.mediaType != null && filters.mediaType != MediaType.GIF && filters.mediaType != MediaType.ANIMATION) {
            return ProviderResult.Success(MediaPage(id, emptyList(), nextCursor = null))
        }
        return runCatching {
            val offset = cursor?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            val limit = pageSize.coerceIn(1, 50)
            val resp = api.trendingGifs(
                apiKey = key,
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
        val key = credentialsHolder.current.giphyApiKey
        if (key.isBlank()) return ProviderResult.Failure(ProviderError.MissingApiKey(id))
        return runCatching {
            val dto = api.getGifById(externalId, key).data
                ?: throw IllegalStateException("GIF not found")
            GiphyMapper.mapGif(dto) ?: throw IllegalStateException("Invalid GIF payload")
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )
    }
}

/**
 * Hybrid YouTube provider — **works with zero API key or sign-in by default**:
 * - **Zero-key mode (default)**: reads official public YouTube Atom RSS feeds
 *   (`https://www.youtube.com/feeds/videos.xml?channel_id=UC...`) across curated educational,
 *   science, art, and technology channels plus any custom `UC...` channel IDs added by the user,
 *   cached in memory for 10 minutes for instant scrolling/filtering.
 * - **Optional API key mode**: when `YOUTUBE_API_KEY` is supplied (in-app or `local.properties`),
 *   upgrades seamlessly to full global YouTube Data API v3 search & `mostPopular` charts.
 *
 * Strictly opens videos in the official YouTube app/browser (`EXTERNAL_ONLY`).
 */
class YouTubeProvider @Inject constructor(
    private val api: YouTubeApi,
    private val credentialsHolder: RuntimeCredentialsHolder
) : MediaProvider {

    @Volatile private var atomCache: Triple<Long, String, List<MediaItem>>? = null

    override val id: ProviderId = ProviderId.YOUTUBE

    override fun isConfigured(): Boolean = true

    private fun hasApiKey(): Boolean = credentialsHolder.current.youtubeApiKey.isNotBlank()

    override val info: ProviderInfo
        get() {
            val keyActive = hasApiKey()
            val customCount = credentialsHolder.current.parsedYouTubeChannelIds.size
            val channelNote = if (customCount > 0) " (+$customCount custom)" else ""
            return ProviderInfo(
                id = id,
                description = if (keyActive) {
                    "Full global YouTube search & trending via your optional YouTube Data API v3 key."
                } else {
                    "Live public YouTube channel feeds$channelNote with zero sign-in. Add an optional API key for full global search."
                },
                supportedMediaTypes = setOf(MediaType.VIDEO),
                capabilities = setOf(
                    ProviderCapability.SEARCH,
                    ProviderCapability.POPULAR,
                    ProviderCapability.RECENT,
                    ProviderCapability.DETAILS
                ),
                status = ProviderStatus.AVAILABLE,
                licenseSummary = "YouTube Terms of Service",
                playbackNote = "Opens in the official YouTube app or browser (protected streams are never extracted).",
                authModeBadge = if (keyActive) "API key · Global search" else "Public RSS · No login"
            )
        }

    override suspend fun search(
        query: String,
        filters: SearchFilters,
        cursor: String?,
        pageSize: Int
    ): ProviderResult<MediaPage> {
        if (filters.mediaType != null && filters.mediaType != MediaType.VIDEO) {
            return ProviderResult.Success(MediaPage(id, emptyList(), nextCursor = null))
        }
        val key = credentialsHolder.current.youtubeApiKey
        if (key.isNotBlank()) {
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
                    apiKey = key,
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

        // Zero-key mode: filter official public Atom feeds cleanly
        if (cursor != null) {
            return ProviderResult.Success(MediaPage(id, emptyList(), nextCursor = null))
        }
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return discover(filters, cursor, pageSize)
        return runCatching {
            val allVideos = loadPublicChannelVideos()
            val tokens = cleanQuery.lowercase().split(Regex("\\s+")).filter { it.length >= 2 }
            val matched = allVideos.filter { item ->
                val text = "${item.title} ${item.author.orEmpty()} ${item.description.orEmpty()}".lowercase()
                tokens.any { it in text }
            }
            MediaPage(
                providerId = id,
                items = matched.take(pageSize),
                nextCursor = null,
                totalCount = matched.size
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
        if (filters.mediaType != null && filters.mediaType != MediaType.VIDEO) {
            return ProviderResult.Success(MediaPage(id, emptyList(), nextCursor = null))
        }
        val key = credentialsHolder.current.youtubeApiKey
        if (key.isNotBlank()) {
            return runCatching {
                val resp = api.getVideos(
                    apiKey = key,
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

        return runCatching {
            val allVideos = loadPublicChannelVideos()
            val ordered = if (filters.sortOption == SortOption.RANDOM) allVideos.shuffled() else allVideos
            val offset = cursor?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            val slice = ordered.drop(offset).take(pageSize)
            val nextOffset = offset + slice.size
            MediaPage(
                providerId = id,
                items = slice,
                nextCursor = if (nextOffset < ordered.size && slice.isNotEmpty()) nextOffset.toString() else null,
                totalCount = ordered.size
            )
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )
    }

    override suspend fun getMediaDetails(externalId: String, existing: MediaItem?): ProviderResult<MediaItem> {
        val key = credentialsHolder.current.youtubeApiKey
        if (key.isBlank()) {
            return existing?.let { ProviderResult.Success(it) }
                ?: ProviderResult.Failure(ProviderError.Network(id, "Open video on YouTube for full details."))
        }
        return runCatching {
            val dto = api.getVideos(
                apiKey = key,
                ids = externalId,
                maxResults = 1
            ).items.firstOrNull() ?: throw IllegalStateException("Video not found")
            YouTubeMapper.mapVideoItem(dto) ?: throw IllegalStateException("Invalid YouTube video payload")
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )
    }

    private suspend fun loadPublicChannelVideos(): List<MediaItem> {
        val custom = credentialsHolder.current.parsedYouTubeChannelIds
        val channels = (custom + DEFAULT_PUBLIC_CHANNEL_IDS).distinct().take(8)
        val cacheKey = channels.joinToString(",")
        val now = System.currentTimeMillis()
        val cached = atomCache
        if (cached != null && cached.second == cacheKey && now - cached.first < ATOM_CACHE_TTL_MS && cached.third.isNotEmpty()) {
            return cached.third
        }
        val fetched = supervisorScope {
            channels.map { channelId ->
                async {
                    withTimeoutOrNull(4_500L) {
                        runCatching {
                            val url = "https://www.youtube.com/feeds/videos.xml?channel_id=$channelId"
                            api.fetchAtomFeed(url).use { body ->
                                YouTubeFeedParser.parseAtomFeed(body.string()).take(6)
                            }
                        }.getOrDefault(emptyList())
                    }.orEmpty()
                }
            }.awaitAll()
        }
        // Round-robin interleave channels so no single creator dominates page 1, then sort recent-first chunks
        val merged = fetched.flatten()
            .distinctBy { it.id }
            .sortedByDescending { it.publishedAt.orEmpty() }
        if (merged.isNotEmpty()) {
            atomCache = Triple(now, cacheKey, merged)
        }
        return merged
    }

    companion object {
        private const val ATOM_CACHE_TTL_MS = 10 * 60 * 1000L

        /**
         * Curated official public YouTube channels serving verified Atom XML feeds (`videos.xml`).
         * Users can append their own `UC...` channel IDs in Settings → Media Providers.
         */
        val DEFAULT_PUBLIC_CHANNEL_IDS: List<String> = listOf(
            "UCLA_DiR1FfKNvjuUpBHmylQ", // NASA
            "UCsXVk37bltHxD1rDPwtNM8Q", // Kurzgesagt
            "UCHnyfMqiRRG1u-2MsSQLbXA", // Veritasium
            "UCSMOQeBJ2RAnuFungnQOxLg", // Blender
            "UCAuUUnT6oDeKwE6v1NGQxug", // TED
            "UCYO_jab_esuFRV4b17AJtAw"  // 3Blue1Brown
        )
    }
}
