package com.hardysaint.webclaw.data.repository

import com.hardysaint.webclaw.domain.model.MediaItem
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaSessionStore @Inject constructor() {
    private val lock = Any()
    private val cache = object : LinkedHashMap<String, MediaItem>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MediaItem>?): Boolean =
            size > MAX_CACHE_SIZE
    }
    private var activeQueue: List<MediaItem> = emptyList()

    fun put(item: MediaItem) = synchronized(lock) {
        val existing = cache[item.id]
        val merged = if (existing != null && existing.detailsResolved && !item.detailsResolved) {
            existing
        } else {
            item
        }
        cache[item.id] = merged
        if (activeQueue.isNotEmpty()) {
            val idx = activeQueue.indexOfFirst { it.id == item.id }
            if (idx >= 0) {
                activeQueue = activeQueue.toMutableList().apply { set(idx, merged) }
            }
        }
    }

    fun putAll(items: List<MediaItem>, setAsActiveQueue: Boolean = false) = synchronized(lock) {
        val mergedList = items.map { item ->
            val existing = cache[item.id]
            val merged = if (existing != null && existing.detailsResolved && !item.detailsResolved) {
                existing
            } else {
                item
            }
            cache[item.id] = merged
            merged
        }
        if (setAsActiveQueue && mergedList.isNotEmpty()) {
            activeQueue = mergedList
        }
    }

    fun get(mediaId: String): MediaItem? = synchronized(lock) { cache[mediaId] }

    fun getQueue(): List<MediaItem> = synchronized(lock) { activeQueue }

    companion object {
        private const val MAX_CACHE_SIZE = 600
    }
}
