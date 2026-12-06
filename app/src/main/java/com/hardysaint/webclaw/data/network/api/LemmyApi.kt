package com.hardysaint.webclaw.data.network.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Url

/**
 * Official Lemmy v3 public read API (federated Reddit-style communities, default `lemmy.world`).
 * Zero sign-in or API key required for public communities.
 */
interface LemmyApi {

    @GET
    suspend fun listPosts(
        @Url url: String,
        @Query("type_") type: String = "All",
        @Query("sort") sort: String = "Hot",
        @Query("limit") limit: Int = 25,
        @Query("page_cursor") pageCursor: String? = null
    ): LemmyPostListResponse

    @GET
    suspend fun searchPosts(
        @Url url: String,
        @Query("q") query: String,
        @Query("type_") type: String = "Posts",
        @Query("sort") sort: String = "TopAll",
        @Query("limit") limit: Int = 25,
        @Query("page") page: Int = 1
    ): LemmySearchResponse
}

@Serializable
data class LemmyPostListResponse(
    val posts: List<LemmyPostViewDto> = emptyList(),
    @SerialName("next_page") val nextPage: String? = null
)

@Serializable
data class LemmySearchResponse(
    val posts: List<LemmyPostViewDto> = emptyList()
)

@Serializable
data class LemmyPostViewDto(
    val post: LemmyPostDto? = null,
    val creator: LemmyCreatorDto? = null,
    val community: LemmyCommunityDto? = null
)

@Serializable
data class LemmyPostDto(
    val id: Long? = null,
    val name: String? = null,
    val url: String? = null,
    val body: String? = null,
    @SerialName("thumbnail_url") val thumbnailUrl: String? = null,
    @SerialName("ap_id") val apId: String? = null,
    @SerialName("url_content_type") val urlContentType: String? = null,
    val nsfw: Boolean = false,
    val removed: Boolean = false,
    val deleted: Boolean = false,
    val published: String? = null
)

@Serializable
data class LemmyCreatorDto(
    val name: String? = null,
    @SerialName("display_name") val displayName: String? = null,
    @SerialName("actor_id") val actorId: String? = null
)

@Serializable
data class LemmyCommunityDto(
    val name: String? = null,
    val title: String? = null,
    val nsfw: Boolean = false
)
