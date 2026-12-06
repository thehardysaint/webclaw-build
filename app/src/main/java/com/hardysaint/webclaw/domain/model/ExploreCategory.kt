package com.hardysaint.webclaw.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class ExploreCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val query: String,
    val feedLabel: String,
    val accentHex: Long,
    val mediaType: MediaType? = null,
    val sortOption: SortOption = SortOption.POPULAR,
    val preferredProviders: Set<ProviderId> = emptySet(),
    val isRandom: Boolean = false
)

object DefaultExploreCategories {
    val all: List<ExploreCategory> = listOf(
        ExploreCategory(
            id = "featured",
            title = "Featured & Popular",
            subtitle = "High-interest photography & public media",
            query = "landscape photography architecture",
            feedLabel = "Popular & featured",
            accentHex = 0xFF38E8C6,
            sortOption = SortOption.POPULAR
        ),
        ExploreCategory(
            id = "social_pulse",
            title = "Social & Community Feeds",
            subtitle = "Live Bluesky, Mastodon & Lemmy visual posts",
            query = "",
            feedLabel = "No login needed",
            accentHex = 0xFF1185FE,
            preferredProviders = setOf(ProviderId.BLUESKY, ProviderId.MASTODON, ProviderId.LEMMY),
            sortOption = SortOption.TRENDING
        ),
        ExploreCategory(
            id = "creator_videos",
            title = "Creator Videos & Clips",
            subtitle = "YouTube public feeds, Dailymotion & PeerTube",
            query = "",
            feedLabel = "Zero-key video feeds",
            accentHex = 0xFFFF4D67,
            mediaType = MediaType.VIDEO,
            preferredProviders = setOf(ProviderId.YOUTUBE, ProviderId.DAILYMOTION, ProviderId.PEERTUBE),
            sortOption = SortOption.TRENDING
        ),
        ExploreCategory(
            id = "space",
            title = "Space & Astronomy",
            subtitle = "Nebulae, planets, missions & telescopes",
            query = "nebula galaxy earth orbit",
            feedLabel = "NASA & open archives",
            accentHex = 0xFF8B7BFF,
            preferredProviders = setOf(ProviderId.NASA, ProviderId.WIKIMEDIA)
        ),
        ExploreCategory(
            id = "nature",
            title = "Nature & Wildlife",
            subtitle = "Forests, peaks, oceans & ecosystems",
            query = "mountain forest ocean aurora",
            feedLabel = "Curated discovery",
            accentHex = 0xFF2EC4B6,
            mediaType = MediaType.IMAGE
        ),
        ExploreCategory(
            id = "architecture",
            title = "Architecture",
            subtitle = "Brutalism, bridges, domes & skylines",
            query = "modern architecture cathedral bridge",
            feedLabel = "Popular imagery",
            accentHex = 0xFFFFBA5A,
            mediaType = MediaType.IMAGE
        ),
        ExploreCategory(
            id = "digital_art",
            title = "Fine Art & Illustration",
            subtitle = "Museum paintings, prints, drawings & vectors",
            query = "painting illustration botanical print",
            feedLabel = "Open art catalogs",
            accentHex = 0xFFFF6B9D,
            mediaType = MediaType.ILLUSTRATION
        ),
        ExploreCategory(
            id = "wallpapers",
            title = "Wallpapers",
            subtitle = "Wide high-resolution scenic backgrounds",
            query = "panorama scenic mountain night sky",
            feedLabel = "High-res picks",
            accentHex = 0xFF4CC9F0,
            mediaType = MediaType.WALLPAPER
        ),
        ExploreCategory(
            id = "videos",
            title = "Open Videos",
            subtitle = "Documentaries, space clips & archival film",
            query = "earth space nature time lapse",
            feedLabel = "Playable clips",
            accentHex = 0xFF9B5DE5,
            mediaType = MediaType.VIDEO,
            preferredProviders = setOf(ProviderId.NASA, ProviderId.INTERNET_ARCHIVE, ProviderId.WIKIMEDIA)
        ),
        ExploreCategory(
            id = "gifs",
            title = "Animated GIFs",
            subtitle = "Loops, science animations & motion clips",
            query = "animation loop orbit motion",
            feedLabel = "Animated media",
            accentHex = 0xFFF15BB5,
            mediaType = MediaType.GIF
        ),
        ExploreCategory(
            id = "animation",
            title = "Classic Animation",
            subtitle = "Archived cartoons, motion studies & reels",
            query = "classic animation cartoon short",
            feedLabel = "Public archives",
            accentHex = 0xFF00BBF9,
            mediaType = MediaType.ANIMATION,
            preferredProviders = setOf(ProviderId.INTERNET_ARCHIVE, ProviderId.WIKIMEDIA)
        ),
        ExploreCategory(
            id = "history",
            title = "Historical Archives",
            subtitle = "Vintage photographs, maps & manuscripts",
            query = "historical photograph vintage 1920",
            feedLabel = "Archival records",
            accentHex = 0xFFD4A373,
            preferredProviders = setOf(ProviderId.WIKIMEDIA, ProviderId.INTERNET_ARCHIVE)
        ),
        ExploreCategory(
            id = "technology",
            title = "Technology & Science",
            subtitle = "Robotics, aviation, microscopy & engineering",
            query = "spacecraft telescope engineering microscopy",
            feedLabel = "Science visuals",
            accentHex = 0xFF00F5D4
        ),
        ExploreCategory(
            id = "animals",
            title = "Animals",
            subtitle = "Birds, marine life & macro wildlife",
            query = "wildlife bird fox coral reef",
            feedLabel = "Nature photography",
            accentHex = 0xFF80ED99,
            mediaType = MediaType.IMAGE
        ),
        ExploreCategory(
            id = "random",
            title = "Random Discovery",
            subtitle = "Shuffle an unexpected corner of the web",
            query = "discovery",
            feedLabel = "Shuffled selection",
            accentHex = 0xFFFF9F1C,
            sortOption = SortOption.RANDOM,
            isRandom = true
        )
    )

    val randomTopics: List<String> = listOf(
        "bioluminescence",
        "apollo lunar surface",
        "japanese woodblock print",
        "glacier canyon",
        "vintage aviation poster",
        "macro mineral crystal",
        "arctic aurora borealis",
        "medieval astronomical map",
        "volcanic lightning",
        "deep sea jellyfish",
        "desert sand dunes",
        "steam locomotive archive",
        "stained glass window",
        "botanical watercolor",
        "spiral galaxy hubble",
        "coral reef time lapse"
    )
}
