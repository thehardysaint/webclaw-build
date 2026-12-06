package com.hardysaint.webclaw.data.network.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Official SepiaSearch / PeerTube public federation search API (`https://sepiasearch.org/`).
 * Zero API key, zero sign-in required.
 */
interface PeerTubeApi {

    @GET("api/v1/search/videos")
    suspend fun searchVideos(
        @Query("search") search: String? = null,
        @Query("start") start: Int = 0,
        @Query("count") count: Int = 15,
        @Query("sort") sort: String = "-match",
        @Query("nsfw") nsfw: String = "false",
        @Query("startDate") startDate: String? = null
    ): PeerTubeSearchResponse
}

@Serializable
data class PeerTubeSearchResponse(
    val total: Int? = null,
    val data: List<PeerTubeVideoDto> = emptyList()
)

@Serializable
data class PeerTubeVideoDto(
    val id: Long? = null,
    val uuid: String? = null,
    val shortUUID: String? = null,
    val name: String? = null,
    val description: String? = null,
    val truncatedDescription: String? = null,
    val duration: Long? = null,
    val views: Long? = null,
    val likes: Long? = null,
    val nsfw: Boolean = false,
    val publishedAt: String? = null,
    val originallyPublishedAt: String? = null,
    val thumbnailUrl: String? = null,
    val thumbnailPath: String? = null,
    val previewUrl: String? = null,
    val previewPath: String? = null,
    val url: String? = null,
    val embedUrl: String? = null,
    val tags: List<String> = emptyList(),
    val category: PeerTubeLabelDto? = null,
    val licence: PeerTubeLabelDto? = null,
    val language: PeerTubeLabelDto? = null,
    val account: PeerTubeActorDto? = null,
    val channel: PeerTubeActorDto? = null
)

@Serializable
data class PeerTubeLabelDto(
    val label: String? = null
)

@Serializable
data class PeerTubeActorDto(
    val name: String? = null,
    val displayName: String? = null,
    val host: String? = null,
    val url: String? = null,
    @SerialName("hostRedundancyAllowed") val hostRedundancyAllowed: Boolean? = null
)
