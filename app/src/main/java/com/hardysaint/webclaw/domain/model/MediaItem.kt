package com.hardysaint.webclaw.domain.model

enum class MediaType(val label: String) {
    IMAGE("Images"),
    VIDEO("Videos"),
    GIF("GIFs"),
    ANIMATION("Animations"),
    ILLUSTRATION("Illustrations"),
    WALLPAPER("Wallpapers"),
    OTHER("Other");

    val shortBadge: String
        get() = when (this) {
            IMAGE -> "IMG"
            VIDEO -> "VIDEO"
            GIF -> "GIF"
            ANIMATION -> "ANIM"
            ILLUSTRATION -> "ART"
            WALLPAPER -> "WALL"
            OTHER -> "FILE"
        }
}

enum class MediaOrientation(val label: String) {
    ANY("Any"),
    LANDSCAPE("Landscape"),
    PORTRAIT("Portrait"),
    SQUARE("Square")
}

enum class PlaybackMode {
    IMAGE_VIEWER,
    ANIMATED_IMAGE,
    IN_APP_VIDEO,
    EXTERNAL_ONLY,
    UNSUPPORTED
}

enum class DownloadPermission(val reason: String?) {
    ALLOWED(null),
    OPEN_SOURCE_REQUIRED("Download directly from the original platform to respect its terms."),
    RESTRICTED("This provider does not authorize direct file downloads.")
}

data class LicenseInfo(
    val shortName: String,
    val url: String? = null,
    val attributionText: String? = null,
    val requiresAttribution: Boolean = true
)

data class MediaItem(
    val id: String,
    val providerId: ProviderId,
    val externalId: String,
    val title: String,
    val description: String? = null,
    val mediaType: MediaType,
    val thumbnailUrl: String,
    val previewUrl: String? = null,
    val fullUrl: String? = null,
    val streamUrl: String? = null,
    val sourceUrl: String,
    val sourceDomain: String? = null,
    val author: String? = null,
    val authorUrl: String? = null,
    val publishedAt: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val durationMs: Long? = null,
    val fileSizeBytes: Long? = null,
    val mimeType: String? = null,
    val formatLabel: String? = null,
    val license: LicenseInfo? = null,
    val tags: List<String> = emptyList(),
    val playbackMode: PlaybackMode = PlaybackMode.IMAGE_VIEWER,
    val downloadPermission: DownloadPermission = DownloadPermission.ALLOWED,
    val detailsResolved: Boolean = false
) {
    val bestDisplayUrl: String
        get() = previewUrl?.takeIf { it.isNotBlank() }
            ?: fullUrl?.takeIf { it.isNotBlank() }
            ?: thumbnailUrl

    val bestDownloadUrl: String?
        get() = (streamUrl ?: fullUrl ?: previewUrl)?.takeIf {
            downloadPermission == DownloadPermission.ALLOWED && it.isNotBlank()
        }

    val aspectRatio: Float
        get() {
            val w = width
            val h = height
            if (w != null && h != null && w > 0 && h > 0) {
                return (w.toFloat() / h.toFloat()).coerceIn(0.45f, 2.2f)
            }
            return when (mediaType) {
                MediaType.VIDEO -> 16f / 9f
                MediaType.WALLPAPER -> 1.5f
                else -> 0.85f
            }
        }
}
