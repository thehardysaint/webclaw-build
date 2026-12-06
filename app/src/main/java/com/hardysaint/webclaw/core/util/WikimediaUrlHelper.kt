package com.hardysaint.webclaw.core.util

import java.net.URI
import java.util.Locale

/**
 * Normalizes Wikimedia Commons image & thumbnail URLs for Wikimedia's 2026 thumbnail serving rules:
 * - Standard width ladder ($wgThumbnailSteps): 20, 40, 60, 120, 250, 330, 500, 960, 1280, 1920, 3840.
 *   Non-standard widths (e.g. 600px, 640px, 800px) are rejected with HTTP 400/429.
 * - Both `upload.wikimedia.org` and `thumb.wikimedia.org` serve thumbnails.
 * - Tracking query parameters (`?utm_source=...`) are stripped cleanly.
 */
object WikimediaUrlHelper {

    val STANDARD_THUMB_WIDTHS: IntArray = intArrayOf(
        20, 40, 60, 120, 250, 330, 500, 960, 1280, 1920, 3840
    )

    const val GRID_THUMB_WIDTH: Int = 500
    const val VIEWER_PREVIEW_WIDTH: Int = 1280

    private val wikimediaMediaHosts = setOf("upload.wikimedia.org", "thumb.wikimedia.org")
    private val thumbSegmentRegex = Regex("""(/[^/]*?)(\d+)px-([^/]+)$""")
    private val directRasterExts = setOf(".jpg", ".jpeg", ".png", ".webp")

    fun isWikimediaMediaHost(url: String?): Boolean {
        val domain = UrlValidator.extractDomain(url) ?: return false
        return domain in wikimediaMediaHosts
    }

    fun nearestStandardWidth(requested: Int): Int {
        if (requested <= STANDARD_THUMB_WIDTHS.first()) return STANDARD_THUMB_WIDTHS.first()
        for (step in STANDARD_THUMB_WIDTHS) {
            if (step >= requested) return step
        }
        return STANDARD_THUMB_WIDTHS.last()
    }

    /**
     * Strips Wikimedia tracking query parameters and snaps any non-standard `/thumb/.../<N>px-...`
     * segment onto the official `$wgThumbnailSteps` bucket list.
     */
    fun normalizeUrl(raw: String?): String? {
        val safe = UrlValidator.sanitizeHttpsUrl(raw) ?: return null
        if (!isWikimediaMediaHost(safe)) return safe
        val clean = UrlValidator.stripTrackingParams(safe)
        if ("/thumb/" !in clean) return clean

        val qIdx = clean.indexOf('?')
        val pathPart = if (qIdx >= 0) clean.substring(0, qIdx) else clean
        val queryPart = if (qIdx >= 0) clean.substring(qIdx) else ""

        val replaced = thumbSegmentRegex.replace(pathPart) { match ->
            val prefix = match.groupValues[1]
            val width = match.groupValues[2].toIntOrNull() ?: return@replace match.value
            val suffix = match.groupValues[3]
            val snapped = nearestStandardWidth(width)
            "$prefix${snapped}px-$suffix"
        }
        return replaced + queryPart
    }

    /**
     * Builds a direct standard-step Wikimedia thumbnail URL from an original `upload.wikimedia.org`
     * file URL. Used to bypass Openverse's thumbnail proxy (which hits 424/500 on Wikimedia assets)
     * and to produce fast 1280px viewer previews for huge multi-megabyte originals.
     */
    fun buildDirectThumbnailUrl(
        originalUrl: String?,
        targetWidth: Int = GRID_THUMB_WIDTH,
        originalWidth: Int? = null
    ): String? {
        val safe = UrlValidator.sanitizeHttpsUrl(originalUrl) ?: return null
        val clean = UrlValidator.stripTrackingParams(safe)
        val uri = try {
            URI(clean)
        } catch (_: Exception) {
            return null
        }
        val host = uri.host?.lowercase(Locale.US) ?: return null
        if (host != "upload.wikimedia.org") return null

        val rawPath = uri.rawPath ?: return null
        val snapped = nearestStandardWidth(targetWidth)

        if ("/thumb/" in rawPath) {
            return normalizeUrl(clean)
        }

        // Pattern: /wikipedia/<project>/<h1>/<h2>/<FileName>
        val match = Regex("""^(/wikipedia/[^/]+/)([0-9a-fA-F]/[0-9a-fA-F]{2}/)([^/]+)$""")
            .matchEntire(rawPath) ?: return null

        val projectPrefix = match.groupValues[1]
        val hashPrefix = match.groupValues[2]
        val fileName = match.groupValues[3]
        val lower = fileName.lowercase(Locale.US)

        return when {
            lower.endsWith(".svg") -> {
                "https://upload.wikimedia.org${projectPrefix}thumb/${hashPrefix}${fileName}/${snapped}px-${fileName}.png"
            }
            directRasterExts.any { lower.endsWith(it) } -> {
                // Wikimedia will not upscale small originals; load the original directly.
                if (originalWidth != null && originalWidth in 1..snapped) {
                    "https://upload.wikimedia.org$rawPath"
                } else {
                    "https://upload.wikimedia.org${projectPrefix}thumb/${hashPrefix}${fileName}/${snapped}px-${fileName}"
                }
            }
            else -> null
        }
    }
}
