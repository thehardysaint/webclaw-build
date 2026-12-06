package com.hardysaint.webclaw.data.network.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

interface UnsplashApi {

    @GET("search/photos")
    suspend fun searchPhotos(
        @Header("Authorization") authorization: String,
        @Header("Accept-Version") version: String = "v1",
        @Query("query") query: String,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 20,
        @Query("order_by") orderBy: String? = null,
        @Query("orientation") orientation: String? = null,
        @Query("content_filter") contentFilter: String = "high"
    ): UnsplashSearchResponseDto

    @GET("photos")
    suspend fun listPhotos(
        @Header("Authorization") authorization: String,
        @Header("Accept-Version") version: String = "v1",
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 20,
        @Query("order_by") orderBy: String = "popular"
    ): List<UnsplashPhotoDto>

    @GET("photos/{id}")
    suspend fun getPhoto(
        @Header("Authorization") authorization: String,
        @Header("Accept-Version") version: String = "v1",
        @Path("id") id: String
    ): UnsplashPhotoDto
}

@Serializable
data class UnsplashSearchResponseDto(
    val total: Int? = null,
    @SerialName("total_pages") val totalPages: Int? = null,
    val results: List<UnsplashPhotoDto> = emptyList()
)

@Serializable
data class UnsplashPhotoDto(
    val id: String = "",
    @SerialName("created_at") val createdAt: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val description: String? = null,
    @SerialName("alt_description") val altDescription: String? = null,
    val urls: UnsplashUrlsDto? = null,
    val links: UnsplashLinksDto? = null,
    val user: UnsplashUserDto? = null,
    val tags: List<UnsplashTagDto> = emptyList()
)

@Serializable
data class UnsplashUrlsDto(
    val raw: String? = null,
    val full: String? = null,
    val regular: String? = null,
    val small: String? = null,
    val thumb: String? = null
)

@Serializable
data class UnsplashLinksDto(
    val html: String? = null,
    val download: String? = null
)

@Serializable
data class UnsplashUserDto(
    val name: String? = null,
    val username: String? = null,
    val links: UnsplashUserLinksDto? = null
)

@Serializable
data class UnsplashUserLinksDto(
    val html: String? = null
)

@Serializable
data class UnsplashTagDto(
    val title: String? = null
)
