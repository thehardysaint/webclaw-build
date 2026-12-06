package com.hardysaint.webclaw.data.network.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query
import retrofit2.http.Url

/**
 * Official Mastodon REST API v1 (`GET /api/v1/timelines/public` & `/tag/:hashtag`).
 * Works without sign-in on public instances (default `mastodon.social`) and supports any
 * user-selected HTTPS instance host plus an optional Bearer access token.
 */
interface MastodonApi {

    @GET
    suspend fun getTimeline(
        @Url url: String,
        @Header("Authorization") authorization: String? = null,
        @Query("only_media") onlyMedia: Boolean = true,
        @Query("limit") limit: Int = 20,
        @Query("max_id") maxId: String? = null
    ): List<MastodonStatusDto>
}

@Serializable
data class MastodonStatusDto(
    val id: String? = null,
    val url: String? = null,
    val uri: String? = null,
    val content: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    val sensitive: Boolean = false,
    @SerialName("spoiler_text") val spoilerText: String? = null,
    val account: MastodonAccountDto? = null,
    val tags: List<MastodonTagDto> = emptyList(),
    @SerialName("media_attachments") val mediaAttachments: List<MastodonMediaDto> = emptyList()
)

@Serializable
data class MastodonAccountDto(
    val username: String? = null,
    val acct: String? = null,
    @SerialName("display_name") val displayName: String? = null,
    val url: String? = null
)

@Serializable
data class MastodonTagDto(
    val name: String? = null
)

@Serializable
data class MastodonMediaDto(
    val id: String? = null,
    val type: String? = null,
    val url: String? = null,
    @SerialName("preview_url") val previewUrl: String? = null,
    @SerialName("remote_url") val remoteUrl: String? = null,
    val description: String? = null,
    val meta: MastodonMediaMetaDto? = null
)

@Serializable
data class MastodonMediaMetaDto(
    val original: MastodonDimensionsDto? = null,
    val small: MastodonDimensionsDto? = null
)

@Serializable
data class MastodonDimensionsDto(
    val width: Int? = null,
    val height: Int? = null,
    val duration: Double? = null
)
