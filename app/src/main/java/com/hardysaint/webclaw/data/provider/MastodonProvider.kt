package com.hardysaint.webclaw.data.provider

import com.hardysaint.webclaw.data.mapper.MastodonMapper
import com.hardysaint.webclaw.data.network.ProviderErrorMapper
import com.hardysaint.webclaw.data.network.RuntimeCredentialsHolder
import com.hardysaint.webclaw.data.network.api.MastodonApi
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
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

@Singleton
class MastodonProvider @Inject constructor(
    private val api: MastodonApi,
    private val credentialsHolder: RuntimeCredentialsHolder
) : MediaProvider {

    override val id: ProviderId = ProviderId.MASTODON

    override val info: ProviderInfo
        get() {
            val creds = credentialsHolder.current
            val host = creds.normalizedMastodonHost
            val hasToken = creds.mastodonAccessToken.isNotBlank()
            return ProviderInfo(
                id = id,
                description = "Public Fediverse photos, GIFVs & videos from $host (switchable to any Mastodon server).",
                supportedMediaTypes = setOf(MediaType.IMAGE, MediaType.VIDEO, MediaType.GIF, MediaType.ANIMATION, MediaType.ILLUSTRATION),
                capabilities = setOf(
                    ProviderCapability.SEARCH,
                    ProviderCapability.RECENT,
                    ProviderCapability.IN_APP_VIDEO_PLAYBACK
                ),
                status = ProviderStatus.AVAILABLE,
                licenseSummary = "Creator rights · Fediverse instance rules",
                playbackNote = "Photos, GIFVs, and MP4 videos play directly in-app; zero login needed.",
                authModeBadge = if (hasToken) "$host · Token set" else "$host · No login"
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
        val creds = credentialsHolder.current
        val host = creds.normalizedMastodonHost
        val tag = when {
            filters.mediaType == MediaType.ILLUSTRATION -> "art"
            filters.sortOption == SortOption.RANDOM -> discoverTags[Random.nextInt(discoverTags.size)]
            else -> null
        }
        val url = if (tag != null) {
            "https://$host/api/v1/timelines/tag/$tag"
        } else {
            "https://$host/api/v1/timelines/public"
        }
        return fetchTimeline(url, host, creds.mastodonAccessToken, filters.mediaType, cursor, pageSize)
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
        val tag = toHashtag(query)
        if (tag.isEmpty()) return discover(filters, cursor, pageSize)
        val creds = credentialsHolder.current
        val host = creds.normalizedMastodonHost
        val url = "https://$host/api/v1/timelines/tag/$tag"
        return fetchTimeline(url, host, creds.mastodonAccessToken, filters.mediaType, cursor, pageSize)
    }

    private suspend fun fetchTimeline(
        url: String,
        host: String,
        token: String,
        mediaTypeFilter: MediaType?,
        cursor: String?,
        pageSize: Int
    ): ProviderResult<MediaPage> {
        val authHeader = token.takeIf { it.isNotBlank() }?.let { "Bearer $it" }
        val limit = (pageSize * 2).coerceIn(12, 35)
        return runCatching {
            val statuses = api.getTimeline(
                url = url,
                authorization = authHeader,
                onlyMedia = true,
                limit = limit,
                maxId = cursor
            )
            val mapped = statuses.mapNotNull { MastodonMapper.mapStatus(it, host) }
            val filtered = when (mediaTypeFilter) {
                null -> mapped
                MediaType.ILLUSTRATION -> mapped.filter { it.mediaType == MediaType.IMAGE }
                    .map { it.copy(mediaType = MediaType.ILLUSTRATION) }
                else -> mapped.filter { it.mediaType == mediaTypeFilter }
            }.take(pageSize)
            val nextCursor = statuses.lastOrNull()?.id?.takeIf { statuses.size >= 5 && it != cursor }
            MediaPage(
                providerId = id,
                items = filtered,
                nextCursor = nextCursor
            )
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )
    }

    override suspend fun getMediaDetails(externalId: String, existing: MediaItem?): ProviderResult<MediaItem> =
        existing?.let { ProviderResult.Success(it) }
            ?: ProviderResult.Failure(ProviderError.Network(id, "Open the original post to read thread replies."))

    companion object {
        private val nonTagChars = Regex("[^a-z0-9_]")
        private val discoverTags = listOf("photography", "nature", "art", "architecture", "space", "cats", "wildlife")

        fun toHashtag(rawQuery: String): String {
            val cleaned = rawQuery.trim().removePrefix("#").lowercase(Locale.US)
            val firstWord = cleaned.split(Regex("\\s+"))
                .map { nonTagChars.replace(it, "") }
                .firstOrNull { it.length >= 2 }
                .orEmpty()
            return firstWord.take(40)
        }
    }
}
