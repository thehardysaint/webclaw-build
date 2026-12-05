package com.hardysaint.webclaw.data.provider.wikimedia

import com.hardysaint.webclaw.domain.model.MediaFilter
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaSort
import com.hardysaint.webclaw.domain.model.ProviderPage
import com.hardysaint.webclaw.domain.provider.MediaProvider
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WikimediaProvider @Inject constructor(
    private val api: WikimediaApi,
    private val json: Json,
) : MediaProvider {
    override val id: String = "wikimedia"
    override val displayName: String = "Wikimedia Commons"

    override suspend fun search(
        query: String,
        filter: MediaFilter,
        sort: MediaSort,
        pageToken: String?,
    ): ProviderPage {
        val parameters = commonParameters().apply {
            put("generator", "search")
            put("gsrnamespace", "6")
            put("gsrlimit", PAGE_SIZE.toString())
            put("gsrsort", sort.toCommonsValue())
            val searchText = listOf(
                query.trim().take(MAX_QUERY_LENGTH),
                filter.commonsSearchTerm(),
            ).filter(String::isNotBlank).joinToString(" ")
            put("gsrsearch", searchText.ifBlank { "filetype:bitmap OR filetype:video" })
        }
        pageToken?.let { token ->
            runCatching { json.decodeFromString<Map<String, String>>(token) }
                .getOrNull()
                ?.let(parameters::putAll)
        }

        val page = fetch(parameters)
        return if (sort == MediaSort.RANDOM) page.copy(items = page.items.shuffled()) else page
    }

    override suspend fun getById(sourceId: String): MediaItem? {
        if (sourceId.toLongOrNull() == null) return null
        val parameters = commonParameters().apply { put("pageids", sourceId) }
        return fetch(parameters).items.firstOrNull()
    }

    private suspend fun fetch(parameters: Map<String, String>): ProviderPage {
        val response = api.query(parameters)
        response.error?.let { apiError ->
            throw IOException(apiError.info ?: "Wikimedia Commons returned ${apiError.code ?: "an API error"}.")
        }

        val pages = response.query?.pages.orEmpty()
            .sortedBy { it.index ?: Int.MAX_VALUE }
            .mapNotNull(WikimediaMapper::map)
        val continuation = response.continuation.mapNotNull { (key, value) ->
            value.jsonPrimitive.contentOrNull?.let { key to it }
        }.toMap()

        return ProviderPage(
            items = pages,
            nextPageToken = continuation.takeIf { it.isNotEmpty() }?.let { json.encodeToString(it) },
        )
    }

    private fun commonParameters() = mutableMapOf(
        "action" to "query",
        "format" to "json",
        "formatversion" to "2",
        "prop" to "imageinfo|info",
        "inprop" to "url",
        "iiprop" to "url|size|mime|timestamp|extmetadata",
        "iiextmetadatafilter" to "Artist|Attribution|Credit|DateTimeOriginal|ImageDescription|LicenseShortName|LicenseUrl|ObjectName",
        "iiurlwidth" to "720",
        "maxlag" to "5",
    )

    private fun MediaSort.toCommonsValue(): String = when (this) {
        MediaSort.RELEVANCE -> "relevance"
        MediaSort.RECENT -> "create_timestamp_desc"
        MediaSort.RANDOM -> "none"
    }

    private fun MediaFilter.commonsSearchTerm(): String = when (this) {
        MediaFilter.ALL -> ""
        MediaFilter.IMAGES -> "filetype:bitmap"
        MediaFilter.VIDEOS -> "filetype:video"
        MediaFilter.GIFS -> "filemime:image/gif"
        MediaFilter.ANIMATIONS -> "filemime:image/gif"
        MediaFilter.ILLUSTRATIONS -> "filetype:drawing"
        MediaFilter.WALLPAPERS -> "wallpaper filetype:bitmap"
        MediaFilter.OTHER -> "filetype:office"
    }

    private companion object {
        const val PAGE_SIZE = 30
        const val MAX_QUERY_LENGTH = 200
    }
}
