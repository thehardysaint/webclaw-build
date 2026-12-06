package com.hardysaint.webclaw.data.mapper

import com.hardysaint.webclaw.core.util.HtmlCleaner
import com.hardysaint.webclaw.core.util.MediaClassifier
import com.hardysaint.webclaw.core.util.UrlValidator
import com.hardysaint.webclaw.core.util.WikimediaUrlHelper
import com.hardysaint.webclaw.data.network.api.OpenverseImageDto
import com.hardysaint.webclaw.domain.model.DownloadPermission
import com.hardysaint.webclaw.domain.model.LicenseInfo
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackMode
import com.hardysaint.webclaw.domain.model.ProviderId
import java.util.Locale

object OpenverseMapper {

    fun mapImage(dto: OpenverseImageDto, detailsResolved: Boolean = false): MediaItem? {
        val id = dto.id.trim().ifBlank { return null }
        val fullUrl = WikimediaUrlHelper.normalizeUrl(dto.url)
        val proxyThumb = UrlValidator.sanitizeHttpsUrl(dto.thumbnail)
        // Openverse's /v1/images/{id}/thumb/ proxy frequently returns HTTP 424/500 for Wikimedia-hosted
        // assets because it requests non-standard 600px widths. Bypass it with a standard 500px step.
        val directWikiThumb = WikimediaUrlHelper.buildDirectThumbnailUrl(
            originalUrl = fullUrl,
            targetWidth = WikimediaUrlHelper.GRID_THUMB_WIDTH,
            originalWidth = dto.width
        )
        val directWikiPreview = WikimediaUrlHelper.buildDirectThumbnailUrl(
            originalUrl = fullUrl,
            targetWidth = WikimediaUrlHelper.VIEWER_PREVIEW_WIDTH,
            originalWidth = dto.width
        )
        val thumbUrl = directWikiThumb ?: proxyThumb ?: fullUrl ?: return null
        val sourceUrl = UrlValidator.sanitizeHttpsUrl(dto.foreignLandingUrl) ?: fullUrl ?: return null

        val filetype = dto.filetype?.lowercase(Locale.US)?.trim()
        val mime = when (filetype) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "svg" -> "image/svg+xml"
            "avif" -> "image/avif"
            else -> null
        }

        val title = HtmlCleaner.stripHtml(dto.title)?.ifBlank { null } ?: "Untitled media"
        val tags = dto.tags.mapNotNull { it.name?.trim()?.takeIf(String::isNotBlank) }.distinct().take(10)

        val mediaType = when {
            filetype == "gif" -> MediaType.GIF
            dto.category.equals("illustration", ignoreCase = true) ||
                dto.category.equals("digitized_artwork", ignoreCase = true) ||
                filetype == "svg" -> MediaType.ILLUSTRATION
            else -> MediaClassifier.classifyFromMimeAndHints(
                mimeType = mime ?: "image/jpeg",
                title = title,
                width = dto.width,
                height = dto.height,
                tags = tags
            )
        }

        val licenseCode = dto.license?.trim()?.uppercase(Locale.US)?.takeIf { it.isNotBlank() }
        val licenseLabel = licenseCode?.let { code ->
            val version = dto.licenseVersion?.trim()?.takeIf { it.isNotBlank() }
            when (code) {
                "CC0" -> "CC0 ${version.orEmpty()}".trim()
                "PDM" -> "Public Domain Mark ${version.orEmpty()}".trim()
                else -> "CC $code ${version.orEmpty()}".trim()
            }
        }
        val license = licenseLabel?.let { label ->
            LicenseInfo(
                shortName = label,
                url = UrlValidator.sanitizeHttpsUrl(dto.licenseUrl),
                attributionText = HtmlCleaner.stripHtml(dto.attribution),
                requiresAttribution = licenseCode != "CC0" && licenseCode != "PDM"
            )
        }

        val originLabel = dto.source?.takeIf { it.isNotBlank() }
            ?: UrlValidator.extractDomain(sourceUrl)
            ?: "openverse.org"

        return MediaItem(
            id = "${ProviderId.OPENVERSE.id}:$id",
            providerId = ProviderId.OPENVERSE,
            externalId = id,
            title = title,
            mediaType = mediaType,
            thumbnailUrl = thumbUrl,
            previewUrl = when {
                filetype == "gif" -> fullUrl ?: thumbUrl
                directWikiPreview != null -> directWikiPreview
                proxyThumb != null && proxyThumb != thumbUrl -> proxyThumb
                else -> fullUrl ?: thumbUrl
            },
            fullUrl = fullUrl ?: thumbUrl,
            sourceUrl = sourceUrl,
            sourceDomain = originLabel,
            author = HtmlCleaner.stripHtml(dto.creator),
            authorUrl = UrlValidator.sanitizeHttpsUrl(dto.creatorUrl),
            width = dto.width?.takeIf { it > 0 },
            height = dto.height?.takeIf { it > 0 },
            fileSizeBytes = dto.filesize?.takeIf { it > 0L },
            mimeType = mime,
            formatLabel = filetype?.uppercase(Locale.US) ?: MediaClassifier.displayFormatFromMime(mime, fullUrl),
            license = license,
            tags = tags,
            playbackMode = if (filetype == "gif") PlaybackMode.ANIMATED_IMAGE else PlaybackMode.IMAGE_VIEWER,
            downloadPermission = DownloadPermission.ALLOWED,
            detailsResolved = detailsResolved
        )
    }
}
