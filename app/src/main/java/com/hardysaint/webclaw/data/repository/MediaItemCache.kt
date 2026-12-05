package com.hardysaint.webclaw.data.repository

import com.hardysaint.webclaw.domain.model.MediaItem
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** Short-lived handoff cache for navigation; it holds only metadata, never image/video bytes. */
@Singleton
class MediaItemCache @Inject constructor() {
    private val entries = ConcurrentHashMap<String, MediaItem>()

    fun put(item: MediaItem) {
        entries[item.id] = item
        if (entries.size > MAX_ENTRIES) {
            entries.keys.take(entries.size - MAX_ENTRIES).forEach(entries::remove)
        }
    }

    fun putAll(items: Collection<MediaItem>) {
        items.forEach(::put)
    }

    fun get(id: String): MediaItem? = entries[id]

    private companion object {
        const val MAX_ENTRIES = 300
    }
}
