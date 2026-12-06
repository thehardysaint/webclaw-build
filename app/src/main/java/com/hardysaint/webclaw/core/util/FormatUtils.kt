package com.hardysaint.webclaw.core.util

import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

object FormatUtils {
    private val isoDurationRegex = Regex("^PT(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+(?:\\.\\d+)?)S)?$", RegexOption.IGNORE_CASE)
    private val unsafeFilenameChars = Regex("[^A-Za-z0-9._-]+")

    fun formatFileSize(bytes: Long?): String? {
        if (bytes == null || bytes <= 0L) return null
        if (bytes < 1024L) return "$bytes B"
        val exp = (ln(bytes.toDouble()) / ln(1024.0)).toInt().coerceAtMost(4)
        val unit = "KMGT"[exp - 1]
        val value = bytes / 1024.0.pow(exp.toDouble())
        return if (value >= 100) {
            String.format(Locale.US, "%.0f %sB", value, unit)
        } else {
            String.format(Locale.US, "%.1f %sB", value, unit)
        }
    }

    fun formatDuration(durationMs: Long?): String? {
        if (durationMs == null || durationMs <= 0L) return null
        val totalSeconds = durationMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun parseIso8601DurationMs(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        val match = isoDurationRegex.matchEntire(iso.trim()) ?: return null
        val hours = match.groupValues[1].toLongOrNull() ?: 0L
        val minutes = match.groupValues[2].toLongOrNull() ?: 0L
        val seconds = match.groupValues[3].toDoubleOrNull() ?: 0.0
        val totalMs = ((hours * 3600L + minutes * 60L) * 1000L) + (seconds * 1000.0).toLong()
        return totalMs.takeIf { it > 0L }
    }

    fun parseArchiveLengthToMs(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        trimmed.toDoubleOrNull()?.let { sec ->
            return (sec * 1000.0).toLong().takeIf { it > 0L }
        }
        val parts = trimmed.split(":")
        return when (parts.size) {
            2 -> {
                val m = parts[0].toLongOrNull() ?: return null
                val s = parts[1].toDoubleOrNull() ?: return null
                ((m * 60L) * 1000L + (s * 1000.0).toLong()).takeIf { it > 0L }
            }
            3 -> {
                val h = parts[0].toLongOrNull() ?: return null
                val m = parts[1].toLongOrNull() ?: return null
                val s = parts[2].toDoubleOrNull() ?: return null
                (((h * 3600L) + (m * 60L)) * 1000L + (s * 1000.0).toLong()).takeIf { it > 0L }
            }
            else -> null
        }
    }

    fun formatDateShort(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        val isoPrefix = Regex("^(\\d{4}-\\d{2}-\\d{2})").find(trimmed)?.groupValues?.get(1)
        if (isoPrefix != null) return isoPrefix
        val yearOnly = Regex("^(\\d{4})$").find(trimmed)?.groupValues?.get(1)
        if (yearOnly != null) return yearOnly
        return trimmed.take(32)
    }

    fun formatDimensions(width: Int?, height: Int?): String? {
        if (width == null || height == null || width <= 0 || height <= 0) return null
        return "$width × $height"
    }

    fun formatResolutionLabel(width: Int?, height: Int?): String? {
        if (width == null || height == null || width <= 0 || height <= 0) return null
        val maxDim = maxOf(width, height)
        val tier = when {
            maxDim >= 7680 -> "8K"
            maxDim >= 3840 -> "4K"
            maxDim >= 2560 -> "2K"
            maxDim >= 1920 -> "Full HD"
            maxDim >= 1280 -> "HD"
            else -> "SD"
        }
        val mp = (width.toLong() * height.toLong()) / 1_000_000.0
        return if (mp >= 1.0) {
            String.format(Locale.US, "%s · %.1f MP", tier, mp)
        } else {
            tier
        }
    }

    fun sanitizeFileName(rawTitle: String, extension: String?): String {
        val base = rawTitle
            .trim()
            .removePrefix("File:")
            .substringBeforeLast('.')
            .replace(unsafeFilenameChars, "_")
            .trim('_', '.')
            .take(64)
            .ifBlank { "webclaw_media" }
        val cleanExt = extension
            ?.trim()
            ?.trimStart('.')
            ?.lowercase(Locale.US)
            ?.filter { it.isLetterOrDigit() }
            ?.take(8)
            ?.ifBlank { null }
        return if (cleanExt != null) "$base.$cleanExt" else base
    }

    fun extensionFromMime(mime: String?): String? = when (mime?.lowercase(Locale.US)?.substringBefore(';')?.trim()) {
        "image/jpeg", "image/jpg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        "image/svg+xml" -> "svg"
        "image/avif" -> "avif"
        "image/tiff" -> "tiff"
        "video/mp4" -> "mp4"
        "video/webm" -> "webm"
        "video/ogg" -> "ogv"
        "video/quicktime" -> "mov"
        "application/pdf" -> "pdf"
        else -> null
    }
}
