package com.hardysaint.webclaw.core.util

object HtmlCleaner {
    private val scriptStyleRegex = Regex("<(script|style)[^>]*>[\\s\\S]*?</\\1>", RegexOption.IGNORE_CASE)
    private val breakTagRegex = Regex("<\\s*(br|p|div|li)\\b[^>]*/?>", RegexOption.IGNORE_CASE)
    private val htmlTagRegex = Regex("<[^>]+>")
    private val numericEntityRegex = Regex("&#(\\d+);")
    private val hexEntityRegex = Regex("&#x([0-9a-fA-F]+);", RegexOption.IGNORE_CASE)
    private val whitespaceRegex = Regex("[ \\t\\x0B\\f]+")
    private val multiNewlineRegex = Regex("\\n{3,}")

    fun stripHtml(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        var text = scriptStyleRegex.replace(raw, "")
        text = breakTagRegex.replace(text, "\n")
        text = htmlTagRegex.replace(text, "")
        text = decodeBasicEntities(text)
        text = text.replace("\r\n", "\n").replace("\r", "\n")
        text = whitespaceRegex.replace(text, " ")
        text = text.lines().joinToString("\n") { it.trim() }
        text = multiNewlineRegex.replace(text, "\n\n").trim()
        return text.ifBlank { null }
    }

    fun decodeBasicEntities(input: String): String {
        var result = input
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&hellip;", "…")
            .replace("&copy;", "©")

        result = numericEntityRegex.replace(result) { match ->
            val code = match.groupValues[1].toIntOrNull()
            if (code != null && code in 32..0x10FFFF) {
                String(Character.toChars(code))
            } else {
                ""
            }
        }
        result = hexEntityRegex.replace(result) { match ->
            val code = match.groupValues[1].toIntOrNull(16)
            if (code != null && code in 32..0x10FFFF) {
                String(Character.toChars(code))
            } else {
                ""
            }
        }
        return result
    }
}
