package com.hardysaint.webclaw.core.util

import java.net.URI
import java.util.Locale

object UrlValidator {
    private val allowedSchemes = setOf("https", "http")
    private val videoExtensions = setOf(".mp4", ".m4v", ".webm", ".ogv", ".ogg", ".mov", ".avi", ".mkv", ".mpeg", ".mpg")
    private val trackingParams = setOf("utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content")

    fun isSafeExternalUrl(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        val prepared = encodeUnsafeChars(raw.trim())
        return try {
            val uri = URI(prepared)
            val scheme = uri.scheme?.lowercase(Locale.US) ?: return false
            scheme in allowedSchemes && !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    fun sanitizeHttpsUrl(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim().replace("\r", "").replace("\n", "").replace("\t", "")
        val schemeFixed = when {
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.substring(7)
            else -> trimmed
        }
        val encoded = encodeUnsafeChars(schemeFixed)
        return try {
            val uri = URI(encoded)
            val scheme = uri.scheme?.lowercase(Locale.US) ?: return null
            if (scheme !in allowedSchemes || uri.host.isNullOrBlank()) return null
            encoded
        } catch (_: Exception) {
            null
        }
    }

    fun stripTrackingParams(raw: String): String {
        val qIdx = raw.indexOf('?')
        if (qIdx < 0) return raw
        val hashIdx = raw.indexOf('#', qIdx)
        val base = raw.substring(0, qIdx)
        val query = if (hashIdx >= 0) raw.substring(qIdx + 1, hashIdx) else raw.substring(qIdx + 1)
        val fragment = if (hashIdx >= 0) raw.substring(hashIdx) else ""
        val kept = query.split('&').filter { pair ->
            val key = pair.substringBefore('=').lowercase(Locale.US)
            key.isNotBlank() && key !in trackingParams
        }
        return if (kept.isEmpty()) base + fragment else "$base?${kept.joinToString("&")}$fragment"
    }

    fun isLikelyVideoFileUrl(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        val pathOnly = raw.substringBefore('?').substringBefore('#').lowercase(Locale.US)
        return videoExtensions.any { pathOnly.endsWith(it) }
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
        val prepared = encodeUnsafeChars(raw.trim())
        return try {
            URI(prepared).host?.lowercase(Locale.US)?.removePrefix("www.")
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Percent-encodes raw characters rejected by java.net.URI (notably spaces and brackets found in
     * NASA, Internet Archive, and Wikimedia asset URLs) without double-encoding existing %XX escapes.
     */
    internal fun encodeUnsafeChars(url: String): String {
        var needsEncoding = false
        for (c in url) {
            if (shouldEncode(c)) {
                needsEncoding = true
                break
            }
        }
        if (!needsEncoding) return url

        val sb = StringBuilder(url.length + 12)
        for (c in url) {
            when (c) {
                ' ' -> sb.append("%20")
                '"' -> sb.append("%22")
                '<' -> sb.append("%3C")
                '>' -> sb.append("%3E")
                '\\' -> sb.append("%5C")
                '^' -> sb.append("%5E")
                '`' -> sb.append("%60")
                '{' -> sb.append("%7B")
                '|' -> sb.append("%7C")
                '}' -> sb.append("%7D")
                '[' -> sb.append("%5B")
                ']' -> sb.append("%5D")
                else -> {
                    if (c.code > 0x7F) {
                        for (b in c.toString().toByteArray(Charsets.UTF_8)) {
                            sb.append('%')
                            sb.append(HEX[(b.toInt() shr 4) and 0xF])
                            sb.append(HEX[b.toInt() and 0xF])
                        }
                    } else {
                        sb.append(c)
                    }
                }
            }
        }
        return sb.toString()
    }

    private fun shouldEncode(c: Char): Boolean = when (c) {
        ' ', '"', '<', '>', '\\', '^', '`', '{', '|', '}', '[', ']' -> true
        else -> c.code > 0x7F
    }

    private const val HEX = "0123456789ABCDEF"
}
