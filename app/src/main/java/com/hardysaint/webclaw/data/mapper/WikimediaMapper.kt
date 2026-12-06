package com.hardysaint.webclaw.data.mapper

import com.hardysaint.webclaw.core.util.FormatUtils
import com.hardysaint.webclaw.core.util.HtmlCleaner
import com.hardysaint.webclaw.core.util.MediaClassifier
import com.hardysaint.webclaw.core.util.UrlValidator
import com.hardysaint.webclaw.core.util.WikimediaUrlHelper
import com.hardysaint.webclaw.data.network.api.WikimediaPageDto
import com.hardysaint.webclaw.domain.model.DownloadPermission
import com.hardysaint.webclaw.domain.model.LicenseInfo
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackMode
import com.hardysaint.webclaw.domain.model.ProviderId
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.util.Locale

object WikimediaMapper {

    private val excludedMimes = setOf(
        "audio/ogg",
        "audio/mpeg",
        "audio/flac",
        "audio/wav",
        "audio/midi",
        "audio/webm",
        "application/ogg"
    )

    fun mapPage(page: WikimediaPageDto, detailsResolved: Boolean = false): MediaItem? {
        if (page.missing) return null
        val info = page.imageinfo?.firstOrNull() ?: return null
        val mime = info.mime?.lowercase(Locale.US)?.trim()
        if (mime != null && (mime.startsWith("audio/") || mime in excludedMimes)) return null

        val rawFileUrl = WikimediaUrlHelper.normalizeUrl(info.url)
        val thumbUrl = WikimediaUrlHelper.normalizeUrl(info.thumburl)
            ?: rawFileUrl?.takeIf { mime?.startsWith("image/") == true }
                ?.let { WikimediaUrlHelper.buildDirectThumbnailUrl(it, WikimediaUrlHelper.GRID_THUMB_WIDTH, info.width) ?: it }
            ?: return null

        val sourceUrl = UrlValidator.sanitizeHttpsUrl(info.descriptionurl)
            ?: UrlValidator.sanitizeHttpsUrl(info.descriptionshorturl)
            ?: rawFileUrl
            ?: return null

        val ext = info.extmetadata.orEmpty()
        fun meta(key: String): String? {
            val primitive = ext[key]?.value as? JsonPrimitive ?: return null
            return primitive.contentOrNull
        }

        val cleanTitle = HtmlCleaner.stripHtml(meta("ObjectName"))
            ?.takeIf { it.length in 2..160 }
            ?: page.title
                .removePrefix("File:")
                .substringBeforeLast('.')
                .replace('_', ' ')
                .trim()
                .ifBlank { page.title }

        val description = HtmlCleaner.stripHtml(meta("ImageDescription"))
        val artist = HtmlCleaner.stripHtml(meta("Artist"))
            ?: info.user?.takeIf { it.isNotBlank() }
        val licenseShort = HtmlCleaner.stripHtml(meta("LicenseShortName"))
            ?: HtmlCleaner.stripHtml(meta("UsageTerms"))
        val licenseUrl = UrlValidator.sanitizeHttpsUrl(meta("LicenseUrl"))
        val attributionRequired = meta("AttributionRequired")
            ?.equals("false", ignoreCase = true) != true
        val creditText = HtmlCleaner.stripHtml(meta("Attribution"))
            ?: HtmlCleaner.stripHtml(meta("Credit"))
        val published = FormatUtils.formatDateShort(
            HtmlCleaner.stripHtml(meta("DateTimeOriginal")) ?: info.timestamp
        )

        val categories = page.categories
            .orEmpty()
            .mapNotNull { cat ->
                cat.title.removePrefix("Category:").trim().takeIf { it.isNotBlank() && it.length <= 42 }
            }
            .distinct()
            .take(8)

        val durationMs = info.duration?.takeIf { it > 0.0 }?.let { (it * 1000.0).toLong() }
        val mediaType = MediaClassifier.classifyFromMimeAndHints(
            mimeType = mime,
            title = cleanTitle,
            width = info.width,
            height = info.height,
            durationMs = durationMs,
            tags = categories
        )

        val isTheoraVideo = mime == "video/ogg" ||
            rawFileUrl?.substringBefore('?')?.lowercase(Locale.US)?.endsWith(".ogv") == true

        val playbackMode = when {
            mime == "image/gif" -> PlaybackMode.ANIMATED_IMAGE
            mime == "image/webp" && mediaType == MediaType.ANIMATION -> PlaybackMode.ANIMATED_IMAGE
            // Android Media3 cannot decode Ogg Theora (.ogv) natively without an external FFmpeg decoder.
            mime?.startsWith("video/") == true && isTheoraVideo -> PlaybackMode.EXTERNAL_ONLY
            mime?.startsWith("video/") == true && rawFileUrl != null -> PlaybackMode.IN_APP_VIDEO
            mime == "image/svg+xml" || mime?.startsWith("image/") == true -> PlaybackMode.IMAGE_VIEWER
            else -> PlaybackMode.UNSUPPORTED
        }

        val isRestricted = meta("Copyrighted")?.equals("true", ignoreCase = true) == true &&
            licenseShort?.contains("fair use", ignoreCase = true) == true

        val externalId = page.title.ifBlank { page.pageid?.toString() ?: return null }
        val licenseInfo = licenseShort?.let { name ->
            LicenseInfo(
                shortName = name,
                url = licenseUrl,
                attributionText = creditText ?: buildAttribution(artist, name),
                requiresAttribution = attributionRequired && !name.contains("Public domain", ignoreCase = true) && !name.equals("CC0", ignoreCase = true)
            )
        }

        val previewUrl = when {
            mime == "image/gif" -> rawFileUrl ?: thumbUrl
            mime == "image/svg+xml" -> thumbUrl
            mime?.startsWith("video/") == true -> thumbUrl
            else -> WikimediaUrlHelper.buildDirectThumbnailUrl(
                originalUrl = rawFileUrl,
                targetWidth = WikimediaUrlHelper.VIEWER_PREVIEW_WIDTH,
                originalWidth = info.width
            ) ?: thumbUrl
        }

        return MediaItem(
            id = "${ProviderId.WIKIMEDIA.id}:$externalId",
            providerId = ProviderId.WIKIMEDIA,
            externalId = externalId,
            title = cleanTitle,
            description = description,
            mediaType = mediaType,
            thumbnailUrl = thumbUrl,
            previewUrl = previewUrl,
            fullUrl = if (mime?.startsWith("video/") == true && !isTheoraVideo) thumbUrl else (rawFileUrl ?: thumbUrl),
            streamUrl = if (playbackMode == PlaybackMode.IN_APP_VIDEO) rawFileUrl else null,
            sourceUrl = sourceUrl,
            sourceDomain = "commons.wikimedia.org",
            author = artist,
            publishedAt = published,
            width = info.width?.takeIf { it > 0 },
            height = info.height?.takeIf { it > 0 },
            durationMs = durationMs,
            fileSizeBytes = info.size?.takeIf { it > 0L },
            mimeType = mime,
            formatLabel = MediaClassifier.displayFormatFromMime(mime, rawFileUrl),
            license = licenseInfo,
            tags = categories,
            playbackMode = playbackMode,
            downloadPermission = if (isRestricted) DownloadPermission.OPEN_SOURCE_REQUIRED else DownloadPermission.ALLOWED,
            detailsResolved = detailsResolved
        )
    }

    private fun buildAttribution(author: String?, license: String): String {
        return if (!author.isNullOrBlank()) {
            "$author · $license · via Wikimedia Commons"
        } else {
            "$license · via Wikimedia Commons"
        }
    }
}
