package com.hardysaint.webclaw.data.mapper

import com.hardysaint.webclaw.core.util.HtmlCleaner
import com.hardysaint.webclaw.core.util.UrlValidator
import com.hardysaint.webclaw.data.network.api.PeerTubeVideoDto
import com.hardysaint.webclaw.domain.model.DownloadPermission
import com.hardysaint.webclaw.domain.model.LicenseInfo
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackMode
import com.hardysaint.webclaw.domain.model.ProviderId

object PeerTubeMapper {

    fun mapVideo(dto: PeerTubeVideoDto): MediaItem? {
        if (dto.nsfw) return null
        val externalId = dto.uuid?.takeIf { it.isNotBlank() }
            ?: dto.shortUUID?.takeIf { it.isNotBlank() }
            ?: dto.id?.toString()
            ?: return null
        val title = dto.name?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val host = dto.channel?.host?.takeIf { it.isNotBlank() }
            ?: dto.account?.host?.takeIf { it.isNotBlank() }

        val thumb = resolveUrl(dto.thumbnailUrl, dto.thumbnailPath, host)
            ?: resolveUrl(dto.previewUrl, dto.previewPath, host)
            ?: return null
        val preview = resolveUrl(dto.previewUrl, dto.previewPath, host) ?: thumb

        val sourceUrl = dto.url?.let(UrlValidator::sanitizeHttpsUrl)
            ?: host?.let { UrlValidator.sanitizeHttpsUrl("https://$it/w/${dto.shortUUID ?: externalId}") }
            ?: return null

        val author = dto.channel?.displayName?.takeIf { it.isNotBlank() }
            ?: dto.account?.displayName?.takeIf { it.isNotBlank() }
            ?: dto.channel?.name
            ?: dto.account?.name
        val description = HtmlCleaner.stripHtml(dto.description ?: dto.truncatedDescription)?.take(600)
        val licenseLabel = dto.licence?.label?.trim()?.takeIf { it.isNotBlank() && !it.equals("Unknown", true) }
        val durationMs = dto.duration?.takeIf { it > 0L }?.times(1000L)

        val tags = buildList {
            dto.category?.label?.trim()?.takeIf { it.isNotBlank() }?.let(::add)
            dto.tags.mapNotNull { it.trim().takeIf { t -> t.isNotBlank() && t.length <= 32 } }.forEach(::add)
            host?.let(::add)
        }.distinct().take(8)

        return MediaItem(
            id = "${ProviderId.PEERTUBE.id}:$externalId",
            providerId = ProviderId.PEERTUBE,
            externalId = externalId,
            title = title,
            description = description,
            mediaType = MediaType.VIDEO,
            thumbnailUrl = thumb,
            previewUrl = preview,
            fullUrl = preview,
            streamUrl = null,
            sourceUrl = sourceUrl,
            sourceDomain = host ?: "sepiasearch.org",
            author = author,
            authorUrl = (dto.channel?.url ?: dto.account?.url)?.let(UrlValidator::sanitizeHttpsUrl),
            publishedAt = dto.originallyPublishedAt ?: dto.publishedAt,
            width = 1280,
            height = 720,
            durationMs = durationMs,
            formatLabel = "VIDEO",
            license = LicenseInfo(
                shortName = licenseLabel ?: "PeerTube Instance License",
                attributionText = listOfNotNull(title, author, host).joinToString(" · "),
                requiresAttribution = true
            ),
            tags = tags,
            playbackMode = PlaybackMode.EXTERNAL_ONLY,
            downloadPermission = DownloadPermission.OPEN_SOURCE_REQUIRED,
            detailsResolved = true
        )
    }

    private fun resolveUrl(direct: String?, path: String?, host: String?): String? {
        direct?.let(UrlValidator::sanitizeHttpsUrl)?.let { return it }
        if (path.isNullOrBlank() || host.isNullOrBlank()) return null
        val normalizedPath = if (path.startsWith("/")) path else "/$path"
        return UrlValidator.sanitizeHttpsUrl("https://$host$normalizedPath")
    }
}
