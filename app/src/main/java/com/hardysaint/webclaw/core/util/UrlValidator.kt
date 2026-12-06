package com.hardysaint.webclaw.core.util

import java.net.URI
import java.util.Locale

object UrlValidator {
    private val allowedSchemes = setOf("https", "http")

    fun isSafeExternalUrl(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        return try {
            val uri = URI(raw.trim())
            val scheme = uri.scheme?.lowercase(Locale.US) ?: return false
            scheme in allowedSchemes && !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    fun sanitizeHttpsUrl(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        val normalized = when {
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.substring(7)
            else -> trimmed
        }
        return if (isSafeExternalUrl(normalized)) normalized else null
    }

    fun normalizeForDeduplication(raw: String?): String? {
        val safe = sanitizeHttpsUrl(raw) ?: return null
        return try {
            val uri = URI(safe)
            val host = uri.host?.lowercase(Locale.US)?.removePrefix("www.") ?: return null
            val path = uri.path?.trimEnd('/') ?: ""
            "$host$path"
        } catch (_: Exception) {
            null
        }
    }

    fun extractDomain(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return try {
            URI(raw.trim()).host?.lowercase(Locale.US)?.removePrefix("www.")
        } catch (_: Exception) {
            null
        }
    }
}
