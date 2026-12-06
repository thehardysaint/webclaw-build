package com.hardysaint.webclaw.data.mapper

import com.hardysaint.webclaw.core.util.UrlValidator
import com.hardysaint.webclaw.data.network.api.LemmyPostViewDto
import com.hardysaint.webclaw.domain.model.DownloadPermission
import com.hardysaint.webclaw.domain.model.LicenseInfo
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackMode
import com.hardysaint.webclaw.domain.model.ProviderId
import java.util.Locale

object LemmyMapper {

    private val imageExtensions = setOf(".jpg", ".jpeg", ".png", ".webp", ".avif")
    private val videoExtensions = setOf(".mp4", ".webm", ".m4v")

    fun mapPost(view: LemmyPostViewDto, instanceHost: String): MediaItem? {
        val post = view.post ?: return null
        if (post.nsfw || post.removed || post.deleted || view.community?.nsfw == true) return null
        val id = post.id ?: return null
        val title = post.name?.trim()?.takeIf { it.isNotBlank() } ?: return null

        val directUrl = post.url?.let(UrlValidator::sanitizeHttpsUrl)
        val thumbUrl = post.thumbnailUrl?.let(UrlValidator::sanitizeHttpsUrl)
        val pathLower = directUrl?.substringBefore('?')?.lowercase(Locale.US).orEmpty()
        val contentTypeLower = post.urlContentType?.lowercase(Locale.US).orEmpty()

        val isDirectGif = pathLower.endsWith(".gif") || contentTypeLower == "image/gif"
        val isDirectImage = imageExtensions.any { pathLower.endsWith(it) } ||
            (contentTypeLower.startsWith("image/") && !isDirectGif)
        val isDirectVideo = videoExtensions.any { pathLower.endsWith(it) } ||
            contentTypeLower.startsWith("video/")

        val thumb = thumbUrl ?: (if (isDirectImage || isDirectGif) directUrl else null) ?: return null
        val discussionUrl = post.apId?.let(UrlValidator::sanitizeHttpsUrl)
            ?: "https://$instanceHost/post/$id"

        val communityName = view.community?.name?.trim()?.takeIf { it.isNotBlank() }
        val communityBadge = communityName?.let { "!$it" }
        val creatorName = view.creator?.displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: view.creator?.name?.trim()?.takeIf { it.isNotBlank() }
        val authorLabel = listOfNotNull(creatorName, communityBadge).joinToString(" · ").ifBlank { instanceHost }

        val mediaType: MediaType
        val playbackMode: PlaybackMode
        val fullUrl: String
        val streamUrl: String?
        val formatLabel: String

        when {
            isDirectGif && directUrl != null -> {
                mediaType = MediaType.GIF
                playbackMode = PlaybackMode.ANIMATED_IMAGE
                fullUrl = directUrl
                streamUrl = null
                formatLabel = "GIF"
            }
            isDirectVideo && directUrl != null -> {
                mediaType = MediaType.VIDEO
                playbackMode = PlaybackMode.IN_APP_VIDEO
                fullUrl = thumb
                streamUrl = directUrl
                formatLabel = "VIDEO"
            }
            isDirectImage && directUrl != null -> {
                mediaType = MediaType.IMAGE
                playbackMode = PlaybackMode.IMAGE_VIEWER
                fullUrl = directUrl
                streamUrl = null
                formatLabel = "IMG"
            }
            else -> {
                // Visual link post with thumbnail (e.g., community-shared video or article)
                val looksLikeVideo = directUrl != null && (
                    directUrl.contains("youtube.com", true) ||
                        directUrl.contains("youtu.be", true) ||
                        directUrl.contains("vimeo.com", true) ||
                        directUrl.contains("dailymotion.com", true)
                    )
                if (!looksLikeVideo) return null
                mediaType = MediaType.VIDEO
                playbackMode = PlaybackMode.EXTERNAL_ONLY
                fullUrl = thumb
                streamUrl = null
                formatLabel = "LINK"
            }
        }

        val description = buildList {
            communityBadge?.let { add("Community: $it ($instanceHost)") }
            post.body?.trim()?.takeIf { it.isNotBlank() }?.let { add(it) }
        }.joinToString("\n\n").takeIf { it.isNotBlank() }?.take(600)

        return MediaItem(
            id = "${ProviderId.LEMMY.id}:${instanceHost}_$id",
            providerId = ProviderId.LEMMY,
            externalId = id.toString(),
            title = title,
            description = description,
            mediaType = mediaType,
            thumbnailUrl = thumb,
            previewUrl = if (isDirectImage || isDirectGif) fullUrl else thumb,
            fullUrl = fullUrl,
            streamUrl = streamUrl,
            sourceUrl = discussionUrl,
            sourceDomain = instanceHost,
            author = authorLabel,
            authorUrl = view.creator?.actorId?.let(UrlValidator::sanitizeHttpsUrl),
            publishedAt = post.published,
            formatLabel = formatLabel,
            license = LicenseInfo(
                shortName = "Lemmy Community Post",
                attributionText = "$authorLabel on $instanceHost",
                requiresAttribution = true
            ),
            tags = listOfNotNull(communityName, view.community?.title?.takeIf { it != communityName }).take(4),
            playbackMode = playbackMode,
            downloadPermission = DownloadPermission.OPEN_SOURCE_REQUIRED,
            detailsResolved = true
        )
    }
}
