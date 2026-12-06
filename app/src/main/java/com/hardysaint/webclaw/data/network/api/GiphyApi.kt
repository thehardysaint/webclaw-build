package com.hardysaint.webclaw.data.network.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface GiphyApi {

    @GET("v1/gifs/search")
    suspend fun searchGifs(
        @Query("api_key") apiKey: String,
        @Query("q") query: String,
        @Query("limit") limit: Int = 20,
        @Query("offset") offset: Int = 0,
        @Query("rating") rating: String = "pg"
    ): GiphyListResponseDto

    @GET("v1/gifs/trending")
    suspend fun trendingGifs(
        @Query("api_key") apiKey: String,
        @Query("limit") limit: Int = 20,
        @Query("offset") offset: Int = 0,
        @Query("rating") rating: String = "pg"
    ): GiphyListResponseDto

    @GET("v1/gifs/{gif_id}")
    suspend fun getGifById(
        @Path("gif_id") gifId: String,
        @Query("api_key") apiKey: String
    ): GiphySingleResponseDto
}

@Serializable
data class GiphyListResponseDto(
    val data: List<GiphyGifDto> = emptyList(),
    val pagination: GiphyPaginationDto? = null
)

@Serializable
data class GiphySingleResponseDto(
    val data: GiphyGifDto? = null
)

@Serializable
data class GiphyPaginationDto(
    @SerialName("total_count") val totalCount: Int? = null,
    val count: Int? = null,
    val offset: Int? = null
)

@Serializable
data class GiphyGifDto(
    val id: String = "",
    val url: String? = null,
    val title: String? = null,
    val username: String? = null,
    @SerialName("import_datetime") val importDatetime: String? = null,
    val images: GiphyImagesDto? = null,
    val user: GiphyUserDto? = null
)

@Serializable
data class GiphyImagesDto(
    val original: GiphyVariantDto? = null,
    @SerialName("fixed_width") val fixedWidth: GiphyVariantDto? = null,
    @SerialName("fixed_width_still") val fixedWidthStill: GiphyVariantDto? = null,
    @SerialName("downsized_medium") val downsizedMedium: GiphyVariantDto? = null
)

@Serializable
data class GiphyVariantDto(
    val url: String? = null,
    val webp: String? = null,
    val width: String? = null,
    val height: String? = null,
    val size: String? = null
)

@Serializable
data class GiphyUserDto(
    @SerialName("display_name") val displayName: String? = null,
    @SerialName("profile_url") val profileUrl: String? = null
)
