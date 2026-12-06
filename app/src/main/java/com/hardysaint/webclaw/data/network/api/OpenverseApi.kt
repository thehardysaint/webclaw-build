package com.hardysaint.webclaw.data.network.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface OpenverseApi {

    @GET("v1/images/")
    suspend fun searchImages(
        @Query("q") query: String,
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 20,
        @Query("aspect_ratio") aspectRatio: String? = null,
        @Query("size") size: String? = null,
        @Query("category") category: String? = null,
        @Query("extension") extension: String? = null,
        @Query("mature") mature: Boolean = false
    ): OpenverseSearchResponseDto

    @GET("v1/images/{id}/")
    suspend fun getImageDetail(
        @Path("id") id: String
    ): OpenverseImageDto
}

@Serializable
data class OpenverseSearchResponseDto(
    @SerialName("result_count") val resultCount: Int? = null,
    @SerialName("page_count") val pageCount: Int? = null,
    @SerialName("page_size") val pageSize: Int? = null,
    val page: Int? = null,
    val results: List<OpenverseImageDto> = emptyList()
)

@Serializable
data class OpenverseImageDto(
    val id: String = "",
    val title: String? = null,
    val url: String? = null,
    val thumbnail: String? = null,
    @SerialName("foreign_landing_url") val foreignLandingUrl: String? = null,
    val creator: String? = null,
    @SerialName("creator_url") val creatorUrl: String? = null,
    val license: String? = null,
    @SerialName("license_version") val licenseVersion: String? = null,
    @SerialName("license_url") val licenseUrl: String? = null,
    val attribution: String? = null,
    val source: String? = null,
    val provider: String? = null,
    val category: String? = null,
    val filesize: Long? = null,
    val filetype: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val tags: List<OpenverseTagDto> = emptyList()
)

@Serializable
data class OpenverseTagDto(
    val name: String? = null
)
