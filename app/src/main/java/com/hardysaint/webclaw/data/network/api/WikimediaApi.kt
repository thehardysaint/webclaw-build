package com.hardysaint.webclaw.data.network.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import retrofit2.http.GET
import retrofit2.http.Query

interface WikimediaApi {

    @GET("w/api.php")
    suspend fun searchFiles(
        @Query("action") action: String = "query",
        @Query("format") format: String = "json",
        @Query("formatversion") formatVersion: Int = 2,
        @Query("generator") generator: String = "search",
        @Query("gsrsearch") search: String,
        @Query("gsrnamespace") namespace: Int = 6,
        @Query("gsrlimit") limit: Int = 20,
        @Query("gsroffset") offset: Int? = null,
        @Query("gsrsort") sort: String? = null,
        @Query("prop") prop: String = "imageinfo|categories",
        @Query("iiprop") iiProp: String = "url|size|mime|thumbmime|extmetadata|mediatype|timestamp|user",
        // 500px is an official Wikimedia $wgThumbnailSteps bucket (640px returns HTTP 400/429).
        @Query("iiurlwidth") thumbWidth: Int = 500,
        @Query("cllimit") categoryLimit: Int = 8,
        @Query("clshow") categoryShow: String = "!hidden"
    ): WikimediaResponseDto

    @GET("w/api.php")
    suspend fun getCategoryFiles(
        @Query("action") action: String = "query",
        @Query("format") format: String = "json",
        @Query("formatversion") formatVersion: Int = 2,
        @Query("generator") generator: String = "categorymembers",
        @Query("gcmtitle") categoryTitle: String,
        @Query("gcmtype") memberType: String = "file",
        @Query("gcmlimit") limit: Int = 20,
        @Query("gcmcontinue") continueToken: String? = null,
        @Query("gcmsort") sort: String? = null,
        @Query("gcmdir") dir: String? = null,
        @Query("prop") prop: String = "imageinfo|categories",
        @Query("iiprop") iiProp: String = "url|size|mime|thumbmime|extmetadata|mediatype|timestamp|user",
        @Query("iiurlwidth") thumbWidth: Int = 500,
        @Query("cllimit") categoryLimit: Int = 8,
        @Query("clshow") categoryShow: String = "!hidden"
    ): WikimediaResponseDto

    @GET("w/api.php")
    suspend fun getFileDetails(
        @Query("action") action: String = "query",
        @Query("format") format: String = "json",
        @Query("formatversion") formatVersion: Int = 2,
        @Query("titles") titles: String,
        @Query("prop") prop: String = "imageinfo|categories",
        @Query("iiprop") iiProp: String = "url|size|mime|thumbmime|extmetadata|mediatype|timestamp|user",
        @Query("iiurlwidth") thumbWidth: Int = 1280,
        @Query("cllimit") categoryLimit: Int = 12,
        @Query("clshow") categoryShow: String = "!hidden"
    ): WikimediaResponseDto
}

@Serializable
data class WikimediaResponseDto(
    @SerialName("continue") val continueMap: Map<String, JsonElement>? = null,
    val query: WikimediaQueryDto? = null
)

@Serializable
data class WikimediaQueryDto(
    val pages: List<WikimediaPageDto>? = null,
    val searchinfo: WikimediaSearchInfoDto? = null
)

@Serializable
data class WikimediaSearchInfoDto(
    val totalhits: Int? = null
)

@Serializable
data class WikimediaPageDto(
    val pageid: Long? = null,
    val title: String = "",
    val missing: Boolean = false,
    val imageinfo: List<WikimediaImageInfoDto>? = null,
    val categories: List<WikimediaCategoryDto>? = null
)

@Serializable
data class WikimediaCategoryDto(
    val title: String = ""
)

@Serializable
data class WikimediaImageInfoDto(
    val timestamp: String? = null,
    val user: String? = null,
    val size: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    val duration: Double? = null,
    val thumburl: String? = null,
    val thumbwidth: Int? = null,
    val thumbheight: Int? = null,
    val thumbmime: String? = null,
    val url: String? = null,
    val descriptionurl: String? = null,
    val descriptionshorturl: String? = null,
    val mime: String? = null,
    val mediatype: String? = null,
    val extmetadata: Map<String, WikimediaMetadataEntryDto>? = null
)

@Serializable
data class WikimediaMetadataEntryDto(
    val value: JsonElement? = null
)
