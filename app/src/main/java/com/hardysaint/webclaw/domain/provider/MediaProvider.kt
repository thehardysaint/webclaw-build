package com.hardysaint.webclaw.domain.provider

import com.hardysaint.webclaw.domain.model.MediaFilter
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaSort
import com.hardysaint.webclaw.domain.model.ProviderPage

/** A single public catalog. Implementations must preserve source URLs and attribution. */
interface MediaProvider {
    val id: String
    val displayName: String

    suspend fun search(
        query: String,
        filter: MediaFilter,
        sort: MediaSort,
        pageToken: String? = null,
    ): ProviderPage

    suspend fun getById(sourceId: String): MediaItem?
}
