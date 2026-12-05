package com.hardysaint.webclaw.data.provider.wikimedia

import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import java.net.URI

internal object WikimediaMapper {
    fun map(page: WikimediaPage): MediaItem? {
        val image = page.imageinfo?.firstOrNull() ?: return null
        val originalUrl = image.url?.takeIf(::isCommonsFileUrl) ?: return null
        val sourceUrl = page.fullurl?.takeIf(::isCommonsPageUrl) ?: return null
        val mime = image.mime?.lowercase()
        val metadata = image.extmetadata.orEmpty()

        return MediaItem(
            id = "wikimedia:${page.pageId}",
            providerId = "wikimedia",
            sourceId = page.pageId.toString(),
            title = page.title.removePrefix("File:").ifBlank { page.title },
            thumbnailUrl = image.thumburl?.takeIf(::isCommonsFileUrl) ?: originalUrl,
            mediaUrl = originalUrl,
            sourceUrl = sourceUrl,
            mediaType = when {
                mime == "image/gif" -> MediaType.GIF
                mime?.startsWith("video/") == true -> MediaType.VIDEO
                mime?.startsWith("image/") == true -> MediaType.IMAGE
                else -> MediaType.OTHER
            },
            description = metadata.value("ImageDescription"),
            creator = metadata.value("Artist") ?: metadata.value("Credit"),
            attribution = metadata.value("Attribution"),
            licenseName = metadata.value("LicenseShortName"),
            licenseUrl = metadata.value("LicenseUrl")?.takeIf(::isHttpsUrl),
            mimeType = image.mime,
            width = image.width,
            height = image.height,
            fileSizeBytes = image.size,
            publishedAt = image.timestamp ?: metadata.value("DateTimeOriginal"),
        )
    }

    private fun Map<String, WikimediaMetadataValue>.value(key: String): String? =
        this[key]?.value
            ?.replace(Regex("<[^>]*>"), " ")
            ?.replace("&nbsp;", " ", ignoreCase = true)
            ?.replace("&amp;", "&", ignoreCase = true)
            ?.replace("&quot;", "\"", ignoreCase = true)
            ?.replace("&#39;", "'", ignoreCase = true)
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.takeIf(String::isNotBlank)

    private fun isCommonsFileUrl(value: String): Boolean = isHttpsUrl(value, "upload.wikimedia.org")

    private fun isCommonsPageUrl(value: String): Boolean = isHttpsUrl(value, "commons.wikimedia.org")

    private fun isHttpsUrl(value: String): Boolean = runCatching {
        val uri = URI(value)
        uri.scheme?.equals("https", ignoreCase = true) == true && !uri.host.isNullOrBlank()
    }.getOrDefault(false)

    private fun isHttpsUrl(value: String, allowedHost: String): Boolean = runCatching {
        val uri = URI(value)
        uri.scheme?.equals("https", ignoreCase = true) == true &&
            uri.host?.equals(allowedHost, ignoreCase = true) == true
    }.getOrDefault(false)
}
