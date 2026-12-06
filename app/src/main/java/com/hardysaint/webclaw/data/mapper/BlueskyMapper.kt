package com.hardysaint.webclaw.data.mapper

import com.hardysaint.webclaw.core.util.UrlValidator
import com.hardysaint.webclaw.data.network.api.BlueskyPostDto
import com.hardysaint.webclaw.domain.model.DownloadPermission
import com.hardysaint.webclaw.domain.model.LicenseInfo
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackMode
import com.hardysaint.webclaw.domain.model.ProviderId
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

object BlueskyMapper {

    private val sensitiveLabels = setOf("porn", "sexual", "nudity", "graphic-media", "gore", "nsfw")
    private val hashtagRegex = Regex("#([A-Za-z0-9_]{2,28})")

    fun mapPost(post: BlueskyPostDto): MediaItem? {
        if (post.labels.any { it.value?.lowercase() in sensitiveLabels }) return null
        val uri = post.uri?.takeIf { it.startsWith("at://") } ?: return null
        val rkey = uri.substringAfterLast('/').takeIf { it.isNotBlank() } ?: return null
        val authorDid = post.author?.did?.takeIf { it.isNotBlank() }
            ?: uri.removePrefix("at://").substringBefore('/').takeIf { it.isNotBlank() }
            ?: return null
        val rawHandle = post.author?.handle?.takeIf { it.isNotBlank() && it != "handle.invalid" }
        val profileSegment = rawHandle ?: authorDid
        val postUrl = "https://bsky.app/profile/$profileSegment/post/$rkey"
        val authorDisplay = post.author?.displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: rawHandle?.let { "@$it" }
            ?: authorDid

        val embed = unwrapMediaEmbed(post.embed) ?: return null
        val embedType = embed.stringField("\$type") ?: return null

        val postText = post.record?.text?.trim().orEmpty()
        val hashtags = hashtagRegex.findAll(postText).map { it.groupValues[1] }.distinct().take(6).toList()
        val externalId = post.cid?.takeIf { it.isNotBlank() } ?: "${authorDid.takeLast(12)}_$rkey"
        val publishedAt = post.record?.createdAt ?: post.indexedAt

        return when {
            embedType.startsWith("app.bsky.embed.images") -> {
                val images = embed["images"] as? JsonArray ?: return null
                val first = images.firstOrNull() as? JsonObject ?: return null
                val thumb = first.stringField("thumb")?.let(UrlValidator::sanitizeHttpsUrl) ?: return null
                val full = first.stringField("fullsize")?.let(UrlValidator::sanitizeHttpsUrl) ?: thumb
                val alt = first.stringField("alt")?.trim()?.takeIf { it.isNotBlank() }
                val aspect = first["aspectRatio"] as? JsonObject
                val width = aspect?.intField("width")?.takeIf { it > 0 }
                val height = aspect?.intField("height")?.takeIf { it > 0 }
                val title = deriveTitle(postText, alt, authorDisplay)
                val description = buildDescription(postText, alt, images.size)

                MediaItem(
                    id = "${ProviderId.BLUESKY.id}:$externalId",
                    providerId = ProviderId.BLUESKY,
                    externalId = externalId,
                    title = title,
                    description = description,
                    mediaType = MediaType.IMAGE,
                    thumbnailUrl = thumb,
                    previewUrl = full,
                    fullUrl = full,
                    streamUrl = null,
                    sourceUrl = postUrl,
                    sourceDomain = "bsky.app",
                    author = authorDisplay,
                    authorUrl = "https://bsky.app/profile/$profileSegment",
                    publishedAt = publishedAt,
                    width = width,
                    height = height,
                    formatLabel = if (images.size > 1) "${images.size} IMG" else "IMG",
                    license = LicenseInfo(
                        shortName = "Bluesky Post",
                        url = "https://bsky.social/about/support/tos",
                        attributionText = "$authorDisplay on Bluesky",
                        requiresAttribution = true
                    ),
                    tags = hashtags,
                    playbackMode = PlaybackMode.IMAGE_VIEWER,
                    downloadPermission = DownloadPermission.OPEN_SOURCE_REQUIRED,
                    detailsResolved = true
                )
            }

            embedType.startsWith("app.bsky.embed.video") -> {
                val thumb = embed.stringField("thumbnail")?.let(UrlValidator::sanitizeHttpsUrl) ?: return null
                val alt = embed.stringField("alt")?.trim()?.takeIf { it.isNotBlank() }
                val aspect = embed["aspectRatio"] as? JsonObject
                val width = aspect?.intField("width")?.takeIf { it > 0 } ?: 1280
                val height = aspect?.intField("height")?.takeIf { it > 0 } ?: 720
                val title = deriveTitle(postText, alt, authorDisplay)

                MediaItem(
                    id = "${ProviderId.BLUESKY.id}:$externalId",
                    providerId = ProviderId.BLUESKY,
                    externalId = externalId,
                    title = title,
                    description = buildDescription(postText, alt, 1),
                    mediaType = MediaType.VIDEO,
                    thumbnailUrl = thumb,
                    previewUrl = thumb,
                    fullUrl = thumb,
                    streamUrl = null,
                    sourceUrl = postUrl,
                    sourceDomain = "bsky.app",
                    author = authorDisplay,
                    authorUrl = "https://bsky.app/profile/$profileSegment",
                    publishedAt = publishedAt,
                    width = width,
                    height = height,
                    formatLabel = "VIDEO",
                    license = LicenseInfo(
                        shortName = "Bluesky Video",
                        url = "https://bsky.social/about/support/tos",
                        attributionText = "$authorDisplay on Bluesky",
                        requiresAttribution = true
                    ),
                    tags = hashtags,
                    playbackMode = PlaybackMode.EXTERNAL_ONLY,
                    downloadPermission = DownloadPermission.OPEN_SOURCE_REQUIRED,
                    detailsResolved = true
                )
            }

            embedType.startsWith("app.bsky.embed.external") -> {
                val ext = embed["external"] as? JsonObject ?: return null
                val extUri = ext.stringField("uri")?.let(UrlValidator::sanitizeHttpsUrl) ?: return null
                val isGif = extUri.contains("media.tenor.com", ignoreCase = true) ||
                    extUri.substringBefore('?').endsWith(".gif", ignoreCase = true)
                if (!isGif) return null
                val thumb = ext.stringField("thumb")?.let(UrlValidator::sanitizeHttpsUrl) ?: extUri
                val extTitle = ext.stringField("title")?.trim()?.takeIf { it.isNotBlank() }
                MediaItem(
                    id = "${ProviderId.BLUESKY.id}:$externalId",
                    providerId = ProviderId.BLUESKY,
                    externalId = externalId,
                    title = deriveTitle(postText, extTitle, authorDisplay),
                    description = postText.takeIf { it.isNotBlank() }?.take(500),
                    mediaType = MediaType.GIF,
                    thumbnailUrl = thumb,
                    previewUrl = extUri,
                    fullUrl = extUri,
                    streamUrl = null,
                    sourceUrl = postUrl,
                    sourceDomain = "bsky.app",
                    author = authorDisplay,
                    authorUrl = "https://bsky.app/profile/$profileSegment",
                    publishedAt = publishedAt,
                    formatLabel = "GIF",
                    license = LicenseInfo(
                        shortName = "Bluesky Post",
                        url = "https://bsky.social/about/support/tos",
                        attributionText = "$authorDisplay on Bluesky",
                        requiresAttribution = true
                    ),
                    tags = hashtags,
                    playbackMode = PlaybackMode.ANIMATED_IMAGE,
                    downloadPermission = DownloadPermission.OPEN_SOURCE_REQUIRED,
                    detailsResolved = true
                )
            }

            else -> null
        }
    }

    private fun unwrapMediaEmbed(embed: JsonObject?): JsonObject? {
        if (embed == null) return null
        val type = embed.stringField("\$type") ?: return null
        return if (type.startsWith("app.bsky.embed.recordWithMedia")) {
            embed["media"] as? JsonObject
        } else {
            embed
        }
    }

    private fun deriveTitle(postText: String, alt: String?, author: String): String {
        val candidate = postText.lineSequence().firstOrNull { it.isNotBlank() }?.trim()
            ?: alt?.lineSequence()?.firstOrNull { it.isNotBlank() }?.trim()
            ?: "Post by $author"
        return if (candidate.length > 96) candidate.take(93).trimEnd() + "…" else candidate
    }

    private fun buildDescription(postText: String, alt: String?, imageCount: Int): String? {
        val parts = buildList {
            if (postText.isNotBlank()) add(postText)
            if (!alt.isNullOrBlank() && alt != postText) add("Alt text: $alt")
            if (imageCount > 1) add("Gallery with $imageCount images — open post on Bluesky to view all.")
        }
        return parts.joinToString("\n\n").takeIf { it.isNotBlank() }?.take(600)
    }

    private fun JsonObject.stringField(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.intField(key: String): Int? =
        (this[key] as? JsonPrimitive)?.intOrNull
}
