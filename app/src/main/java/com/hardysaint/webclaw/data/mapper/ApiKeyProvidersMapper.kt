package com.hardysaint.webclaw.data.mapper

import com.hardysaint.webclaw.core.util.FormatUtils
import com.hardysaint.webclaw.core.util.HtmlCleaner
import com.hardysaint.webclaw.core.util.UrlValidator
import com.hardysaint.webclaw.data.network.api.GiphyGifDto
import com.hardysaint.webclaw.data.network.api.PixabayImageHitDto
import com.hardysaint.webclaw.data.network.api.PixabayVideoHitDto
import com.hardysaint.webclaw.data.network.api.UnsplashPhotoDto
import com.hardysaint.webclaw.data.network.api.YouTubeSearchItemDto
import com.hardysaint.webclaw.data.network.api.YouTubeVideoItemDto
import com.hardysaint.webclaw.domain.model.DownloadPermission
import com.hardysaint.webclaw.domain.model.LicenseInfo
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackMode
import com.hardysaint.webclaw.domain.model.ProviderId
import java.util.Locale

object UnsplashMapper {
    fun mapPhoto(dto: UnsplashPhotoDto, detailsResolved: Boolean = false): MediaItem? {
        val id = dto.id.trim().ifBlank { return null }
        val thumbUrl = UrlValidator.sanitizeHttpsUrl(dto.urls?.small ?: dto.urls?.thumb) ?: return null
        val previewUrl = UrlValidator.sanitizeHttpsUrl(dto.urls?.regular) ?: thumbUrl
        val fullUrl = UrlValidator.sanitizeHttpsUrl(dto.urls?.full ?: dto.urls?.regular) ?: previewUrl
        val sourceUrl = UrlValidator.sanitizeHttpsUrl(dto.links?.html) ?: "https://unsplash.com/photos/$id"

        val author = dto.user?.name?.takeIf { it.isNotBlank() } ?: dto.user?.username
        val title = (dto.description ?: dto.altDescription)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.replaceFirstChar { it.titlecase(Locale.US) }
            ?: author?.let { "Photo by $it" }
            ?: "Unsplash photo"

        val attribution = if (!author.isNullOrBlank()) {
            "Photo by $author on Unsplash"
        } else {
            "Photo on Unsplash"
        }

        val maxDim = maxOf(dto.width ?: 0, dto.height ?: 0)
        val mediaType = if (maxDim >= 3000 && title.lowercase(Locale.US).contains("wallpaper")) {
            MediaType.WALLPAPER
        } else {
            MediaType.IMAGE
        }

        return MediaItem(
            id = "${ProviderId.UNSPLASH.id}:$id",
            providerId = ProviderId.UNSPLASH,
            externalId = id,
            title = title.take(140),
            description = dto.description?.takeIf { it.isNotBlank() && it != title },
            mediaType = mediaType,
            thumbnailUrl = thumbUrl,
            previewUrl = previewUrl,
            fullUrl = fullUrl,
            sourceUrl = sourceUrl,
            sourceDomain = "unsplash.com",
            author = author,
            authorUrl = UrlValidator.sanitizeHttpsUrl(dto.user?.links?.html),
            publishedAt = FormatUtils.formatDateShort(dto.createdAt),
            width = dto.width?.takeIf { it > 0 },
            height = dto.height?.takeIf { it > 0 },
            mimeType = "image/jpeg",
            formatLabel = "JPG",
            license = LicenseInfo(
                shortName = "Unsplash License",
                url = "https://unsplash.com/license",
                attributionText = attribution,
                requiresAttribution = true
            ),
            tags = dto.tags.mapNotNull { it.title?.trim()?.takeIf(String::isNotBlank) }.distinct().take(10),
            playbackMode = PlaybackMode.IMAGE_VIEWER,
            downloadPermission = DownloadPermission.ALLOWED,
            detailsResolved = detailsResolved
        )
    }
}

object PixabayMapper {
    fun mapImage(dto: PixabayImageHitDto): MediaItem? {
        if (dto.id <= 0L) return null
        val thumbUrl = UrlValidator.sanitizeHttpsUrl(dto.webformatURL ?: dto.previewURL) ?: return null
        val fullUrl = UrlValidator.sanitizeHttpsUrl(dto.largeImageURL ?: dto.webformatURL) ?: thumbUrl
        val sourceUrl = UrlValidator.sanitizeHttpsUrl(dto.pageURL) ?: "https://pixabay.com/"

        val tags = dto.tags.orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(10)

        val title = tags.take(3).joinToString(", ")
            .replaceFirstChar { it.titlecase(Locale.US) }
            .ifBlank { "Pixabay image #${dto.id}" }

        val type = when (dto.type?.lowercase(Locale.US)) {
            "illustration", "vector/svg", "vector/ai" -> MediaType.ILLUSTRATION
            else -> MediaType.IMAGE
        }
        val externalId = "img_${dto.id}"

        return MediaItem(
            id = "${ProviderId.PIXABAY.id}:$externalId",
            providerId = ProviderId.PIXABAY,
            externalId = externalId,
            title = title,
            mediaType = type,
            thumbnailUrl = thumbUrl,
            previewUrl = thumbUrl,
            fullUrl = fullUrl,
            sourceUrl = sourceUrl,
            sourceDomain = "pixabay.com",
            author = dto.user?.takeIf { it.isNotBlank() },
            width = dto.imageWidth?.takeIf { it > 0 },
            height = dto.imageHeight?.takeIf { it > 0 },
            fileSizeBytes = dto.imageSize?.takeIf { it > 0L },
            mimeType = "image/jpeg",
            formatLabel = if (dto.type?.contains("svg", ignoreCase = true) == true) "SVG" else "JPG",
            license = LicenseInfo(
                shortName = "Pixabay Content License",
                url = "https://pixabay.com/service/license-summary/",
                attributionText = dto.user?.let { "Image by $it from Pixabay" } ?: "From Pixabay",
                requiresAttribution = false
            ),
            tags = tags,
            playbackMode = PlaybackMode.IMAGE_VIEWER,
            downloadPermission = DownloadPermission.ALLOWED,
            detailsResolved = true
        )
    }

    fun mapVideo(dto: PixabayVideoHitDto): MediaItem? {
        if (dto.id <= 0L) return null
        val chosen = dto.videos?.medium?.takeIf { !it.url.isNullOrBlank() }
            ?: dto.videos?.large?.takeIf { !it.url.isNullOrBlank() }
            ?: dto.videos?.small?.takeIf { !it.url.isNullOrBlank() }
            ?: dto.videos?.tiny
            ?: return null

        val streamUrl = UrlValidator.sanitizeHttpsUrl(chosen.url) ?: return null
        val thumbUrl = UrlValidator.sanitizeHttpsUrl(chosen.thumbnail)
            ?: UrlValidator.sanitizeHttpsUrl(dto.videos?.small?.thumbnail)
            ?: return null
        val sourceUrl = UrlValidator.sanitizeHttpsUrl(dto.pageURL) ?: "https://pixabay.com/"

        val tags = dto.tags.orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(10)

        val title = tags.take(3).joinToString(", ")
            .replaceFirstChar { it.titlecase(Locale.US) }
            .ifBlank { "Pixabay video #${dto.id}" }

        val externalId = "vid_${dto.id}"
        val isAnimation = dto.type.equals("animation", ignoreCase = true)

        return MediaItem(
            id = "${ProviderId.PIXABAY.id}:$externalId",
            providerId = ProviderId.PIXABAY,
            externalId = externalId,
            title = title,
            mediaType = if (isAnimation) MediaType.ANIMATION else MediaType.VIDEO,
            thumbnailUrl = thumbUrl,
            previewUrl = thumbUrl,
            fullUrl = thumbUrl,
            streamUrl = streamUrl,
            sourceUrl = sourceUrl,
            sourceDomain = "pixabay.com",
            author = dto.user?.takeIf { it.isNotBlank() },
            width = chosen.width?.takeIf { it > 0 },
            height = chosen.height?.takeIf { it > 0 },
            durationMs = dto.duration?.takeIf { it > 0 }?.let { it * 1000L },
            fileSizeBytes = chosen.size?.takeIf { it > 0L },
            mimeType = "video/mp4",
            formatLabel = "MP4",
            license = LicenseInfo(
                shortName = "Pixabay Content License",
                url = "https://pixabay.com/service/license-summary/",
                attributionText = dto.user?.let { "Video by $it from Pixabay" } ?: "From Pixabay",
                requiresAttribution = false
            ),
            tags = tags,
            playbackMode = PlaybackMode.IN_APP_VIDEO,
            downloadPermission = DownloadPermission.ALLOWED,
            detailsResolved = true
        )
    }
}

object GiphyMapper {
    fun mapGif(dto: GiphyGifDto): MediaItem? {
        val id = dto.id.trim().ifBlank { return null }
        val fixed = dto.images?.fixedWidth
        val original = dto.images?.original
        val preview = UrlValidator.sanitizeHttpsUrl(fixed?.webp ?: fixed?.url ?: original?.url) ?: return null
        val full = UrlValidator.sanitizeHttpsUrl(original?.url ?: fixed?.url) ?: preview
        val sourceUrl = UrlValidator.sanitizeHttpsUrl(dto.url) ?: "https://giphy.com/gifs/$id"

        val width = (original?.width ?: fixed?.width)?.toIntOrNull()?.takeIf { it > 0 }
        val height = (original?.height ?: fixed?.height)?.toIntOrNull()?.takeIf { it > 0 }
        val size = original?.size?.toLongOrNull()?.takeIf { it > 0L }
        val author = dto.user?.displayName?.takeIf { it.isNotBlank() }
            ?: dto.username?.takeIf { it.isNotBlank() }

        return MediaItem(
            id = "${ProviderId.GIPHY.id}:$id",
            providerId = ProviderId.GIPHY,
            externalId = id,
            title = dto.title?.trim()?.ifBlank { null } ?: "GIPHY GIF",
            mediaType = MediaType.GIF,
            thumbnailUrl = preview,
            previewUrl = preview,
            fullUrl = full,
            sourceUrl = sourceUrl,
            sourceDomain = "giphy.com",
            author = author,
            authorUrl = UrlValidator.sanitizeHttpsUrl(dto.user?.profileUrl),
            publishedAt = FormatUtils.formatDateShort(dto.importDatetime?.takeUnless { it.startsWith("1970") }),
            width = width,
            height = height,
            fileSizeBytes = size,
            mimeType = "image/gif",
            formatLabel = "GIF",
            license = LicenseInfo(
                shortName = "GIPHY Terms of Service",
                url = "https://support.giphy.com/hc/en-us/articles/360020027752",
                attributionText = "Powered by GIPHY",
                requiresAttribution = true
            ),
            playbackMode = PlaybackMode.ANIMATED_IMAGE,
            downloadPermission = DownloadPermission.OPEN_SOURCE_REQUIRED,
            detailsResolved = true
        )
    }
}

object YouTubeMapper {
    fun mapSearchItem(dto: YouTubeSearchItemDto, durationMs: Long? = null): MediaItem? {
        val videoId = dto.id?.videoId?.trim()?.ifBlank { return null } ?: return null
        val snippet = dto.snippet ?: return null
        return buildVideoItem(
            videoId = videoId,
            title = snippet.title,
            description = snippet.description,
            channelTitle = snippet.channelTitle,
            channelId = snippet.channelId,
            publishedAt = snippet.publishedAt,
            tags = snippet.tags,
            thumbUrl = snippet.thumbnails?.high?.url ?: snippet.thumbnails?.medium?.url,
            fullThumbUrl = snippet.thumbnails?.maxres?.url
                ?: snippet.thumbnails?.standard?.url
                ?: snippet.thumbnails?.high?.url,
            width = snippet.thumbnails?.high?.width ?: 1280,
            height = snippet.thumbnails?.high?.height ?: 720,
            durationMs = durationMs
        )
    }

    fun mapVideoItem(dto: YouTubeVideoItemDto): MediaItem? {
        val videoId = dto.id.trim().ifBlank { return null }
        val snippet = dto.snippet ?: return null
        val durationMs = FormatUtils.parseIso8601DurationMs(dto.contentDetails?.duration)
        return buildVideoItem(
            videoId = videoId,
            title = snippet.title,
            description = snippet.description,
            channelTitle = snippet.channelTitle,
            channelId = snippet.channelId,
            publishedAt = snippet.publishedAt,
            tags = snippet.tags,
            thumbUrl = snippet.thumbnails?.high?.url ?: snippet.thumbnails?.medium?.url,
            fullThumbUrl = snippet.thumbnails?.maxres?.url
                ?: snippet.thumbnails?.standard?.url
                ?: snippet.thumbnails?.high?.url,
            width = snippet.thumbnails?.maxres?.width ?: snippet.thumbnails?.high?.width ?: 1280,
            height = snippet.thumbnails?.maxres?.height ?: snippet.thumbnails?.high?.height ?: 720,
            durationMs = durationMs,
            detailsResolved = true
        )
    }

    private fun buildVideoItem(
        videoId: String,
        title: String?,
        description: String?,
        channelTitle: String?,
        channelId: String?,
        publishedAt: String?,
        tags: List<String>,
        thumbUrl: String?,
        fullThumbUrl: String?,
        width: Int?,
        height: Int?,
        durationMs: Long?,
        detailsResolved: Boolean = false
    ): MediaItem? {
        val safeThumb = UrlValidator.sanitizeHttpsUrl(thumbUrl) ?: return null
        val safeFull = UrlValidator.sanitizeHttpsUrl(fullThumbUrl) ?: safeThumb
        val watchUrl = "https://www.youtube.com/watch?v=$videoId"
        val channelUrl = channelId?.takeIf { it.isNotBlank() }?.let { "https://www.youtube.com/channel/$it" }

        return MediaItem(
            id = "${ProviderId.YOUTUBE.id}:$videoId",
            providerId = ProviderId.YOUTUBE,
            externalId = videoId,
            title = HtmlCleaner.decodeBasicEntities(title.orEmpty()).trim().ifBlank { "YouTube video" },
            description = description?.trim()?.takeIf { it.isNotBlank() },
            mediaType = MediaType.VIDEO,
            thumbnailUrl = safeThumb,
            previewUrl = safeFull,
            fullUrl = safeFull,
            streamUrl = null, // Never extract protected YouTube streams
            sourceUrl = watchUrl,
            sourceDomain = "youtube.com",
            author = channelTitle?.takeIf { it.isNotBlank() },
            authorUrl = channelUrl,
            publishedAt = FormatUtils.formatDateShort(publishedAt),
            width = width,
            height = height,
            durationMs = durationMs,
            formatLabel = "YOUTUBE",
            license = LicenseInfo(
                shortName = "YouTube Terms of Service",
                url = "https://www.youtube.com/t/terms",
                attributionText = channelTitle?.let { "Video by $it on YouTube" } ?: "Watch on YouTube",
                requiresAttribution = true
            ),
            tags = tags.distinct().take(10),
            playbackMode = PlaybackMode.EXTERNAL_ONLY,
            downloadPermission = DownloadPermission.OPEN_SOURCE_REQUIRED,
            detailsResolved = detailsResolved
        )
    }
}
