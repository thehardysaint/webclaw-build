package com.hardysaint.webclaw.data.provider

import com.hardysaint.webclaw.data.mapper.LemmyMapper
import com.hardysaint.webclaw.data.network.ProviderErrorMapper
import com.hardysaint.webclaw.data.network.RuntimeCredentialsHolder
import com.hardysaint.webclaw.data.network.api.LemmyApi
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

@Singleton
class LemmyProvider @Inject constructor(
    private val api: LemmyApi,
    private val credentialsHolder: RuntimeCredentialsHolder
) : MediaProvider {

    override val id: ProviderId = ProviderId.LEMMY

    override val info: ProviderInfo
        get() {
            val host = credentialsHolder.current.normalizedLemmyHost
            return ProviderInfo(
                id = id,
                description = "Open federated Reddit-style community photos, GIFs & videos from $host.",
                supportedMediaTypes = setOf(MediaType.IMAGE, MediaType.GIF, MediaType.VIDEO),
                capabilities = setOf(
                    ProviderCapability.SEARCH,
                    ProviderCapability.POPULAR,
                    ProviderCapability.TRENDING,
                    ProviderCapability.RECENT
                ),
                status = ProviderStatus.AVAILABLE,
                licenseSummary = "Community post rights · Open ActivityPub federation",
                playbackNote = "Images/GIFs open in-app; tap source link to read community discussions.",
                authModeBadge = "$host · No login"
            )
        }

    override fun isConfigured(): Boolean = true

    override suspend fun discover(
        filters: SearchFilters,
        cursor: String?,
        pageSize: Int
    ): ProviderResult<MediaPage> {
        if (filters.mediaType != null && filters.mediaType !in info.supportedMediaTypes) {
            return ProviderResult.Success(MediaPage(id, emptyList()))
        }
        val host = credentialsHolder.current.normalizedLemmyHost
        val sort = when (filters.sortOption) {
            SortOption.RECENT -> "New"
            SortOption.POPULAR -> "TopWeek"
            SortOption.TRENDING -> "Active"
            else -> "Hot"
        }
        return runCatching {
            val response = api.listPosts(
                url = "https://$host/api/v3/post/list",
                sort = sort,
                limit = (pageSize * 3).coerceIn(20, 45),
                pageCursor = cursor
            )
            val mapped = response.posts.mapNotNull { LemmyMapper.mapPost(it, host) }
            val filtered = if (filters.mediaType == null) mapped else mapped.filter { it.mediaType == filters.mediaType }
            MediaPage(
                providerId = id,
                items = filtered.take(pageSize),
                nextCursor = response.nextPage?.takeIf { it.isNotBlank() && it != cursor }
            )
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )
    }

    override suspend fun search(
        query: String,
        filters: SearchFilters,
        cursor: String?,
        pageSize: Int
    ): ProviderResult<MediaPage> {
        if (filters.mediaType != null && filters.mediaType !in info.supportedMediaTypes) {
            return ProviderResult.Success(MediaPage(id, emptyList()))
        }
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return discover(filters, cursor, pageSize)
        val host = credentialsHolder.current.normalizedLemmyHost
        val page = cursor?.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val sort = when (filters.sortOption) {
            SortOption.RECENT -> "New"
            SortOption.TRENDING -> "TopMonth"
            else -> "TopAll"
        }
        return runCatching {
            val response = api.searchPosts(
                url = "https://$host/api/v3/search",
                query = cleanQuery,
                sort = sort,
                limit = (pageSize * 2).coerceIn(15, 40),
                page = page
            )
            val mapped = response.posts.mapNotNull { LemmyMapper.mapPost(it, host) }
            val filtered = if (filters.mediaType == null) mapped else mapped.filter { it.mediaType == filters.mediaType }
            val next = if (response.posts.size >= 10 && page < 10) (page + 1).toString() else null
            MediaPage(
                providerId = id,
                items = filtered.take(pageSize),
                nextCursor = next
            )
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )
    }

    override suspend fun getMediaDetails(externalId: String, existing: MediaItem?): ProviderResult<MediaItem> =
        existing?.let { ProviderResult.Success(it) }
            ?: ProviderResult.Failure(ProviderError.Network(id, "Open the Lemmy post to view comments."))
}
