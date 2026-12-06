package com.hardysaint.webclaw.domain.model

import androidx.compose.runtime.Immutable

enum class SortOption(val label: String) {
    RELEVANCE("Relevance"),
    RECENT("Recent"),
    POPULAR("Popular"),
    TRENDING("Trending"),
    RANDOM("Random")
}

enum class ResolutionFilter(val label: String) {
    ANY("Any size"),
    HD("HD (1280px+)"),
    FULL_HD("Full HD (1920px+)"),
    ULTRA_HD("4K (3840px+)")
}

enum class AspectRatioFilter(val label: String) {
    ANY("Any ratio"),
    SQUARE_1_1("1:1 Square"),
    CLASSIC_4_3("4:3 Classic"),
    WIDE_16_9("16:9 Wide"),
    PORTRAIT_9_16("9:16 Vertical"),
    ULTRAWIDE("21:9+ Panoramic")
}

enum class DateFilter(val label: String, val yearStart: Int?) {
    ANY("Any date", null),
    SINCE_2025("2025–2026", 2025),
    SINCE_2020("2020+", 2020),
    SINCE_2010("2010+", 2010),
    HISTORICAL("Before 1980", 1900)
}

@Immutable
data class SearchFilters(
    val mediaType: MediaType? = null,
    val providers: Set<ProviderId> = emptySet(),
    val orientation: MediaOrientation = MediaOrientation.ANY,
    val resolution: ResolutionFilter = ResolutionFilter.ANY,
    val aspectRatio: AspectRatioFilter = AspectRatioFilter.ANY,
    val dateFilter: DateFilter = DateFilter.ANY,
    val sortOption: SortOption = SortOption.RELEVANCE
) {
    val activeFilterCount: Int
        get() = listOf(
            mediaType != null,
            providers.isNotEmpty(),
            orientation != MediaOrientation.ANY,
            resolution != ResolutionFilter.ANY,
            aspectRatio != AspectRatioFilter.ANY,
            dateFilter != DateFilter.ANY,
            sortOption != SortOption.RELEVANCE
        ).count { it }
}

data class MediaPage(
    val providerId: ProviderId,
    val items: List<MediaItem>,
    val nextCursor: String? = null,
    val totalCount: Int? = null
)

data class AggregatedMediaPage(
    val items: List<MediaItem>,
    val nextCursors: Map<ProviderId, String?>,
    val providerErrors: List<ProviderError>,
    val activeProviders: List<ProviderId>,
    val skippedKeyProviders: List<ProviderId> = emptyList()
) {
    val hasMore: Boolean
        get() = nextCursors.values.any { !it.isNullOrBlank() }
}
