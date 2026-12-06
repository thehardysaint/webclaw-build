package com.hardysaint.webclaw.data.mapper

import com.hardysaint.webclaw.core.util.HtmlCleaner
import com.hardysaint.webclaw.core.util.UrlValidator
import com.hardysaint.webclaw.data.network.api.ClevelandArtworkDto
import com.hardysaint.webclaw.domain.model.DownloadPermission
import com.hardysaint.webclaw.domain.model.LicenseInfo
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackMode
import com.hardysaint.webclaw.domain.model.ProviderId
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.util.Locale

object ClevelandArtMapper {

    private val illustrationKeywords = setOf(
        "painting", "drawing", "print", "watercolor", "etching", "lithograph",
        "woodcut", "engraving", "manuscript", "calligraphy", "miniature",
        "poster", "pastel", "screenprint", "monotype", "bound volume"
    )

    fun mapArtwork(dto: ClevelandArtworkDto, detailsResolved: Boolean = true): MediaItem? {
        // Strictly honor per-image reuse flag — only serve images flagged CC0.
        if (!dto.shareLicenseStatus.equals("CC0", ignoreCase = true)) return null

        val numericId = dto.id ?: return null
        val web = dto.images?.web
        val print = dto.images?.print
        val webUrl = UrlValidator.sanitizeHttpsUrl(web?.url)
        val printUrl = UrlValidator.sanitizeHttpsUrl(print?.url)
        val thumbUrl = webUrl ?: printUrl ?: return null

        val externalId = numericId.toString()
        val sourceUrl = UrlValidator.sanitizeHttpsUrl(dto.url)
            ?: "https://www.clevelandart.org/art/${dto.accessionNumber ?: externalId}"

        val title = HtmlCleaner.stripHtml(dto.title)?.ifBlank { null } ?: "Untitled Artwork"

        val description = buildList {
            HtmlCleaner.stripHtml(dto.wallDescription)?.takeIf { it.isNotBlank() }?.let(::add)
            if (isEmpty()) {
                HtmlCleaner.stripHtml(dto.tombstone)?.takeIf { it.isNotBlank() }?.let(::add)
            }
            HtmlCleaner.stripHtml(dto.technique)?.takeIf { it.isNotBlank() && none { d -> it in d } }
                ?.let { add("Medium: $it") }
        }.joinToString("\n\n").ifBlank { null }

        val author = dto.creators
            .mapNotNull { creator ->
                HtmlCleaner.stripHtml(creator.description)
                    ?.substringBefore('(')
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
            }
            .distinct()
            .take(3)
            .joinToString(", ")
            .ifBlank {
                dto.culture.firstOrNull()?.trim()?.takeIf { it.isNotBlank() }
            }

        val typeLower = dto.type?.lowercase(Locale.US).orEmpty()
        val isIllustration = illustrationKeywords.any { it in typeLower }
        val mediaType = when {
            "photograph" in typeLower -> MediaType.IMAGE
            isIllustration -> MediaType.ILLUSTRATION
            else -> MediaType.IMAGE
        }

        val primaryDim = print ?: web
        val width = primaryDim?.width.asPositiveInt() ?: web?.width.asPositiveInt()
        val height = primaryDim?.height.asPositiveInt() ?: web?.height.asPositiveInt()
        val fileSize = (print ?: web)?.filesize.asPositiveLong()

        val tags = buildList {
            dto.type?.trim()?.takeIf { it.isNotBlank() }?.let(::add)
            dto.department?.trim()?.takeIf { it.isNotBlank() && it.length <= 40 }?.let(::add)
            dto.culture.mapNotNull { it.trim().takeIf { c -> c.isNotBlank() && c.length <= 36 } }.forEach(::add)
        }.distinct().take(8)

        val attribution = buildString {
            append(title)
            if (!author.isNullOrBlank()) append(" — ").append(author)
            dto.creationDate?.trim()?.takeIf { it.isNotBlank() }?.let { append(" (").append(it).append(")") }
            append(" · The Cleveland Museum of Art Open Access (CC0 1.0)")
        }

        return MediaItem(
            id = "${ProviderId.CLEVELAND_ART.id}:$externalId",
            providerId = ProviderId.CLEVELAND_ART,
            externalId = externalId,
            title = title,
            description = description,
            mediaType = mediaType,
            thumbnailUrl = thumbUrl,
            previewUrl = webUrl ?: printUrl,
            fullUrl = printUrl ?: webUrl,
            streamUrl = null,
            sourceUrl = sourceUrl,
            sourceDomain = "clevelandart.org",
            author = author,
            publishedAt = dto.creationDate?.trim()?.takeIf { it.isNotBlank() && it.length <= 32 },
            width = width,
            height = height,
            fileSizeBytes = fileSize,
            mimeType = "image/jpeg",
            formatLabel = "JPG",
            license = LicenseInfo(
                shortName = "CC0 1.0",
                url = "https://creativecommons.org/publicdomain/zero/1.0/",
                attributionText = attribution,
                requiresAttribution = false
            ),
            tags = tags,
            playbackMode = PlaybackMode.IMAGE_VIEWER,
            downloadPermission = DownloadPermission.ALLOWED,
            detailsResolved = detailsResolved
        )
    }

    private fun JsonPrimitive?.asPositiveInt(): Int? =
        this?.contentOrNull?.trim()?.toIntOrNull()?.takeIf { it > 0 }

    private fun JsonPrimitive?.asPositiveLong(): Long? =
        this?.contentOrNull?.trim()?.toLongOrNull()?.takeIf { it > 0L }
}
