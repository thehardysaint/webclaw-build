package com.hardysaint.webclaw.data.network.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface InternetArchiveApi {

    @GET("advancedsearch.php")
    suspend fun search(
        @Query("q") query: String,
        @Query("fl[]") fields: List<String> = DEFAULT_FIELDS,
        @Query("sort[]") sort: String? = null,
        @Query("rows") rows: Int = 20,
        @Query("page") page: Int = 1,
        @Query("output") output: String = "json"
    ): ArchiveSearchResponseDto

    @GET("metadata/{identifier}")
    suspend fun getMetadata(
        @Path("identifier") identifier: String
    ): ArchiveMetadataResponseDto

    companion object {
        val DEFAULT_FIELDS = listOf(
            "identifier",
            "title",
            "description",
            "creator",
            "mediatype",
            "date",
            "publicdate",
            "licenseurl",
            "rights",
            "subject",
            "item_size",
            "format"
        )
    }
}

@Serializable
data class ArchiveSearchResponseDto(
    val response: ArchiveSearchBodyDto? = null
)

@Serializable
data class ArchiveSearchBodyDto(
    val numFound: Int? = null,
    val start: Int? = null,
    val docs: List<ArchiveDocDto> = emptyList()
)

@Serializable
data class ArchiveDocDto(
    val identifier: String = "",
    val title: JsonElement? = null,
    val description: JsonElement? = null,
    val creator: JsonElement? = null,
    val mediatype: String? = null,
    val date: String? = null,
    val publicdate: String? = null,
    val licenseurl: String? = null,
    val rights: JsonElement? = null,
    val subject: JsonElement? = null,
    @SerialName("item_size") val itemSize: Long? = null,
    val format: JsonElement? = null
)

@Serializable
data class ArchiveMetadataResponseDto(
    val server: String? = null,
    val dir: String? = null,
    val metadata: ArchiveDocDto? = null,
    val files: List<ArchiveFileDto> = emptyList()
)

@Serializable
data class ArchiveFileDto(
    val name: String = "",
    val source: String? = null,
    val format: String? = null,
    val size: JsonElement? = null,
    val length: JsonElement? = null,
    val width: JsonElement? = null,
    val height: JsonElement? = null
)
