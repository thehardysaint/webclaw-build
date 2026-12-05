package com.hardysaint.webclaw.domain.model

/** Provider-neutral description of a public media result. Nullable fields are only
 * populated when a source actually returns that metadata. */
data class MediaItem(
    val id: String,
    val providerId: String,
    val sourceId: String,
    val title: String,
    val thumbnailUrl: String,
    val mediaUrl: String,
    val sourceUrl: String,
    val mediaType: MediaType,
    val description: String? = null,
    val creator: String? = null,
    val attribution: String? = null,
    val licenseName: String? = null,
    val licenseUrl: String? = null,
    val mimeType: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val fileSizeBytes: Long? = null,
    val publishedAt: String? = null,
)

enum class MediaType(val label: String) {
    IMAGE("Image"),
    GIF("GIF"),
    VIDEO("Video"),
    ANIMATION("Animation"),
    OTHER("File"),
}

enum class MediaFilter(val label: String) {
    ALL("All"),
    IMAGES("Images"),
    VIDEOS("Videos"),
    GIFS("GIFs"),
    ANIMATIONS("Animations"),
    ILLUSTRATIONS("Illustrations"),
    WALLPAPERS("Wallpapers"),
    OTHER("Other"),
}

enum class MediaSort(val label: String) {
    RELEVANCE("Relevance"),
    RECENT("Recently uploaded"),
    RANDOM("Random"),
}

data class ProviderIssue(
    val providerId: String,
    val providerName: String,
    val message: String,
)

data class ProviderPage(
    val items: List<MediaItem>,
    val nextPageToken: String? = null,
)

data class MediaSearchPage(
    val items: List<MediaItem>,
    val nextPageToken: String? = null,
    val providerIssues: List<ProviderIssue> = emptyList(),
)

data class MediaCollection(
    val id: String,
    val name: String,
    val description: String? = null,
    val createdAt: Long,
    val mediaCount: Int = 0,
)
