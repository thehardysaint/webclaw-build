package com.hardysaint.webclaw.domain.model

import androidx.compose.runtime.Immutable

enum class ProviderId(
    val id: String,
    val displayName: String,
    val shortName: String,
    val baseUrl: String,
    val requiresApiKey: Boolean,
    val apiKeyPropertyName: String? = null,
    val apiDocsUrl: String,
    val supportsOptionalAuth: Boolean = false,
    val categoryLabel: String = "Open Archive"
) {
    WIKIMEDIA(
        id = "wikimedia",
        displayName = "Wikimedia Commons",
        shortName = "Wikimedia",
        baseUrl = "https://commons.wikimedia.org",
        requiresApiKey = false,
        apiDocsUrl = "https://www.mediawiki.org/wiki/API:Main_page",
        categoryLabel = "Open Archive"
    ),
    NASA(
        id = "nasa",
        displayName = "NASA Images",
        shortName = "NASA",
        baseUrl = "https://images.nasa.gov",
        requiresApiKey = false,
        apiDocsUrl = "https://images.nasa.gov/docs/images.nasa.gov_api_docs.pdf",
        categoryLabel = "Open Archive"
    ),
    INTERNET_ARCHIVE(
        id = "internet_archive",
        displayName = "Internet Archive",
        shortName = "Archive",
        baseUrl = "https://archive.org",
        requiresApiKey = false,
        apiDocsUrl = "https://archive.org/developers/",
        categoryLabel = "Open Archive"
    ),
    OPENVERSE(
        id = "openverse",
        displayName = "Openverse",
        shortName = "Openverse",
        baseUrl = "https://openverse.org",
        requiresApiKey = false,
        apiDocsUrl = "https://api.openverse.org/v1/",
        categoryLabel = "Open Archive"
    ),
    CLEVELAND_ART(
        id = "cleveland_art",
        displayName = "Cleveland Museum of Art",
        shortName = "Cleveland Art",
        baseUrl = "https://www.clevelandart.org/art/collection/search",
        requiresApiKey = false,
        apiDocsUrl = "https://openaccess-api.clevelandart.org/",
        categoryLabel = "Museum"
    ),
    YOUTUBE(
        id = "youtube",
        displayName = "YouTube",
        shortName = "YouTube",
        baseUrl = "https://www.youtube.com",
        requiresApiKey = false,
        apiKeyPropertyName = "YOUTUBE_API_KEY",
        apiDocsUrl = "https://developers.google.com/youtube/v3",
        supportsOptionalAuth = true,
        categoryLabel = "Video"
    ),
    DAILYMOTION(
        id = "dailymotion",
        displayName = "Dailymotion",
        shortName = "Dailymotion",
        baseUrl = "https://www.dailymotion.com",
        requiresApiKey = false,
        apiDocsUrl = "https://developers.dailymotion.com/",
        categoryLabel = "Video"
    ),
    PEERTUBE(
        id = "peertube",
        displayName = "PeerTube (SepiaSearch)",
        shortName = "PeerTube",
        baseUrl = "https://sepiasearch.org",
        requiresApiKey = false,
        apiDocsUrl = "https://docs.joinpeertube.org/api-rest-reference.html",
        categoryLabel = "Video"
    ),
    BLUESKY(
        id = "bluesky",
        displayName = "Bluesky",
        shortName = "Bluesky",
        baseUrl = "https://bsky.app",
        requiresApiKey = false,
        apiDocsUrl = "https://docs.bsky.app/",
        supportsOptionalAuth = true,
        categoryLabel = "Social"
    ),
    MASTODON(
        id = "mastodon",
        displayName = "Mastodon",
        shortName = "Mastodon",
        baseUrl = "https://mastodon.social",
        requiresApiKey = false,
        apiDocsUrl = "https://docs.joinmastodon.org/api/",
        supportsOptionalAuth = true,
        categoryLabel = "Social"
    ),
    LEMMY(
        id = "lemmy",
        displayName = "Lemmy",
        shortName = "Lemmy",
        baseUrl = "https://lemmy.world",
        requiresApiKey = false,
        apiDocsUrl = "https://join-lemmy.org/docs/contributors/04-api.html",
        supportsOptionalAuth = true,
        categoryLabel = "Community"
    ),
    UNSPLASH(
        id = "unsplash",
        displayName = "Unsplash",
        shortName = "Unsplash",
        baseUrl = "https://unsplash.com",
        requiresApiKey = true,
        apiKeyPropertyName = "UNSPLASH_ACCESS_KEY",
        apiDocsUrl = "https://unsplash.com/developers",
        supportsOptionalAuth = true,
        categoryLabel = "Stock"
    ),
    PIXABAY(
        id = "pixabay",
        displayName = "Pixabay",
        shortName = "Pixabay",
        baseUrl = "https://pixabay.com",
        requiresApiKey = true,
        apiKeyPropertyName = "PIXABAY_API_KEY",
        apiDocsUrl = "https://pixabay.com/api/docs/",
        supportsOptionalAuth = true,
        categoryLabel = "Stock"
    ),
    GIPHY(
        id = "giphy",
        displayName = "GIPHY",
        shortName = "GIPHY",
        baseUrl = "https://giphy.com",
        requiresApiKey = true,
        apiKeyPropertyName = "GIPHY_API_KEY",
        apiDocsUrl = "https://developers.giphy.com/",
        supportsOptionalAuth = true,
        categoryLabel = "GIFs"
    );

    companion object {
        fun fromId(raw: String): ProviderId? = entries.firstOrNull { it.id.equals(raw, ignoreCase = true) }

        val defaultEnabledIds: Set<ProviderId> = setOf(
            WIKIMEDIA,
            NASA,
            INTERNET_ARCHIVE,
            OPENVERSE,
            CLEVELAND_ART,
            YOUTUBE,
            DAILYMOTION,
            PEERTUBE,
            BLUESKY,
            MASTODON,
            LEMMY
        )
    }
}

enum class ProviderCapability {
    SEARCH,
    TRENDING,
    POPULAR,
    RECENT,
    DETAILS,
    DIRECT_DOWNLOAD,
    IN_APP_VIDEO_PLAYBACK
}

enum class ProviderStatus(val label: String) {
    AVAILABLE("Ready"),
    REQUIRES_API_KEY("API key optional"),
    DISABLED("Disabled")
}

@Immutable
data class ProviderInfo(
    val id: ProviderId,
    val description: String,
    val supportedMediaTypes: Set<MediaType>,
    val capabilities: Set<ProviderCapability>,
    val status: ProviderStatus,
    val licenseSummary: String,
    val playbackNote: String? = null,
    val authModeBadge: String? = null
)

sealed class ProviderError(
    val providerId: ProviderId,
    val message: String,
    val isRetryable: Boolean
) {
    class MissingApiKey(providerId: ProviderId) :
        ProviderError(providerId, "${providerId.displayName} requires an optional API key (${providerId.apiKeyPropertyName})", false)

    class RateLimited(providerId: ProviderId, detail: String? = null) :
        ProviderError(providerId, detail ?: "${providerId.displayName} rate limit reached. Try again shortly.", true)

    class Timeout(providerId: ProviderId) :
        ProviderError(providerId, "${providerId.displayName} request timed out.", true)

    class Network(providerId: ProviderId, detail: String? = null) :
        ProviderError(providerId, detail ?: "Could not reach ${providerId.displayName}.", true)

    class Http(providerId: ProviderId, val code: Int, detail: String? = null) :
        ProviderError(providerId, detail ?: "${providerId.displayName} returned HTTP $code.", code >= 500)

    class Parsing(providerId: ProviderId, detail: String? = null) :
        ProviderError(providerId, detail ?: "Unexpected response format from ${providerId.displayName}.", false)
}

sealed class ProviderResult<out T> {
    data class Success<T>(val data: T) : ProviderResult<T>()
    data class Failure(val error: ProviderError) : ProviderResult<Nothing>()
}
