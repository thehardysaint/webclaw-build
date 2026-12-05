package com.hardysaint.webclaw.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType

@Entity(
    tableName = "saved_media",
    indices = [
        Index(value = ["savedAt"]),
        Index(value = ["providerId", "sourceId"], unique = true),
    ],
)
data class SavedMediaEntity(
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
    val savedAt: Long,
    val isFavorite: Boolean = false,
)

fun MediaItem.toSavedEntity(
    savedAt: Long = System.currentTimeMillis(),
    isFavorite: Boolean = false,
): SavedMediaEntity = SavedMediaEntity(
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
    savedAt = savedAt,
    isFavorite = isFavorite,
)

fun SavedMediaEntity.toMediaItem(): MediaItem = MediaItem(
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
