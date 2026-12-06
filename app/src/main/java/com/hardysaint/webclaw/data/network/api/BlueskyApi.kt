package com.hardysaint.webclaw.data.network.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Url

/**
 * Official Bluesky / AT Protocol XRPC API.
 * - `public.api.bsky.app`: unauthenticated `getFeed` & `getAuthorFeed` (zero sign-in).
 * - `bsky.social`: optional `createSession` / `refreshSession` via user's free App Password.
 * - `api.bsky.app`: authenticated `searchPosts` when the user opts to sign in.
 */
interface BlueskyApi {

    @GET
    suspend fun getFeed(
        @Url url: String = "https://public.api.bsky.app/xrpc/app.bsky.feed.getFeed",
        @Query("feed") feedUri: String,
        @Query("limit") limit: Int = 30,
        @Query("cursor") cursor: String? = null
    ): BlueskyFeedResponse

    @POST
    suspend fun createSession(
        @Url url: String = "https://bsky.social/xrpc/com.atproto.server.createSession",
        @Body body: BlueskyCreateSessionRequest
    ): BlueskySessionResponse

    @POST
    suspend fun refreshSession(
        @Url url: String = "https://bsky.social/xrpc/com.atproto.server.refreshSession",
        @Header("Authorization") bearerRefresh: String
    ): BlueskySessionResponse

    @GET
    suspend fun searchPosts(
        @Url url: String = "https://api.bsky.app/xrpc/app.bsky.feed.searchPosts",
        @Header("Authorization") bearerAccess: String,
        @Query("q") query: String,
        @Query("sort") sort: String = "top",
        @Query("limit") limit: Int = 25,
        @Query("cursor") cursor: String? = null
    ): BlueskySearchResponse
}

@Serializable
data class BlueskyCreateSessionRequest(
    val identifier: String,
    val password: String
)

@Serializable
data class BlueskySessionResponse(
    val accessJwt: String,
    val refreshJwt: String,
    val did: String? = null,
    val handle: String? = null
)

@Serializable
data class BlueskyFeedResponse(
    val cursor: String? = null,
    val feed: List<BlueskyFeedItemDto> = emptyList()
)

@Serializable
data class BlueskySearchResponse(
    val cursor: String? = null,
    val posts: List<BlueskyPostDto> = emptyList()
)

@Serializable
data class BlueskyFeedItemDto(
    val post: BlueskyPostDto? = null
)

@Serializable
data class BlueskyPostDto(
    val uri: String? = null,
    val cid: String? = null,
    val author: BlueskyAuthorDto? = null,
    val record: BlueskyRecordDto? = null,
    val embed: JsonObject? = null,
    val indexedAt: String? = null,
    val labels: List<BlueskyLabelDto> = emptyList()
)

@Serializable
data class BlueskyAuthorDto(
    val did: String? = null,
    val handle: String? = null,
    val displayName: String? = null
)

@Serializable
data class BlueskyRecordDto(
    val text: String? = null,
    val createdAt: String? = null,
    val langs: List<String> = emptyList()
)

@Serializable
data class BlueskyLabelDto(
    @SerialName("val") val value: String? = null
)
