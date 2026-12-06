package com.hardysaint.webclaw.data.mapper

import com.hardysaint.webclaw.core.util.UrlValidator
import com.hardysaint.webclaw.domain.model.DownloadPermission
import com.hardysaint.webclaw.domain.model.LicenseInfo
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackMode
import com.hardysaint.webclaw.domain.model.ProviderId
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Pure-JVM, XXE-safe parser for official public YouTube Atom RSS feeds:
 * `https://www.youtube.com/feeds/videos.xml?channel_id=UC...`
 *
 * Lets users discover real public YouTube uploads with zero API key or account sign-in, while
 * strictly using `PlaybackMode.EXTERNAL_ONLY` (opens the official YouTube app/browser).
 */
object YouTubeFeedParser {

    fun parseAtomFeed(xml: String): List<MediaItem> {
        if (xml.isBlank()) return emptyList()
        return runCatching {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
                runCatching { setExpandEntityReferences(false) }
            }
            val doc = factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
            val entries = doc.getElementsByTagNameNS("*", "entry")
            val result = ArrayList<MediaItem>(entries.length)
            for (i in 0 until entries.length) {
                val entry = entries.item(i) as? Element ?: continue
                parseEntry(entry)?.let(result::add)
            }
            result
        }.getOrDefault(emptyList())
    }

    private fun parseEntry(entry: Element): MediaItem? {
        val rawId = childText(entry, "videoId")
            ?: childText(entry, "id")?.substringAfterLast("yt:video:")?.takeIf { it.isNotBlank() }
            ?: return null
        val videoId = rawId.trim()
        if (videoId.isBlank() || videoId.length > 24) return null

        val mediaGroup = firstChildElement(entry, "group")
        val title = (childText(entry, "title")
            ?: mediaGroup?.let { childText(it, "title") })
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: return null

        val authorEl = firstChildElement(entry, "author")
        val authorName = authorEl?.let { childText(it, "name") }?.trim()?.takeIf { it.isNotBlank() }
        val authorUrl = authorEl?.let { childText(it, "uri") }?.let(UrlValidator::sanitizeHttpsUrl)

        val published = childText(entry, "published")?.trim()?.takeIf { it.isNotBlank() }
        val description = mediaGroup?.let { childText(it, "description") }
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.take(600)

        val groupThumb = mediaGroup?.let { firstChildElement(it, "thumbnail") }
            ?.getAttribute("url")
            ?.let(UrlValidator::sanitizeHttpsUrl)
        val directThumb = firstChildElement(entry, "thumbnail")
            ?.getAttribute("url")
            ?.let(UrlValidator::sanitizeHttpsUrl)

        val fallbackThumb = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        val thumbUrl = directThumb ?: groupThumb ?: fallbackThumb
        val previewUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        val alternateLink = findAlternateLink(entry)
            ?.let(UrlValidator::sanitizeHttpsUrl)
            ?: "https://www.youtube.com/watch?v=$videoId"

        return MediaItem(
            id = "${ProviderId.YOUTUBE.id}:$videoId",
            providerId = ProviderId.YOUTUBE,
            externalId = videoId,
            title = title,
            description = description,
            mediaType = MediaType.VIDEO,
            thumbnailUrl = thumbUrl,
            previewUrl = previewUrl,
            fullUrl = previewUrl,
            streamUrl = null,
            sourceUrl = alternateLink,
            sourceDomain = "youtube.com",
            author = authorName,
            authorUrl = authorUrl,
            publishedAt = published,
            width = 480,
            height = 360,
            formatLabel = "YOUTUBE",
            license = LicenseInfo(
                shortName = "YouTube Standard",
                url = "https://www.youtube.com/t/terms",
                attributionText = listOfNotNull(title, authorName, "YouTube").joinToString(" · "),
                requiresAttribution = true
            ),
            tags = listOfNotNull(authorName).take(4),
            playbackMode = PlaybackMode.EXTERNAL_ONLY,
            downloadPermission = DownloadPermission.OPEN_SOURCE_REQUIRED,
            detailsResolved = true
        )
    }

    private fun firstChildElement(parent: Element, localName: String): Element? {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val n = children.item(i)
            if (n.nodeType == Node.ELEMENT_NODE) {
                val el = n as Element
                val name = el.localName ?: el.nodeName.substringAfter(':')
                if (name == localName) return el
            }
        }
        return null
    }

    private fun childText(parent: Element, localName: String): String? =
        firstChildElement(parent, localName)?.textContent

    private fun findAlternateLink(entry: Element): String? {
        val children = entry.childNodes
        for (i in 0 until children.length) {
            val n = children.item(i)
            if (n.nodeType == Node.ELEMENT_NODE) {
                val el = n as Element
                val name = el.localName ?: el.nodeName.substringAfter(':')
                if (name == "link") {
                    val rel = el.getAttribute("rel")
                    val href = el.getAttribute("href")
                    if ((rel.isNullOrBlank() || rel == "alternate") && href.isNotBlank()) {
                        return href
                    }
                }
            }
        }
        return null
    }
}
