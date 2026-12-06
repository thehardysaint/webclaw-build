package com.hardysaint.webclaw.data.mapper

import com.hardysaint.webclaw.core.util.FormatUtils
import com.hardysaint.webclaw.core.util.HtmlCleaner
import com.hardysaint.webclaw.core.util.MediaClassifier
import com.hardysaint.webclaw.core.util.UrlValidator
import com.hardysaint.webclaw.data.network.api.NasaItemDto
import com.hardysaint.webclaw.domain.model.DownloadPermission
import com.hardysaint.webclaw.domain.model.LicenseInfo
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackMode
import com.hardysaint.webclaw.domain.model.ProviderId
import java.net.URLEncoder
import java.util.Locale

object NasaMapper {

    fun mapItem(dto: NasaItemDto): MediaItem? {
        val data = dto.data.firstOrNull() ?: return null
        val nasaId = data.nasaId.trim().ifBlank { return null }
        val rawMediaType = data.mediaType?.lowercase(Locale.US) ?: return null
        if (rawMediaType != "image" && rawMediaType != "video") return null

        val previewLink = dto.links.firstOrNull { it.rel == "preview" && it.render == "image" }
            ?: dto.links.firstOrNull { it.render == "image" }
            ?: dto.links.firstOrNull { !it.href.isNullOrBlank() }
        val thumbUrl = UrlValidator.sanitizeHttpsUrl(previewLink?.href) ?: return null

        val canonicalLink = dto.links.firstOrNull { it.rel == "canonical" }
        val fullUrl = UrlValidator.sanitizeHttpsUrl(canonicalLink?.href)

        val encodedId = URLEncoder.encode(nasaId, "UTF-8").replace("+", "%20")
        val sourceUrl = "https://images.nasa.gov/details/$encodedId"

        val title = HtmlCleaner.stripHtml(data.title)?.ifBlank { null } ?: nasaId
        val description = HtmlCleaner.stripHtml(data.description ?: data.description508)
        val author = data.photographer?.takeIf { it.isNotBlank() }
            ?: data.secondaryCreator?.takeIf { it.isNotBlank() }
            ?: data.center?.takeIf { it.isNotBlank() }?.let { "NASA / $it" }
            ?: "NASA"
        val tags = data.keywords
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(10)

        val isVideo = rawMediaType == "video"
        val lowerTitle = title.lowercase(Locale.US)
        val mediaType = when {
            isVideo && ("animation" in lowerTitle || "simulation" in lowerTitle) -> MediaType.ANIMATION
            isVideo -> MediaType.VIDEO
            "illustration" in lowerTitle || "artist" in lowerTitle -> MediaType.ILLUSTRATION
            else -> MediaType.IMAGE
        }

        val mime = if (isVideo) "video/mp4" else "image/jpeg"

        return MediaItem(
            id = "${ProviderId.NASA.id}:$nasaId",
            providerId = ProviderId.NASA,
            externalId = nasaId,
            title = title,
            description = description,
            mediaType = mediaType,
            thumbnailUrl = thumbUrl,
            previewUrl = thumbUrl,
            fullUrl = if (isVideo) thumbUrl else (fullUrl ?: thumbUrl),
            streamUrl = null,
            sourceUrl = sourceUrl,
            sourceDomain = "images.nasa.gov",
            author = author,
            publishedAt = FormatUtils.formatDateShort(data.dateCreated),
            width = previewLink?.width?.takeIf { it > 0 },
            height = previewLink?.height?.takeIf { it > 0 },
            fileSizeBytes = previewLink?.size?.takeIf { it > 0L },
            mimeType = mime,
            formatLabel = if (isVideo) "MP4" else MediaClassifier.displayFormatFromMime(mime, fullUrl ?: thumbUrl),
            license = LicenseInfo(
                shortName = "NASA Media Guidelines",
                url = "https://www.nasa.gov/nasa-brand-center/images-and-media/",
                attributionText = "Credit: $author · Public NASA Archive",
                requiresAttribution = true
            ),
            tags = tags,
            playbackMode = if (isVideo) PlaybackMode.IN_APP_VIDEO else PlaybackMode.IMAGE_VIEWER,
            downloadPermission = DownloadPermission.ALLOWED,
            detailsResolved = false
        )
    }

    fun enrichWithAssetUrls(item: MediaItem, rawHrefs: List<String>): MediaItem {
        val safeUrls = rawHrefs.mapNotNull { raw ->
            val encoded = raw.replace(" ", "%20")
            UrlValidator.sanitizeHttpsUrl(encoded)
        }
        if (safeUrls.isEmpty()) return item.copy(detailsResolved = true)

        return if (item.mediaType == MediaType.VIDEO || item.mediaType == MediaType.ANIMATION) {
            val mp4s = safeUrls.filter { it.lowercase(Locale.US).endsWith(".mp4") }
            val bestVideo = mp4s.firstOrNull { "~medium.mp4" in it.lowercase(Locale.US) }
                ?: mp4s.firstOrNull { "~mobile.mp4" in it.lowercase(Locale.US) }
                ?: mp4s.firstOrNull { "~orig.mp4" in it.lowercase(Locale.US) }
                ?: mp4s.firstOrNull { "~large.mp4" in it.lowercase(Locale.US) }
                ?: mp4s.firstOrNull()
                ?: safeUrls.firstOrNull { it.lowercase(Locale.US).endsWith(".webm") }

            val bestPoster = safeUrls.firstOrNull { "~large.jpg" in it.lowercase(Locale.US) }
                ?: safeUrls.firstOrNull { "~medium.jpg" in it.lowercase(Locale.US) }
                ?: safeUrls.firstOrNull { it.lowercase(Locale.US).endsWith(".jpg") }

            val resolvedMime = when {
                bestVideo?.lowercase(Locale.US)?.endsWith(".webm") == true -> "video/webm"
                bestVideo != null -> "video/mp4"
                else -> item.mimeType
            }

            item.copy(
                streamUrl = bestVideo ?: item.streamUrl,
                previewUrl = bestPoster ?: item.previewUrl,
                fullUrl = bestPoster ?: item.fullUrl,
                mimeType = resolvedMime,
                formatLabel = MediaClassifier.displayFormatFromMime(resolvedMime, bestVideo) ?: item.formatLabel,
                playbackMode = if (bestVideo != null) PlaybackMode.IN_APP_VIDEO else PlaybackMode.EXTERNAL_ONLY,
                detailsResolved = true
            )
        } else {
            val images = safeUrls.filter { url ->
                val l = url.lowercase(Locale.US)
                l.endsWith(".jpg") || l.endsWith(".jpeg") || l.endsWith(".png") || l.endsWith(".webp") || l.endsWith(".gif")
            }
            val preview = images.firstOrNull { "~large." in it.lowercase(Locale.US) }
                ?: images.firstOrNull { "~medium." in it.lowercase(Locale.US) }
                ?: images.firstOrNull()
            val original = images.firstOrNull { "~orig." in it.lowercase(Locale.US) }
                ?: images.firstOrNull { "~large." in it.lowercase(Locale.US) }
                ?: preview
            val isGif = original?.lowercase(Locale.US)?.endsWith(".gif") == true
            val resolvedMime = when {
                isGif -> "image/gif"
                original?.lowercase(Locale.US)?.endsWith(".png") == true -> "image/png"
                original?.lowercase(Locale.US)?.endsWith(".webp") == true -> "image/webp"
                else -> "image/jpeg"
            }

            item.copy(
                previewUrl = preview ?: item.previewUrl,
                fullUrl = original ?: item.fullUrl,
                mediaType = if (isGif) MediaType.GIF else item.mediaType,
                mimeType = resolvedMime,
                formatLabel = MediaClassifier.displayFormatFromMime(resolvedMime, original) ?: item.formatLabel,
                playbackMode = if (isGif) PlaybackMode.ANIMATED_IMAGE else item.playbackMode,
                detailsResolved = true
            )
        }
    }
}
