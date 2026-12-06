package com.hardysaint.webclaw.core.util

import com.hardysaint.webclaw.domain.model.AspectRatioFilter
import com.hardysaint.webclaw.domain.model.MediaOrientation
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.ResolutionFilter
import java.util.Locale
import kotlin.math.abs

object MediaClassifier {
    fun computeAspectRatio(width: Int?, height: Int?): Float? {
        if (width == null || height == null || width <= 0 || height <= 0) return null
        return width.toFloat() / height.toFloat()
    }

    fun orientationOf(width: Int?, height: Int?): MediaOrientation {
        val ratio = computeAspectRatio(width, height) ?: return MediaOrientation.ANY
        return when {
            ratio > 1.12f -> MediaOrientation.LANDSCAPE
            ratio < 0.88f -> MediaOrientation.PORTRAIT
            else -> MediaOrientation.SQUARE
        }
    }

    fun matchesResolution(width: Int?, height: Int?, filter: ResolutionFilter): Boolean {
        if (filter == ResolutionFilter.ANY) return true
        if (width == null || height == null || width <= 0 || height <= 0) return false
        val maxDim = maxOf(width, height)
        return when (filter) {
            ResolutionFilter.ANY -> true
            ResolutionFilter.HD -> maxDim >= 1280
            ResolutionFilter.FULL_HD -> maxDim >= 1920
            ResolutionFilter.ULTRA_HD -> maxDim >= 3840
        }
    }

    fun matchesAspectRatio(width: Int?, height: Int?, filter: AspectRatioFilter): Boolean {
        if (filter == AspectRatioFilter.ANY) return true
        val ratio = computeAspectRatio(width, height) ?: return false
        return when (filter) {
            AspectRatioFilter.ANY -> true
            AspectRatioFilter.SQUARE_1_1 -> abs(ratio - 1f) <= 0.14f
            AspectRatioFilter.CLASSIC_4_3 -> abs(ratio - (4f / 3f)) <= 0.14f
            AspectRatioFilter.WIDE_16_9 -> abs(ratio - (16f / 9f)) <= 0.2f
            AspectRatioFilter.PORTRAIT_9_16 -> abs(ratio - (9f / 16f)) <= 0.16f
            AspectRatioFilter.ULTRAWIDE -> ratio >= 2.1f
        }
    }

    fun classifyFromMimeAndHints(
        mimeType: String?,
        title: String? = null,
        width: Int? = null,
        height: Int? = null,
        durationMs: Long? = null,
        tags: List<String> = emptyList()
    ): MediaType {
        val mime = mimeType?.lowercase(Locale.US)?.substringBefore(';')?.trim().orEmpty()
        val combinedText = buildString {
            append(title.orEmpty().lowercase(Locale.US))
            append(' ')
            tags.forEach { append(it.lowercase(Locale.US)).append(' ') }
        }

        return when {
            mime == "image/gif" -> MediaType.GIF
            mime.startsWith("video/") -> {
                if ("animation" in combinedText || "animated" in combinedText || "cartoon" in combinedText) {
                    MediaType.ANIMATION
                } else {
                    MediaType.VIDEO
                }
            }
            mime == "image/svg+xml" -> MediaType.ILLUSTRATION
            mime == "application/pdf" || mime.startsWith("application/") -> MediaType.OTHER
            mime.startsWith("image/") -> {
                val maxDim = maxOf(width ?: 0, height ?: 0)
                when {
                    "wallpaper" in combinedText || "background" in combinedText -> MediaType.WALLPAPER
                    "illustration" in combinedText || "vector" in combinedText ||
                        "drawing" in combinedText || "painting" in combinedText ||
                        "artwork" in combinedText || "engraving" in combinedText -> MediaType.ILLUSTRATION
                    "animated" in combinedText && mime == "image/webp" -> MediaType.ANIMATION
                    durationMs != null && durationMs > 0L -> MediaType.ANIMATION
                    maxDim >= 2560 && ("panorama" in combinedText || "landscape" in combinedText) -> MediaType.WALLPAPER
                    else -> MediaType.IMAGE
                }
            }
            else -> MediaType.OTHER
        }
    }

    fun displayFormatFromMime(mimeType: String?, fallbackUrl: String? = null): String? {
        val ext = FormatUtils.extensionFromMime(mimeType)
        if (ext != null) return ext.uppercase(Locale.US)
        val fromUrl = fallbackUrl
            ?.substringBefore('?')
            ?.substringBefore('#')
            ?.substringAfterLast('.', "")
            ?.takeIf { it.length in 2..5 && it.all(Char::isLetterOrDigit) }
        return fromUrl?.uppercase(Locale.US)
    }
}
