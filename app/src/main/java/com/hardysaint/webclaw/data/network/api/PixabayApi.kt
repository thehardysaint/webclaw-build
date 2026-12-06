package com.hardysaint.webclaw.data.network.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Query

interface PixabayApi {

    @GET("api/")
    suspend fun searchImages(
        @Query("key") apiKey: String,
        @Query("q") query: String = "",
        @Query("image_type") imageType: String = "all",
        @Query("orientation") orientation: String = "all",
        @Query("order") order: String = "popular",
        @Query("safesearch") safeSearch: Boolean = true,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 20,
        @Query("id") id: String? = null
    ): PixabayImageResponseDto

    @GET("api/videos/")
    suspend fun searchVideos(
        @Query("key") apiKey: String,
        @Query("q") query: String = "",
        @Query("video_type") videoType: String = "all",
        @Query("order") order: String = "popular",
        @Query("safesearch") safeSearch: Boolean = true,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 20,
        @Query("id") id: String? = null
    ): PixabayVideoResponseDto
}

@Serializable
data class PixabayImageResponseDto(
    val total: Int? = null,
    val totalHits: Int? = null,
    val hits: List<PixabayImageHitDto> = emptyList()
)

@Serializable
data class PixabayImageHitDto(
    val id: Long = 0L,
    val pageURL: String? = null,
    val type: String? = null,
    val tags: String? = null,
    val previewURL: String? = null,
    val webformatURL: String? = null,
    val largeImageURL: String? = null,
    val imageWidth: Int? = null,
    val imageHeight: Int? = null,
    val imageSize: Long? = null,
    val user: String? = null,
    @SerialName("user_id") val userId: Long? = null
)

@Serializable
data class PixabayVideoResponseDto(
    val total: Int? = null,
    val totalHits: Int? = null,
    val hits: List<PixabayVideoHitDto> = emptyList()
)

@Serializable
data class PixabayVideoHitDto(
    val id: Long = 0L,
    val pageURL: String? = null,
    val type: String? = null,
    val tags: String? = null,
    val duration: Int? = null,
    val user: String? = null,
    val videos: PixabayVideoVariantsDto? = null
)

@Serializable
data class PixabayVideoVariantsDto(
    val large: PixabayVideoFileDto? = null,
    val medium: PixabayVideoFileDto? = null,
    val small: PixabayVideoFileDto? = null,
    val tiny: PixabayVideoFileDto? = null
)

@Serializable
data class PixabayVideoFileDto(
    val url: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val size: Long? = null,
    val thumbnail: String? = null
)
