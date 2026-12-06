package com.hardysaint.webclaw.data.network.api

import kotlinx.serialization.Serializable
import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Query
import retrofit2.http.Url

interface YouTubeApi {

    /**
     * Official public YouTube Atom XML feed (`https://www.youtube.com/feeds/videos.xml?channel_id=UC...`).
     * Requires zero API key and zero sign-in.
     */
    @Headers("Accept: application/atom+xml, application/xml, text/xml, */*;q=0.5")
    @GET
    suspend fun fetchAtomFeed(@Url url: String): ResponseBody

    @GET("youtube/v3/search")
    suspend fun searchVideos(
        @Query("key") apiKey: String,
        @Query("part") part: String = "snippet",
        @Query("type") type: String = "video",
        @Query("q") query: String,
        @Query("maxResults") maxResults: Int = 20,
        @Query("order") order: String = "relevance",
        @Query("safeSearch") safeSearch: String = "moderate",
        @Query("pageToken") pageToken: String? = null,
        @Query("publishedAfter") publishedAfter: String? = null
    ): YouTubeSearchResponseDto

    @GET("youtube/v3/videos")
    suspend fun getVideos(
        @Query("key") apiKey: String,
        @Query("part") part: String = "snippet,contentDetails",
        @Query("id") ids: String? = null,
        @Query("chart") chart: String? = null,
        @Query("maxResults") maxResults: Int = 20,
        @Query("pageToken") pageToken: String? = null
    ): YouTubeVideosResponseDto
}

@Serializable
data class YouTubeSearchResponseDto(
    val nextPageToken: String? = null,
    val pageInfo: YouTubePageInfoDto? = null,
    val items: List<YouTubeSearchItemDto> = emptyList()
)

@Serializable
data class YouTubeVideosResponseDto(
    val nextPageToken: String? = null,
    val pageInfo: YouTubePageInfoDto? = null,
    val items: List<YouTubeVideoItemDto> = emptyList()
)

@Serializable
data class YouTubePageInfoDto(
    val totalResults: Int? = null
)

@Serializable
data class YouTubeSearchItemDto(
    val id: YouTubeIdDto? = null,
    val snippet: YouTubeSnippetDto? = null
)

@Serializable
data class YouTubeIdDto(
    val videoId: String? = null
)

@Serializable
data class YouTubeVideoItemDto(
    val id: String = "",
    val snippet: YouTubeSnippetDto? = null,
    val contentDetails: YouTubeContentDetailsDto? = null
)

@Serializable
data class YouTubeSnippetDto(
    val publishedAt: String? = null,
    val channelId: String? = null,
    val title: String? = null,
    val description: String? = null,
    val channelTitle: String? = null,
    val tags: List<String> = emptyList(),
    val thumbnails: YouTubeThumbnailsDto? = null
)

@Serializable
data class YouTubeThumbnailsDto(
    val medium: YouTubeThumbDto? = null,
    val high: YouTubeThumbDto? = null,
    val standard: YouTubeThumbDto? = null,
    val maxres: YouTubeThumbDto? = null
)

@Serializable
data class YouTubeThumbDto(
    val url: String? = null,
    val width: Int? = null,
    val height: Int? = null
)

@Serializable
data class YouTubeContentDetailsDto(
    val duration: String? = null,
    val definition: String? = null,
    val licensedContent: Boolean? = null
)
