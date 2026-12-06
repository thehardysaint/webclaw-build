package com.hardysaint.webclaw.data.network.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Cleveland Museum of Art Open Access API (https://openaccess-api.clevelandart.org/).
 * Zero API key required. All returned items with `share_license_status == "CC0"` provide direct
 * CC0 1.0 high-resolution public domain images hosted on `openaccess-cdn.clevelandart.org`.
 */
interface ClevelandArtApi {

    @GET("api/artworks/")
    suspend fun searchArtworks(
        @Query("q") query: String? = null,
        @Query("cc0") cc0: Int = 1,
        @Query("has_image") hasImage: Int = 1,
        @Query("type") type: String? = null,
        @Query("limit") limit: Int = 14,
        @Query("skip") skip: Int = 0
    ): ClevelandArtListResponseDto

    @GET("api/artworks/{id}")
    suspend fun getArtwork(
        @Path("id") id: String
    ): ClevelandArtDetailResponseDto
}

@Serializable
data class ClevelandArtListResponseDto(
    val info: ClevelandArtInfoDto? = null,
    val data: List<ClevelandArtworkDto> = emptyList()
)

@Serializable
data class ClevelandArtDetailResponseDto(
    val data: ClevelandArtworkDto? = null
)

@Serializable
data class ClevelandArtInfoDto(
    val total: Int? = null,
    val parameters: Map<String, JsonPrimitive?>? = null
)

@Serializable
data class ClevelandArtworkDto(
    val id: Int? = null,
    @SerialName("accession_number") val accessionNumber: String? = null,
    @SerialName("share_license_status") val shareLicenseStatus: String? = null,
    val title: String? = null,
    val tombstone: String? = null,
    @SerialName("wall_description") val wallDescription: String? = null,
    @SerialName("creation_date") val creationDate: String? = null,
    val technique: String? = null,
    val type: String? = null,
    val department: String? = null,
    val culture: List<String> = emptyList(),
    val creators: List<ClevelandCreatorDto> = emptyList(),
    @SerialName("fun_fact") val funFact: String? = null,
    val url: String? = null,
    val images: ClevelandImagesDto? = null
)

@Serializable
data class ClevelandCreatorDto(
    val description: String? = null,
    val role: String? = null
)

@Serializable
data class ClevelandImagesDto(
    val web: ClevelandImageVariantDto? = null,
    val print: ClevelandImageVariantDto? = null
)

@Serializable
data class ClevelandImageVariantDto(
    val url: String? = null,
    val filename: String? = null,
    val filesize: JsonPrimitive? = null,
    val width: JsonPrimitive? = null,
    val height: JsonPrimitive? = null
)
