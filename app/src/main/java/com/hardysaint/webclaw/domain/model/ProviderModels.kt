package com.hardysaint.webclaw.domain.model

enum class ProviderId(
    val id: String,
    val displayName: String,
    val shortName: String,
    val baseUrl: String,
    val requiresApiKey: Boolean,
    val apiKeyPropertyName: String? = null,
    val apiDocsUrl: String
) {
    WIKIMEDIA(
        id = "wikimedia",
        displayName = "Wikimedia Commons",
        shortName = "Wikimedia",
        baseUrl = "https://commons.wikimedia.org",
        requiresApiKey = false,
        apiDocsUrl = "https://www.mediawiki.org/wiki/API:Main_page"
    ),
    NASA(
        id = "nasa",
        displayName = "NASA Images",
        shortName = "NASA",
        baseUrl = "https://images.nasa.gov",
        requiresApiKey = false,
        apiDocsUrl = "https://images.nasa.gov/docs/images.nasa.gov_api_docs.pdf"
    ),
    INTERNET_ARCHIVE(
        id = "internet_archive",
        displayName = "Internet Archive",
        shortName = "Archive",
        baseUrl = "https://archive.org",
        requiresApiKey = false,
        apiDocsUrl = "https://archive.org/developers/"
    ),
    OPENVERSE(
        id = "openverse",
        displayName = "Openverse",
        shortName = "Openverse",
        baseUrl = "https://openverse.org",
        requiresApiKey = false,
        apiDocsUrl = "https://api.openverse.org/v1/"
    ),
    CLEVELAND_ART(
        id = "cleveland_art",
        displayName = "Cleveland Museum of Art",
        shortName = "Cleveland Art",
        baseUrl = "https://www.clevelandart.org/art/collection/search",
        requiresApiKey = false,
        apiDocsUrl = "https://openaccess-api.clevelandart.org/"
    ),
    UNSPLASH(
        id = "unsplash",
        displayName = "Unsplash",
        shortName = "Unsplash",
        baseUrl = "https://unsplash.com",
        requiresApiKey = true,
        apiKeyPropertyName = "UNSPLASH_ACCESS_KEY",
        apiDocsUrl = "https://unsplash.com/developers"
    ),
    PIXABAY(
        id = "pixabay",
        displayName = "Pixabay",
        shortName = "Pixabay",
        baseUrl = "https://pixabay.com",
        requiresApiKey = true,
        apiKeyPropertyName = "PIXABAY_API_KEY",
        apiDocsUrl = "https://pixabay.com/api/docs/"
    ),
    GIPHY(
        id = "giphy",
        displayName = "GIPHY",
        shortName = "GIPHY",
        baseUrl = "https://giphy.com",
        requiresApiKey = true,
        apiKeyPropertyName = "GIPHY_API_KEY",
        apiDocsUrl = "https://developers.giphy.com/"
    ),
    YOUTUBE(
        id = "youtube",
        displayName = "YouTube",
        shortName = "YouTube",
        baseUrl = "https://www.youtube.com",
        requiresApiKey = true,
        apiKeyPropertyName = "YOUTUBE_API_KEY",
        apiDocsUrl = "https://developers.google.com/youtube/v3"
    );

    companion object {
        fun fromId(raw: String): ProviderId? = entries.firstOrNull { it.id.equals(raw, ignoreCase = true) }

        val defaultEnabledIds: Set<ProviderId> = setOf(
            WIKIMEDIA,
            NASA,
            INTERNET_ARCHIVE,
            OPENVERSE,
            CLEVELAND_ART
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
    REQUIRES_API_KEY("API key needed"),
    DISABLED("Disabled")
}

data class ProviderInfo(
    val id: ProviderId,
    val description: String,
    val supportedMediaTypes: Set<MediaType>,
    val capabilities: Set<ProviderCapability>,
    val status: ProviderStatus,
    val licenseSummary: String,
    val playbackNote: String? = null
)

sealed class ProviderError(
    val providerId: ProviderId,
    val message: String,
    val isRetryable: Boolean
) {
    class MissingApiKey(providerId: ProviderId) :
        ProviderError(providerId, "${providerId.displayName} requires an API key (${providerId.apiKeyPropertyName})", false)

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
