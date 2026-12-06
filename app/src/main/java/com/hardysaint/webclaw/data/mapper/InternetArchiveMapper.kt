package com.hardysaint.webclaw.data.mapper

import com.hardysaint.webclaw.core.util.FormatUtils
import com.hardysaint.webclaw.core.util.HtmlCleaner
import com.hardysaint.webclaw.core.util.MediaClassifier
import com.hardysaint.webclaw.core.util.UrlValidator
import com.hardysaint.webclaw.data.network.api.ArchiveDocDto
import com.hardysaint.webclaw.data.network.api.ArchiveMetadataResponseDto
import com.hardysaint.webclaw.domain.model.DownloadPermission
import com.hardysaint.webclaw.domain.model.LicenseInfo
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackMode
import com.hardysaint.webclaw.domain.model.ProviderId
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.net.URLEncoder
import java.util.Locale

object InternetArchiveMapper {

    fun mapDoc(doc: ArchiveDocDto): MediaItem? {
        val id = doc.identifier.trim().ifBlank { return null }
        val encodedId = encodePathSegment(id)
        val sourceUrl = "https://archive.org/details/$encodedId"
        val thumbUrl = "https://archive.org/services/img/$encodedId"

        val title = HtmlCleaner.stripHtml(extractFirstString(doc.title))?.ifBlank { null } ?: id
        val description = HtmlCleaner.stripHtml(extractFirstString(doc.description))
        val creator = extractStrings(doc.creator)
            .mapNotNull { HtmlCleaner.stripHtml(it) }
            .distinct()
            .take(3)
            .joinToString(", ")
            .ifBlank { null }
        val subjects = extractStrings(doc.subject)
            .flatMap { it.split(";", ",") }
            .map { it.trim() }
            .filter { it.length in 2..40 }
            .distinct()
            .take(8)
        val formats = extractStrings(doc.format).map { it.lowercase(Locale.US) }

        val archiveType = doc.mediatype?.lowercase(Locale.US)
        val isGif = formats.any { "animated gif" in it || it == "gif" }
        val isVideo = archiveType == "movies"
        val combinedText = "$title ${subjects.joinToString(" ")}".lowercase(Locale.US)

        val mediaType = when {
            isGif && !isVideo -> MediaType.GIF
            isVideo && ("animation" in combinedText || "cartoon" in combinedText) -> MediaType.ANIMATION
            isVideo -> MediaType.VIDEO
            "poster" in combinedText || "illustration" in combinedText || "drawing" in combinedText -> MediaType.ILLUSTRATION
            archiveType == "image" -> MediaType.IMAGE
            else -> MediaType.OTHER
        }

        val licenseUrl = UrlValidator.sanitizeHttpsUrl(doc.licenseurl)
        val rightsText = HtmlCleaner.stripHtml(extractFirstString(doc.rights))
        val licenseName = deriveLicenseLabel(licenseUrl, rightsText)
        val license = licenseName?.let {
            LicenseInfo(
                shortName = it,
                url = licenseUrl,
                attributionText = rightsText ?: creator?.let { c -> "$c · via Internet Archive" },
                requiresAttribution = !it.contains("Public Domain", ignoreCase = true) && !it.equals("CC0", ignoreCase = true)
            )
        }

        val playbackMode = when (mediaType) {
            MediaType.VIDEO, MediaType.ANIMATION -> PlaybackMode.IN_APP_VIDEO
            MediaType.GIF -> PlaybackMode.ANIMATED_IMAGE
            MediaType.IMAGE, MediaType.ILLUSTRATION, MediaType.WALLPAPER -> PlaybackMode.IMAGE_VIEWER
            MediaType.OTHER -> PlaybackMode.UNSUPPORTED
        }

        return MediaItem(
            id = "${ProviderId.INTERNET_ARCHIVE.id}:$id",
            providerId = ProviderId.INTERNET_ARCHIVE,
            externalId = id,
            title = title,
            description = description,
            mediaType = mediaType,
            thumbnailUrl = thumbUrl,
            previewUrl = thumbUrl,
            fullUrl = if (isVideo) thumbUrl else null,
            streamUrl = null,
            sourceUrl = sourceUrl,
            sourceDomain = "archive.org",
            author = creator,
            publishedAt = FormatUtils.formatDateShort(doc.date ?: doc.publicdate),
            fileSizeBytes = doc.itemSize?.takeIf { it > 0L },
            formatLabel = if (isVideo) "VIDEO" else if (isGif) "GIF" else "IMAGE",
            license = license,
            tags = subjects,
            playbackMode = playbackMode,
            downloadPermission = DownloadPermission.ALLOWED,
            detailsResolved = false
        )
    }

    fun enrichWithMetadata(existing: MediaItem?, identifier: String, response: ArchiveMetadataResponseDto): MediaItem? {
        val base = existing ?: response.metadata?.let { mapDoc(it.copy(identifier = it.identifier.ifBlank { identifier })) }
            ?: return null

        val encodedId = encodePathSegment(identifier)
        fun downloadUrlFor(fileName: String): String {
            val encodedPath = fileName.split("/").joinToString("/") { encodePathSegment(it) }
            return "https://archive.org/download/$encodedId/$encodedPath"
        }

        val files = response.files.filter { file ->
            file.name.isNotBlank() && !file.name.endsWith("_thumb.jpg", ignoreCase = true) &&
                !file.name.startsWith("__ia_thumb", ignoreCase = true)
        }

        val isVideoLike = base.mediaType == MediaType.VIDEO || base.mediaType == MediaType.ANIMATION
        if (isVideoLike) {
            val mp4Candidates = files.filter { f ->
                val l = f.name.lowercase(Locale.US)
                l.endsWith(".mp4") || l.endsWith(".m4v")
            }
            val playable = mp4Candidates.firstOrNull { f ->
                f.format?.contains("h.264", ignoreCase = true) == true &&
                    !f.name.lowercase(Locale.US).contains(".ia.")
            } ?: mp4Candidates.firstOrNull { f ->
                f.format?.contains("h.264", ignoreCase = true) == true ||
                    f.format?.contains("mpeg4", ignoreCase = true) == true
            } ?: mp4Candidates.firstOrNull()
                ?: files.firstOrNull { it.name.lowercase(Locale.US).endsWith(".webm") }

            val posterFile = response.files.firstOrNull { f ->
                val l = f.name.lowercase(Locale.US)
                (l.endsWith(".jpg") || l.endsWith(".jpeg") || l.endsWith(".png")) &&
                    (l == "__ia_thumb.jpg" || l.endsWith("_itemimage.jpg") || l.contains(".thumbs/"))
            } ?: files.firstOrNull { f ->
                val l = f.name.lowercase(Locale.US)
                l.endsWith(".jpg") || l.endsWith(".jpeg") || l.endsWith(".png")
            }
            val posterUrl = posterFile?.let { UrlValidator.sanitizeHttpsUrl(downloadUrlFor(it.name)) }

            val streamUrl = playable?.let { UrlValidator.sanitizeHttpsUrl(downloadUrlFor(it.name)) }
            val mime = playable?.name?.lowercase(Locale.US)?.let { name ->
                when {
                    name.endsWith(".mp4") || name.endsWith(".m4v") -> "video/mp4"
                    name.endsWith(".webm") -> "video/webm"
                    else -> "video/mp4"
                }
            }
            val durationMs = FormatUtils.parseArchiveLengthToMs(extractFirstString(playable?.length))
            val width = extractInt(playable?.width)
            val height = extractInt(playable?.height)
            val size = extractLong(playable?.size) ?: base.fileSizeBytes

            return base.copy(
                previewUrl = posterUrl ?: base.previewUrl,
                fullUrl = posterUrl ?: base.fullUrl,
                streamUrl = streamUrl,
                mimeType = mime ?: base.mimeType,
                formatLabel = MediaClassifier.displayFormatFromMime(mime, streamUrl) ?: base.formatLabel,
                durationMs = durationMs ?: base.durationMs,
                width = width ?: base.width,
                height = height ?: base.height,
                fileSizeBytes = size,
                playbackMode = if (streamUrl != null) PlaybackMode.IN_APP_VIDEO else PlaybackMode.EXTERNAL_ONLY,
                detailsResolved = true
            )
        } else {
            val imageFile = files.firstOrNull { it.name.lowercase(Locale.US).endsWith(".gif") && base.mediaType == MediaType.GIF }
                ?: files.firstOrNull { f ->
                    val l = f.name.lowercase(Locale.US)
                    f.source == "original" && (l.endsWith(".jpg") || l.endsWith(".jpeg") || l.endsWith(".png") || l.endsWith(".webp") || l.endsWith(".gif"))
                }
                ?: files.firstOrNull { f ->
                    val l = f.name.lowercase(Locale.US)
                    l.endsWith(".jpg") || l.endsWith(".jpeg") || l.endsWith(".png") || l.endsWith(".webp") || l.endsWith(".gif")
                }

            val fullUrl = imageFile?.let { UrlValidator.sanitizeHttpsUrl(downloadUrlFor(it.name)) }
            val lower = imageFile?.name?.lowercase(Locale.US).orEmpty()
            val mime = when {
                lower.endsWith(".gif") -> "image/gif"
                lower.endsWith(".png") -> "image/png"
                lower.endsWith(".webp") -> "image/webp"
                lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
                lower.endsWith(".svg") -> "image/svg+xml"
                else -> base.mimeType
            }
            val isGif = mime == "image/gif"
            return base.copy(
                previewUrl = fullUrl ?: base.previewUrl,
                fullUrl = fullUrl ?: base.fullUrl ?: base.thumbnailUrl,
                mimeType = mime,
                mediaType = if (isGif) MediaType.GIF else base.mediaType,
                formatLabel = MediaClassifier.displayFormatFromMime(mime, fullUrl) ?: base.formatLabel,
                width = extractInt(imageFile?.width) ?: base.width,
                height = extractInt(imageFile?.height) ?: base.height,
                fileSizeBytes = extractLong(imageFile?.size) ?: base.fileSizeBytes,
                playbackMode = if (isGif) PlaybackMode.ANIMATED_IMAGE else base.playbackMode,
                detailsResolved = true
            )
        }
    }

    internal fun extractStrings(element: JsonElement?): List<String> = when (element) {
        is JsonPrimitive -> element.contentOrNull?.takeIf { it.isNotBlank() }?.let(::listOf) ?: emptyList()
        is JsonArray -> element.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank) }
        else -> emptyList()
    }

    private fun extractFirstString(element: JsonElement?): String? = extractStrings(element).firstOrNull()

    private fun extractInt(element: JsonElement?): Int? =
        (element as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()?.toInt()?.takeIf { it > 0 }

    private fun extractLong(element: JsonElement?): Long? =
        (element as? JsonPrimitive)?.contentOrNull?.toLongOrNull()?.takeIf { it > 0L }

    private fun deriveLicenseLabel(licenseUrl: String?, rightsText: String?): String? {
        val url = licenseUrl?.lowercase(Locale.US).orEmpty()
        return when {
            "publicdomain/zero" in url -> "CC0"
            "publicdomain/mark" in url -> "Public Domain Mark"
            "licenses/by-nc-sa" in url -> "CC BY-NC-SA"
            "licenses/by-nc-nd" in url -> "CC BY-NC-ND"
            "licenses/by-nc" in url -> "CC BY-NC"
            "licenses/by-sa" in url -> "CC BY-SA"
            "licenses/by-nd" in url -> "CC BY-ND"
            "licenses/by" in url -> "CC BY"
            !rightsText.isNullOrBlank() -> rightsText.take(48)
            licenseUrl != null -> "See license URL"
            else -> null
        }
    }

    private fun encodePathSegment(segment: String): String =
        URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
}
