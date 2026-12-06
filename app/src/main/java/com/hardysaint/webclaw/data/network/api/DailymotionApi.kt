package com.hardysaint.webclaw.data.network.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Official Dailymotion public Data API (`https://api.dailymotion.com/`).
 * Public read endpoints work without an API key or account sign-in.
 */
interface DailymotionApi {

    @GET("videos")
    suspend fun listVideos(
        @Query("fields") fields: String = DEFAULT_FIELDS,
        @Query("search") search: String? = null,
        @Query("sort") sort: String = "trending",
        @Query("channel") channel: String? = null,
        @Query("limit") limit: Int = 15,
        @Query("page") page: Int = 1,
        @Query("family_filter") familyFilter: Boolean = true,
        @Query("flags") flags: String = "no_live",
        @Query("created_after") createdAfter: Long? = null
    ): DailymotionListResponse

    @GET("video/{id}")
    suspend fun getVideo(
        @Path("id") id: String,
        @Query("fields") fields: String = DEFAULT_FIELDS
    ): DailymotionVideoDto

    companion object {
        const val DEFAULT_FIELDS =
            "id,title,description,duration,thumbnail_480_url,thumbnail_720_url,url,owner.screenname,owner.url,created_time,channel,tags,aspect_ratio"
    }
}

@Serializable
data class DailymotionListResponse(
    val page: Int? = null,
    val limit: Int? = null,
    @SerialName("has_more") val hasMore: Boolean = false,
    val total: Int? = null,
    val list: List<DailymotionVideoDto> = emptyList()
)

@Serializable
data class DailymotionVideoDto(
    val id: String? = null,
    val title: String? = null,
    val description: String? = null,
    val duration: Long? = null,
    @SerialName("thumbnail_480_url") val thumbnail480Url: String? = null,
    @SerialName("thumbnail_720_url") val thumbnail720Url: String? = null,
    val url: String? = null,
    @SerialName("owner.screenname") val ownerScreenname: String? = null,
    @SerialName("owner.url") val ownerUrl: String? = null,
    @SerialName("created_time") val createdTime: Long? = null,
    val channel: String? = null,
    val tags: List<String> = emptyList(),
    @SerialName("aspect_ratio") val aspectRatio: Float? = null
)
