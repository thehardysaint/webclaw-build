package com.hardysaint.webclaw.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType

@Entity(tableName = "browsing_history", indices = [Index(value = ["lastViewedAt"])])
data class BrowsingHistoryEntity(
    @PrimaryKey val id: String,
    val providerId: String,
    val sourceId: String,
    val title: String,
    val thumbnailUrl: String,
    val mediaUrl: String,
    val sourceUrl: String,
    val mediaType: String,
    val description: String?,
    val creator: String?,
    val attribution: String?,
    val licenseName: String?,
    val licenseUrl: String?,
    val mimeType: String?,
    val width: Int?,
    val height: Int?,
    val fileSizeBytes: Long?,
    val publishedAt: String?,
    val lastViewedAt: Long,
)

fun MediaItem.toHistoryEntity(viewedAt: Long = System.currentTimeMillis()): BrowsingHistoryEntity =
    BrowsingHistoryEntity(
        id = id,
        providerId = providerId,
        sourceId = sourceId,
        title = title,
        thumbnailUrl = thumbnailUrl,
        mediaUrl = mediaUrl,
        sourceUrl = sourceUrl,
        mediaType = mediaType.name,
        description = description,
        creator = creator,
        attribution = attribution,
        licenseName = licenseName,
        licenseUrl = licenseUrl,
        mimeType = mimeType,
        width = width,
        height = height,
        fileSizeBytes = fileSizeBytes,
        publishedAt = publishedAt,
        lastViewedAt = viewedAt,
    )

fun BrowsingHistoryEntity.toMediaItem(): MediaItem = MediaItem(
    id = id,
    providerId = providerId,
    sourceId = sourceId,
    title = title,
    thumbnailUrl = thumbnailUrl,
    mediaUrl = mediaUrl,
    sourceUrl = sourceUrl,
    mediaType = runCatching { MediaType.valueOf(mediaType) }.getOrDefault(MediaType.OTHER),
    description = description,
    creator = creator,
    attribution = attribution,
    licenseName = licenseName,
    licenseUrl = licenseUrl,
    mimeType = mimeType,
    width = width,
    height = height,
    fileSizeBytes = fileSizeBytes,
    publishedAt = publishedAt,
)
