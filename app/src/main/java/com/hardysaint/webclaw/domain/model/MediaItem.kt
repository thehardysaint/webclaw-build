package com.hardysaint.webclaw.domain.model

import androidx.compose.runtime.Immutable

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

@Immutable
data class LicenseInfo(
    val shortName: String,
    val url: String? = null,
    val attributionText: String? = null,
    val requiresAttribution: Boolean = true
)

@Immutable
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

    /**
     * Ordered, deduplicated preview URLs for cards and list thumbnails.
     * Excludes direct video files so Coil never downloads huge video payloads for grid tiles.
     */
    fun imageCandidateUrls(preferAnimated: Boolean = false): List<String> {
        val raw = if (preferAnimated && mediaType == MediaType.GIF) {
            listOf(previewUrl, fullUrl, thumbnailUrl)
        } else {
            listOf(thumbnailUrl, previewUrl, fullUrl)
        }
        return raw.mapNotNull { candidate ->
            candidate?.trim()?.takeIf { url ->
                url.isNotBlank() && !com.hardysaint.webclaw.core.util.UrlValidator.isLikelyVideoFileUrl(url)
            }
        }.distinct()
    }

    /**
     * Ordered, deduplicated candidate URLs for the full-screen image viewer.
     * Respects [quality] (`DATA_SAVER` prefers thumbnails/previews, `HIGH` prefers originals up to
     * 16 MB, `AUTO` avoids multi-megabyte >8 MB originals on first load) while always keeping
     * [thumbnailUrl] as a guaranteed last-resort fallback.
     */
    fun viewerImageCandidateUrls(quality: PlaybackQuality = PlaybackQuality.AUTO): List<String> {
        val sizeBytes = fileSizeBytes ?: 0L
        val isSvg = mimeType == "image/svg+xml"
        val raw = when {
            isSvg -> listOf(previewUrl, thumbnailUrl, fullUrl)
            quality == PlaybackQuality.DATA_SAVER -> listOf(thumbnailUrl, previewUrl, fullUrl)
            quality == PlaybackQuality.HIGH -> {
                if (sizeBytes > 16_000_000L) listOf(previewUrl, fullUrl, thumbnailUrl)
                else listOf(fullUrl, previewUrl, thumbnailUrl)
            }
            sizeBytes > 8_000_000L -> listOf(previewUrl, thumbnailUrl, fullUrl)
            else -> listOf(fullUrl, previewUrl, thumbnailUrl)
        }
        return raw.mapNotNull { candidate ->
            candidate?.trim()?.takeIf { url ->
                url.isNotBlank() && !com.hardysaint.webclaw.core.util.UrlValidator.isLikelyVideoFileUrl(url)
            }
        }.distinct()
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
