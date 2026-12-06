package com.hardysaint.webclaw.data.mapper

import com.hardysaint.webclaw.core.util.HtmlCleaner
import com.hardysaint.webclaw.core.util.UrlValidator
import com.hardysaint.webclaw.data.network.api.DailymotionVideoDto
import com.hardysaint.webclaw.domain.model.DownloadPermission
import com.hardysaint.webclaw.domain.model.LicenseInfo
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackMode
import com.hardysaint.webclaw.domain.model.ProviderId
import java.time.Instant

object DailymotionMapper {

    fun mapVideo(dto: DailymotionVideoDto): MediaItem? {
        val id = dto.id?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val title = dto.title?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val thumb480 = dto.thumbnail480Url?.let(UrlValidator::sanitizeHttpsUrl)
        val thumb720 = dto.thumbnail720Url?.let(UrlValidator::sanitizeHttpsUrl)
        val thumb = thumb480 ?: thumb720 ?: return null
        val preview = thumb720 ?: thumb
        val sourceUrl = dto.url?.let(UrlValidator::sanitizeHttpsUrl)
            ?: "https://www.dailymotion.com/video/$id"

        val ratio = dto.aspectRatio?.takeIf { it in 0.45f..2.5f } ?: (16f / 9f)
        val height = 720
        val width = (height * ratio).toInt().coerceIn(360, 1920)
        val published = dto.createdTime?.takeIf { it > 0L }?.let {
            runCatching { Instant.ofEpochSecond(it).toString() }.getOrNull()
        }
        val tags = buildList {
            dto.channel?.trim()?.takeIf { it.isNotBlank() }?.let(::add)
            dto.tags.mapNotNull { it.trim().takeIf { t -> t.isNotBlank() && t.length <= 32 } }.forEach(::add)
        }.distinct().take(8)

        return MediaItem(
            id = "${ProviderId.DAILYMOTION.id}:$id",
            providerId = ProviderId.DAILYMOTION,
            externalId = id,
            title = title,
            description = HtmlCleaner.stripHtml(dto.description)?.take(600),
            mediaType = MediaType.VIDEO,
            thumbnailUrl = thumb,
            previewUrl = preview,
            fullUrl = preview,
            streamUrl = null,
            sourceUrl = sourceUrl,
            sourceDomain = "dailymotion.com",
            author = dto.ownerScreenname?.trim()?.takeIf { it.isNotBlank() },
            authorUrl = dto.ownerUrl?.let(UrlValidator::sanitizeHttpsUrl),
            publishedAt = published,
            width = width,
            height = height,
            durationMs = dto.duration?.takeIf { it > 0L }?.times(1000L),
            formatLabel = "VIDEO",
            license = LicenseInfo(
                shortName = "Dailymotion Terms",
                url = "https://www.dailymotion.com/legal",
                attributionText = listOfNotNull(title, dto.ownerScreenname, "Dailymotion").joinToString(" · "),
                requiresAttribution = true
            ),
            tags = tags,
            playbackMode = PlaybackMode.EXTERNAL_ONLY,
            downloadPermission = DownloadPermission.OPEN_SOURCE_REQUIRED,
            detailsResolved = true
        )
    }
}
