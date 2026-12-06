package com.hardysaint.webclaw.data.provider

import com.hardysaint.webclaw.data.mapper.BlueskyMapper
import com.hardysaint.webclaw.data.network.ProviderErrorMapper
import com.hardysaint.webclaw.data.network.RuntimeCredentialsHolder
import com.hardysaint.webclaw.data.network.api.BlueskyApi
import com.hardysaint.webclaw.data.network.api.BlueskyCreateSessionRequest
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

/**
 * Bluesky (AT Protocol) provider — **no sign-in required, sign-in optional**:
 * - **Anonymous mode (default)**: reads public visual feeds via `public.api.bsky.app` `getFeed`
 *   (no auth required) and filters cached public posts for quick offline/guest keyword matches.
 * - **Optional sign-in mode**: when the user configures a Bluesky handle + free revocable App
 *   Password in Settings, creates **one** cached session token (protected by [sessionMutex], with
 *   automatic `refreshSession`) and executes live global `app.bsky.feed.searchPosts` on
 *   `api.bsky.app`.
 */
@Singleton
class BlueskyProvider @Inject constructor(
    private val api: BlueskyApi,
    private val credentialsHolder: RuntimeCredentialsHolder
) : MediaProvider {

    private data class CachedSession(
        val identifier: String,
        val password: String,
        val accessJwt: String,
        val refreshJwt: String
    )

    private val sessionMutex = Mutex()
    @Volatile private var cachedSession: CachedSession? = null
    @Volatile private var publicCache: Pair<Long, List<MediaItem>>? = null

    override val id: ProviderId = ProviderId.BLUESKY

    override val info: ProviderInfo
        get() {
            val signedIn = credentialsHolder.current.hasBlueskySignIn
            return ProviderInfo(
                id = id,
                description = if (signedIn) {
                    "Live Bluesky social media feeds & full keyword search (signed in with your optional App Password)."
                } else {
                    "Public Bluesky social photography, art, GIFs & clips. Add an optional App Password to unlock global search."
                },
                supportedMediaTypes = setOf(MediaType.IMAGE, MediaType.VIDEO, MediaType.GIF, MediaType.ILLUSTRATION),
                capabilities = setOf(
                    ProviderCapability.TRENDING,
                    ProviderCapability.POPULAR,
                    ProviderCapability.SEARCH
                ),
                status = ProviderStatus.AVAILABLE,
                licenseSummary = "Creator rights · Bluesky Terms of Service",
                playbackNote = "Images view in-app; videos open directly on bsky.app.",
                authModeBadge = if (signedIn) "Signed in · Full search" else "Guest feeds · Sign-in optional"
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
        val feedUri = when (filters.mediaType) {
            MediaType.ILLUSTRATION -> ART_FEED_URI
            MediaType.IMAGE -> if (filters.sortOption == SortOption.RANDOM) {
                PUBLIC_FEEDS[Random.nextInt(PUBLIC_FEEDS.size)]
            } else {
                WHATS_HOT_FEED_URI
            }
            else -> if (filters.sortOption == SortOption.RANDOM) {
                PUBLIC_FEEDS[Random.nextInt(PUBLIC_FEEDS.size)]
            } else {
                WHATS_HOT_FEED_URI
            }
        }
        return runCatching {
            val response = api.getFeed(
                feedUri = feedUri,
                limit = (pageSize * 2).coerceIn(20, 45),
                cursor = cursor
            )
            val allMapped = response.feed.mapNotNull { it.post?.let(BlueskyMapper::mapPost) }
            if (cursor == null && allMapped.isNotEmpty()) {
                val merged = (allMapped + publicCache?.second.orEmpty())
                    .distinctBy { it.id }
                    .take(120)
                publicCache = System.currentTimeMillis() to merged
            }
            val filtered = filterByType(allMapped, filters.mediaType).take(pageSize)
            MediaPage(
                providerId = id,
                items = filtered,
                nextCursor = response.cursor?.takeIf { it.isNotBlank() }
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

        val creds = credentialsHolder.current
        if (creds.hasBlueskySignIn) {
            return authenticatedSearch(cleanQuery, filters, cursor, pageSize, creds.blueskyIdentifier, creds.blueskyAppPassword)
        }

        // Unauthenticated Bluesky `searchPosts` returns HTTP 403 since mid-2026;
        // perform fast local keyword matching against the public AppView feed cache instead of throwing 403.
        if (cursor != null) {
            return ProviderResult.Success(MediaPage(id, emptyList(), nextCursor = null))
        }
        return runCatching {
            val pool = getOrRefreshPublicPool()
            val tokens = cleanQuery.lowercase().split(Regex("\\s+")).filter { it.length >= 2 }
            val matched = pool.filter { item ->
                val haystack = "${item.title} ${item.description.orEmpty()} ${item.tags.joinToString(" ")} ${item.author.orEmpty()}".lowercase()
                tokens.any { it in haystack }
            }
            MediaPage(
                providerId = id,
                items = filterByType(matched, filters.mediaType).take(pageSize),
                nextCursor = null
            )
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )
    }

    private suspend fun authenticatedSearch(
        query: String,
        filters: SearchFilters,
        cursor: String?,
        pageSize: Int,
        identifier: String,
        password: String
    ): ProviderResult<MediaPage> {
        val sort = if (filters.sortOption == SortOption.RECENT) "latest" else "top"
        val limit = (pageSize * 2).coerceIn(15, 40)
        return runCatching {
            val token = obtainAccessToken(identifier, password, forceRefresh = false)
            val response = try {
                api.searchPosts(
                    bearerAccess = "Bearer $token",
                    query = query,
                    sort = sort,
                    limit = limit,
                    cursor = cursor
                )
            } catch (http: HttpException) {
                if (http.code() == 400 || http.code() == 401) {
                    val refreshed = obtainAccessToken(identifier, password, forceRefresh = true)
                    api.searchPosts(
                        bearerAccess = "Bearer $refreshed",
                        query = query,
                        sort = sort,
                        limit = limit,
                        cursor = cursor
                    )
                } else {
                    throw http
                }
            }
            val mapped = response.posts.mapNotNull(BlueskyMapper::mapPost)
            MediaPage(
                providerId = id,
                items = filterByType(mapped, filters.mediaType).take(pageSize),
                nextCursor = response.cursor?.takeIf { it.isNotBlank() }
            )
        }.fold(
            onSuccess = { ProviderResult.Success(it) },
            onFailure = { ProviderResult.Failure(ProviderErrorMapper.fromThrowable(id, it)) }
        )
    }

    private suspend fun obtainAccessToken(
        identifier: String,
        password: String,
        forceRefresh: Boolean
    ): String = sessionMutex.withLock {
        val existing = cachedSession
        if (existing != null &&
            existing.identifier == identifier &&
            existing.password == password &&
            !forceRefresh
        ) {
            return@withLock existing.accessJwt
        }
        if (existing != null &&
            existing.identifier == identifier &&
            existing.password == password &&
            forceRefresh
        ) {
            val refreshed = runCatching {
                api.refreshSession(bearerRefresh = "Bearer ${existing.refreshJwt}")
            }.getOrNull()
            if (refreshed != null) {
                val updated = CachedSession(identifier, password, refreshed.accessJwt, refreshed.refreshJwt)
                cachedSession = updated
                return@withLock updated.accessJwt
            }
        }
        val created = api.createSession(body = BlueskyCreateSessionRequest(identifier, password))
        val session = CachedSession(identifier, password, created.accessJwt, created.refreshJwt)
        cachedSession = session
        session.accessJwt
    }

    private suspend fun getOrRefreshPublicPool(): List<MediaItem> {
        val now = System.currentTimeMillis()
        val cached = publicCache
        if (cached != null && now - cached.first < CACHE_TTL_MS && cached.second.isNotEmpty()) {
            return cached.second
        }
        val resp = api.getFeed(feedUri = WHATS_HOT_FEED_URI, limit = 40)
        val mapped = resp.feed.mapNotNull { it.post?.let(BlueskyMapper::mapPost) }
        publicCache = now to mapped
        return mapped
    }

    private fun filterByType(items: List<MediaItem>, type: MediaType?): List<MediaItem> = when (type) {
        null -> items
        MediaType.ILLUSTRATION -> items.filter { it.mediaType == MediaType.IMAGE }
            .map { it.copy(mediaType = MediaType.ILLUSTRATION) }
        else -> items.filter { it.mediaType == type }
    }

    override suspend fun getMediaDetails(externalId: String, existing: MediaItem?): ProviderResult<MediaItem> =
        existing?.let { ProviderResult.Success(it) }
            ?: ProviderResult.Failure(ProviderError.Network(id, "Open the Bluesky post to view thread replies."))

    companion object {
        private const val CACHE_TTL_MS = 10 * 60 * 1000L
        const val WHATS_HOT_FEED_URI = "at://did:plc:z72i7hdynmk6r22z27h6tvur/app.bsky.feed.generator/whats-hot"
        const val ART_FEED_URI = "at://did:plc:y7crv2yh74s7qhmtx3mvbgv5/app.bsky.feed.generator/art-new"
        const val SCIENCE_FEED_URI = "at://did:plc:jfhpnnst6flqway4eaeqzj2a/app.bsky.feed.generator/for-science"
        private val PUBLIC_FEEDS = listOf(WHATS_HOT_FEED_URI, SCIENCE_FEED_URI)
    }
}
