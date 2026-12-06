package com.hardysaint.webclaw.domain.model

import androidx.compose.runtime.Immutable
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class PlatformCategory(val label: String) {
    VIDEO("Video"),
    SOCIAL("Social"),
    COMMUNITY("Community"),
    VISUAL("Visual")
}

/**
 * Direct, registration-free platform discovery shortcuts for major video, social, and community
 * clients. Platforms with [nativeProviderId] also stream live inside WebClaw feeds; closed
 * platforms (TikTok, X/Twitter, Reddit, Instagram, etc.) launch cleanly into the installed app
 * or browser — or an optional user-configured HTTPS frontend URL — without scraping or login walls.
 */
@Immutable
data class ExternalPlatform(
    val id: String,
    val name: String,
    val shortName: String,
    val tagline: String,
    val category: PlatformCategory,
    val accentHex: Long,
    val browseUrl: String,
    val searchPathTemplate: String,
    val accessBadge: String,
    val nativeProviderId: ProviderId? = null,
    val supportsCustomFrontend: Boolean = false
) {
    fun buildBrowseUrl(customFrontendBase: String? = null): String {
        val base = normalizeCustomBase(customFrontendBase) ?: return browseUrl
        return base
    }

    fun buildSearchUrl(query: String, customFrontendBase: String? = null): String {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return buildBrowseUrl(customFrontendBase)
        val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
        val base = normalizeCustomBase(customFrontendBase)
        return if (base != null) {
            when (id) {
                "youtube" -> "$base/results?search_query=$encoded"
                "x" -> "$base/search?q=$encoded"
                "reddit" -> "$base/search?q=$encoded"
                "tiktok" -> "$base/search?q=$encoded"
                else -> searchPathTemplate.replace("{q}", encoded)
            }
        } else {
            searchPathTemplate.replace("{q}", encoded)
        }
    }

    companion object {
        fun normalizeCustomBase(raw: String?): String? {
            val clean = raw?.trim()?.trimEnd('/') ?: return null
            if (clean.isEmpty()) return null
            return if (clean.startsWith("https://", ignoreCase = true) && clean.length > 10) {
                clean
            } else {
                null
            }
        }
    }
}

object ExternalPlatformCatalog {
    val all: List<ExternalPlatform> = listOf(
        ExternalPlatform(
            id = "youtube",
            name = "YouTube",
            shortName = "YouTube",
            tagline = "Public channel feeds live in-app + direct search",
            category = PlatformCategory.VIDEO,
            accentHex = 0xFFFF4D67,
            browseUrl = "https://www.youtube.com/feed/explore",
            searchPathTemplate = "https://www.youtube.com/results?search_query={q}",
            accessBadge = "Live · No login",
            nativeProviderId = ProviderId.YOUTUBE,
            supportsCustomFrontend = true
        ),
        ExternalPlatform(
            id = "tiktok",
            name = "TikTok",
            shortName = "TikTok",
            tagline = "Short-form clips & trending sounds in browser/app",
            category = PlatformCategory.VIDEO,
            accentHex = 0xFF25F4EE,
            browseUrl = "https://www.tiktok.com/explore",
            searchPathTemplate = "https://www.tiktok.com/search?q={q}",
            accessBadge = "Direct launch",
            supportsCustomFrontend = true
        ),
        ExternalPlatform(
            id = "x",
            name = "X (Twitter)",
            shortName = "X / Twitter",
            tagline = "Real-time posts, threads, photos & clips",
            category = PlatformCategory.SOCIAL,
            accentHex = 0xFFE6ECF5,
            browseUrl = "https://x.com/explore",
            searchPathTemplate = "https://x.com/search?q={q}&f=media",
            accessBadge = "Direct / Frontend",
            supportsCustomFrontend = true
        ),
        ExternalPlatform(
            id = "reddit",
            name = "Reddit",
            shortName = "Reddit",
            tagline = "Community galleries, videos & discussions",
            category = PlatformCategory.COMMUNITY,
            accentHex = 0xFFFF6314,
            browseUrl = "https://www.reddit.com/r/popular/",
            searchPathTemplate = "https://www.reddit.com/search/?q={q}&type=media",
            accessBadge = "Direct / Frontend",
            supportsCustomFrontend = true
        ),
        ExternalPlatform(
            id = "bluesky",
            name = "Bluesky",
            shortName = "Bluesky",
            tagline = "Open AT Protocol social feed, photos & videos",
            category = PlatformCategory.SOCIAL,
            accentHex = 0xFF1185FE,
            browseUrl = "https://bsky.app/",
            searchPathTemplate = "https://bsky.app/search?q={q}",
            accessBadge = "Live · Sign-in optional",
            nativeProviderId = ProviderId.BLUESKY
        ),
        ExternalPlatform(
            id = "mastodon",
            name = "Mastodon",
            shortName = "Mastodon",
            tagline = "Fediverse media timelines & hashtags",
            category = PlatformCategory.SOCIAL,
            accentHex = 0xFF6364FF,
            browseUrl = "https://mastodon.social/explore",
            searchPathTemplate = "https://mastodon.social/search?q={q}",
            accessBadge = "Live · No login",
            nativeProviderId = ProviderId.MASTODON
        ),
        ExternalPlatform(
            id = "lemmy",
            name = "Lemmy",
            shortName = "Lemmy",
            tagline = "Open Reddit-style federated communities",
            category = PlatformCategory.COMMUNITY,
            accentHex = 0xFF00BC8C,
            browseUrl = "https://lemmy.world/",
            searchPathTemplate = "https://lemmy.world/search?q={q}&type=Posts",
            accessBadge = "Live · No login",
            nativeProviderId = ProviderId.LEMMY
        ),
        ExternalPlatform(
            id = "dailymotion",
            name = "Dailymotion",
            shortName = "Dailymotion",
            tagline = "Global video catalog via public API",
            category = PlatformCategory.VIDEO,
            accentHex = 0xFF33B5FF,
            browseUrl = "https://www.dailymotion.com/us",
            searchPathTemplate = "https://www.dailymotion.com/search/{q}/videos",
            accessBadge = "Live · No login",
            nativeProviderId = ProviderId.DAILYMOTION
        ),
        ExternalPlatform(
            id = "peertube",
            name = "PeerTube",
            shortName = "PeerTube",
            tagline = "Ad-free federated video via SepiaSearch",
            category = PlatformCategory.VIDEO,
            accentHex = 0xFFF1680D,
            browseUrl = "https://sepiasearch.org/",
            searchPathTemplate = "https://sepiasearch.org/search?search={q}",
            accessBadge = "Live · No login",
            nativeProviderId = ProviderId.PEERTUBE
        ),
        ExternalPlatform(
            id = "instagram",
            name = "Instagram",
            shortName = "Instagram",
            tagline = "Reels, creators & visual stories",
            category = PlatformCategory.VISUAL,
            accentHex = 0xFFE1306C,
            browseUrl = "https://www.instagram.com/explore/",
            searchPathTemplate = "https://www.instagram.com/explore/search/keyword/?q={q}",
            accessBadge = "Sign-in optional"
        ),
        ExternalPlatform(
            id = "twitch",
            name = "Twitch",
            shortName = "Twitch",
            tagline = "Live streams, clips & gaming channels",
            category = PlatformCategory.VIDEO,
            accentHex = 0xFF9146FF,
            browseUrl = "https://www.twitch.tv/directory",
            searchPathTemplate = "https://www.twitch.tv/search?term={q}",
            accessBadge = "Guest browse"
        ),
        ExternalPlatform(
            id = "pinterest",
            name = "Pinterest",
            shortName = "Pinterest",
            tagline = "Visual moodboards, design & ideas",
            category = PlatformCategory.VISUAL,
            accentHex = 0xFFE60023,
            browseUrl = "https://www.pinterest.com/ideas/",
            searchPathTemplate = "https://www.pinterest.com/search/pins/?q={q}",
            accessBadge = "Direct launch"
        ),
        ExternalPlatform(
            id = "vimeo",
            name = "Vimeo",
            shortName = "Vimeo",
            tagline = "Independent film, animation & Staff Picks",
            category = PlatformCategory.VIDEO,
            accentHex = 0xFF1AB7EA,
            browseUrl = "https://vimeo.com/watch",
            searchPathTemplate = "https://vimeo.com/search?q={q}",
            accessBadge = "Guest browse"
        )
    )

    /** Quick-search strip shown inside SearchScreen for one-tap external client lookup. */
    val quickSearchStrip: List<ExternalPlatform> = listOf(
        "youtube", "tiktok", "x", "reddit", "bluesky", "instagram", "twitch", "pinterest", "vimeo"
    ).mapNotNull { id -> all.firstOrNull { it.id == id } }
}
