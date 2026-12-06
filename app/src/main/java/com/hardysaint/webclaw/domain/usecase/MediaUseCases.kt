package com.hardysaint.webclaw.domain.usecase

import com.hardysaint.webclaw.core.util.UrlValidator
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import java.util.Locale
import javax.inject.Inject

class DeduplicateMediaUseCase @Inject constructor() {
    operator fun invoke(
        incoming: List<MediaItem>,
        existing: List<MediaItem> = emptyList()
    ): List<MediaItem> {
        val seenIds = HashSet<String>(existing.size + incoming.size)
        val seenUrls = HashSet<String>(existing.size + incoming.size)

        existing.forEach { item ->
            seenIds.add(item.id)
            canonicalKeys(item).forEach(seenUrls::add)
        }

        val result = ArrayList<MediaItem>(incoming.size)
        for (item in incoming) {
            if (!seenIds.add(item.id)) continue
            val keys = canonicalKeys(item)
            if (keys.any { it in seenUrls }) continue
            seenUrls.addAll(keys)
            result.add(item)
        }
        return result
    }

    private fun canonicalKeys(item: MediaItem): List<String> = buildList(2) {
        UrlValidator.normalizeForDeduplication(item.sourceUrl)?.let(::add)
        UrlValidator.normalizeForDeduplication(item.fullUrl)?.let(::add)
    }
}

class InterleavePagesUseCase @Inject constructor() {
    /**
     * Interleaves media lists round-robin across providers so the feed feels balanced
     * instead of dumping all items from one source first. Optionally prioritizes
     * user-preferred media types using transparent local-preference sorting.
     */
    operator fun invoke(
        lists: List<List<MediaItem>>,
        preferredTypes: Set<MediaType> = emptySet(),
        shuffle: Boolean = false
    ): List<MediaItem> {
        val nonEmpty = lists.filter { it.isNotEmpty() }
        if (nonEmpty.isEmpty()) return emptyList()
        val maxLen = nonEmpty.maxOf { it.size }
        val interleaved = ArrayList<MediaItem>(nonEmpty.sumOf { it.size })
        for (index in 0 until maxLen) {
            for (list in nonEmpty) {
                if (index < list.size) {
                    interleaved.add(list[index])
                }
            }
        }
        val ordered = if (shuffle) interleaved.shuffled() else interleaved
        if (preferredTypes.isEmpty()) return ordered
        return ordered.sortedByDescending { it.mediaType in preferredTypes }
    }
}

class BuildSimilarQueryUseCase @Inject constructor() {
    private val stopWords = setOf(
        "the", "and", "for", "with", "from", "that", "this", "into", "file", "image",
        "photo", "jpg", "jpeg", "png", "gif", "webp", "svg", "mp4", "webm", "view", "near"
    )

    operator fun invoke(item: MediaItem): String {
        val cleanTags = item.tags
            .map { it.trim() }
            .filter { it.length in 3..28 && it.lowercase(Locale.US) !in stopWords }
            .distinctBy { it.lowercase(Locale.US) }
            .take(3)
        if (cleanTags.isNotEmpty()) {
            return cleanTags.joinToString(" ")
        }
        val titleTokens = item.title
            .replace(Regex("[^A-Za-z0-9\\s-]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 3 && it.lowercase(Locale.US) !in stopWords }
            .distinctBy { it.lowercase(Locale.US) }
            .take(4)
        return titleTokens.joinToString(" ").ifBlank { item.mediaType.label }
    }
}
