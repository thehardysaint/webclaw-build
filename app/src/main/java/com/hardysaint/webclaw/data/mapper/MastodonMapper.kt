package com.hardysaint.webclaw.data.mapper

import com.hardysaint.webclaw.core.util.HtmlCleaner
import com.hardysaint.webclaw.core.util.UrlValidator
import com.hardysaint.webclaw.data.network.api.MastodonStatusDto
import com.hardysaint.webclaw.domain.model.DownloadPermission
import com.hardysaint.webclaw.domain.model.LicenseInfo
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackMode
import com.hardysaint.webclaw.domain.model.ProviderId
import java.util.Locale

object MastodonMapper {

    fun mapStatus(status: MastodonStatusDto, instanceHost: String): MediaItem? {
        if (status.sensitive || !status.spoilerText.isNullOrBlank()) return null
        val id = status.id?.takeIf { it.isNotBlank() } ?: return null
        val attachment = status.mediaAttachments.firstOrNull { att ->
            att.type?.lowercase(Locale.US) in setOf("image", "gifv", "video")
        } ?: return null

        val type = attachment.type?.lowercase(Locale.US) ?: return null
        val mediaUrl = (attachment.url ?: attachment.remoteUrl)?.let(UrlValidator::sanitizeHttpsUrl) ?: return null
        val previewUrl = attachment.previewUrl?.let(UrlValidator::sanitizeHttpsUrl)
            ?: if (type == "image") mediaUrl else return null
        val sourceUrl = (status.url ?: status.uri)?.let(UrlValidator::sanitizeHttpsUrl)
            ?: "https://$instanceHost/@${status.account?.username ?: "user"}/$id"

        val plainContent = HtmlCleaner.stripHtml(status.content).orEmpty()
        val alt = attachment.description?.trim()?.takeIf { it.isNotBlank() }
        val authorName = status.account?.displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: status.account?.acct?.let { "@$it" }
            ?: status.account?.username?.let { "@$it" }
            ?: instanceHost

        val titleRaw = plainContent.lineSequence().firstOrNull { it.isNotBlank() }?.trim()
            ?: alt?.lineSequence()?.firstOrNull { it.isNotBlank() }?.trim()
            ?: "Media by $authorName"
        val title = if (titleRaw.length > 96) titleRaw.take(93).trimEnd() + "…" else titleRaw

        val origMeta = attachment.meta?.original
        val width = origMeta?.width?.takeIf { it > 0 } ?: attachment.meta?.small?.width?.takeIf { it > 0 }
        val height = origMeta?.height?.takeIf { it > 0 } ?: attachment.meta?.small?.height?.takeIf { it > 0 }
        val durationMs = origMeta?.duration?.takeIf { it > 0.0 }?.times(1000.0)?.toLong()

        val pathLower = mediaUrl.substringBefore('?').lowercase(Locale.US)
        val isPlayableMp4 = pathLower.endsWith(".mp4") || pathLower.endsWith(".webm") || pathLower.endsWith(".m4v")

        val mediaType: MediaType
        val playbackMode: PlaybackMode
        val streamUrl: String?
        val formatLabel: String
        when (type) {
            "gifv" -> {
                mediaType = MediaType.ANIMATION
                playbackMode = if (isPlayableMp4) PlaybackMode.IN_APP_VIDEO else PlaybackMode.EXTERNAL_ONLY
                streamUrl = if (isPlayableMp4) mediaUrl else null
                formatLabel = "GIFV"
            }
            "video" -> {
                mediaType = MediaType.VIDEO
                playbackMode = if (isPlayableMp4) PlaybackMode.IN_APP_VIDEO else PlaybackMode.EXTERNAL_ONLY
                streamUrl = if (isPlayableMp4) mediaUrl else null
                formatLabel = "VIDEO"
            }
            else -> {
                val isGif = pathLower.endsWith(".gif")
                mediaType = if (isGif) MediaType.GIF else MediaType.IMAGE
                playbackMode = if (isGif) PlaybackMode.ANIMATED_IMAGE else PlaybackMode.IMAGE_VIEWER
                streamUrl = null
                formatLabel = if (isGif) "GIF" else if (status.mediaAttachments.size > 1) "${status.mediaAttachments.size} IMG" else "IMG"
            }
        }

        val description = buildList {
            if (plainContent.isNotBlank()) add(plainContent)
            if (!alt.isNullOrBlank() && alt != plainContent) add("Alt text: $alt")
            if (status.mediaAttachments.size > 1) {
                add("Post contains ${status.mediaAttachments.size} attachments on $instanceHost.")
            }
        }.joinToString("\n\n").takeIf { it.isNotBlank() }?.take(600)

        return MediaItem(
            id = "${ProviderId.MASTODON.id}:${instanceHost}_$id",
            providerId = ProviderId.MASTODON,
            externalId = id,
            title = title,
            description = description,
            mediaType = mediaType,
            thumbnailUrl = previewUrl,
            previewUrl = if (type == "image") mediaUrl else previewUrl,
            fullUrl = if (type == "image") mediaUrl else previewUrl,
            streamUrl = streamUrl,
            sourceUrl = sourceUrl,
            sourceDomain = instanceHost,
            author = authorName,
            authorUrl = status.account?.url?.let(UrlValidator::sanitizeHttpsUrl),
            publishedAt = status.createdAt,
            width = width,
            height = height,
            durationMs = durationMs,
            formatLabel = formatLabel,
            license = LicenseInfo(
                shortName = "Fediverse Post",
                attributionText = "$authorName · $instanceHost",
                requiresAttribution = true
            ),
            tags = status.tags.mapNotNull { it.name?.trim()?.takeIf { t -> t.isNotBlank() } }.distinct().take(6),
            playbackMode = playbackMode,
            downloadPermission = DownloadPermission.OPEN_SOURCE_REQUIRED,
            detailsResolved = true
        )
    }
}
