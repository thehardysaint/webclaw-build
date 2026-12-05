package com.hardysaint.webclaw.data.provider.wikimedia

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import retrofit2.http.GET
import retrofit2.http.QueryMap

interface WikimediaApi {
    @GET("api.php")
    suspend fun query(@QueryMap parameters: Map<String, String>): WikimediaResponse
}

@Serializable
data class WikimediaResponse(
    val query: WikimediaQuery? = null,
    @SerialName("continue") val continuation: Map<String, JsonElement> = emptyMap(),
    val error: WikimediaApiError? = null,
)

@Serializable
data class WikimediaQuery(
    val pages: List<WikimediaPage> = emptyList(),
)

@Serializable
data class WikimediaPage(
    @SerialName("pageid") val pageId: Long,
    val title: String,
    val index: Int? = null,
    val fullurl: String? = null,
    val imageinfo: List<WikimediaImageInfo>? = null,
)

@Serializable
data class WikimediaImageInfo(
    val url: String? = null,
    val thumburl: String? = null,
    val mime: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val size: Long? = null,
    val timestamp: String? = null,
    val extmetadata: Map<String, WikimediaMetadataValue>? = null,
)

@Serializable
data class WikimediaMetadataValue(
    val value: String? = null,
)

@Serializable
data class WikimediaApiError(
    val code: String? = null,
    val info: String? = null,
)
