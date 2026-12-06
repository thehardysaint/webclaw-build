package com.hardysaint.webclaw.domain.model

import androidx.compose.runtime.Immutable

/**
 * Optional, locally persisted API keys, account credentials, custom fediverse hosts, and custom
 * external frontend URLs. Every field is optional — WebClaw works with zero sign-in by default.
 */
@Immutable
data class ServiceCredentials(
    val unsplashAccessKey: String = "",
    val pixabayApiKey: String = "",
    val giphyApiKey: String = "",
    val youtubeApiKey: String = "",
    val youtubeChannelIds: String = "",
    val blueskyIdentifier: String = "",
    val blueskyAppPassword: String = "",
    val mastodonInstance: String = DEFAULT_MASTODON_INSTANCE,
    val mastodonAccessToken: String = "",
    val lemmyInstance: String = DEFAULT_LEMMY_INSTANCE,
    val customYouTubeFrontend: String = "",
    val customXFrontend: String = "",
    val customRedditFrontend: String = "",
    val customTikTokFrontend: String = ""
) {
    val hasBlueskySignIn: Boolean
        get() = blueskyIdentifier.isNotBlank() && blueskyAppPassword.isNotBlank()

    val normalizedMastodonHost: String
        get() = normalizeHost(mastodonInstance, DEFAULT_MASTODON_INSTANCE)

    val normalizedLemmyHost: String
        get() = normalizeHost(lemmyInstance, DEFAULT_LEMMY_INSTANCE)

    val parsedYouTubeChannelIds: List<String>
        get() = youtubeChannelIds
            .split(',', ';', '\n', ' ')
            .map { it.trim() }
            .filter { it.matches(YOUTUBE_CHANNEL_REGEX) }
            .distinct()

    fun customFrontendFor(platformId: String): String? = when (platformId) {
        "youtube" -> customYouTubeFrontend.takeIf { it.isNotBlank() }
        "x" -> customXFrontend.takeIf { it.isNotBlank() }
        "reddit" -> customRedditFrontend.takeIf { it.isNotBlank() }
        "tiktok" -> customTikTokFrontend.takeIf { it.isNotBlank() }
        else -> null
    }

    companion object {
        const val DEFAULT_MASTODON_INSTANCE = "mastodon.social"
        const val DEFAULT_LEMMY_INSTANCE = "lemmy.world"
        private val YOUTUBE_CHANNEL_REGEX = Regex("^UC[A-Za-z0-9_-]{16,32}$")
        private val SAFE_HOST_REGEX = Regex("^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+$")

        fun normalizeHost(raw: String, fallback: String): String {
            val cleaned = raw.trim()
                .removePrefix("https://")
                .removePrefix("http://")
                .substringBefore('/')
                .substringBefore('?')
                .substringBefore(':')
                .lowercase()
            return if (cleaned.isNotBlank() && SAFE_HOST_REGEX.matches(cleaned)) cleaned else fallback
        }
    }
}
