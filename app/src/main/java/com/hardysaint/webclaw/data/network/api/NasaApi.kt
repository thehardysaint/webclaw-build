package com.hardysaint.webclaw.data.network.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface NasaApi {

    @GET("search")
    suspend fun search(
        @Query("q") query: String? = null,
        @Query("media_type") mediaType: String = "image,video",
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 20,
        @Query("year_start") yearStart: String? = null,
        @Query("year_end") yearEnd: String? = null,
        @Query("nasa_id") nasaId: String? = null
    ): NasaSearchResponseDto

    @GET("asset/{nasa_id}")
    suspend fun getAssetManifest(
        @Path("nasa_id") nasaId: String
    ): NasaAssetResponseDto
}

@Serializable
data class NasaSearchResponseDto(
    val collection: NasaCollectionDto? = null
)

@Serializable
data class NasaCollectionDto(
    val items: List<NasaItemDto> = emptyList(),
    val metadata: NasaMetadataDto? = null,
    val links: List<NasaPageLinkDto> = emptyList()
)

@Serializable
data class NasaMetadataDto(
    @SerialName("total_hits") val totalHits: Int? = null
)

@Serializable
data class NasaPageLinkDto(
    val rel: String? = null,
    val href: String? = null
)

@Serializable
data class NasaItemDto(
    val href: String? = null,
    val data: List<NasaItemDataDto> = emptyList(),
    val links: List<NasaLinkDto> = emptyList()
)

@Serializable
data class NasaItemDataDto(
    @SerialName("nasa_id") val nasaId: String = "",
    val title: String? = null,
    val description: String? = null,
    @SerialName("description_508") val description508: String? = null,
    @SerialName("media_type") val mediaType: String? = null,
    @SerialName("date_created") val dateCreated: String? = null,
    val center: String? = null,
    val photographer: String? = null,
    @SerialName("secondary_creator") val secondaryCreator: String? = null,
    val keywords: List<String> = emptyList()
)

@Serializable
data class NasaLinkDto(
    val href: String? = null,
    val rel: String? = null,
    val render: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val size: Long? = null
)

@Serializable
data class NasaAssetResponseDto(
    val collection: NasaAssetCollectionDto? = null
)

@Serializable
data class NasaAssetCollectionDto(
    val items: List<NasaAssetHrefDto> = emptyList()
)

@Serializable
data class NasaAssetHrefDto(
    val href: String? = null
)
