package com.hardysaint.webclaw.data.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.hardysaint.webclaw.domain.model.DownloadPermission
import com.hardysaint.webclaw.domain.model.DownloadRecord
import com.hardysaint.webclaw.domain.model.DownloadStatus
import com.hardysaint.webclaw.domain.model.LicenseInfo
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackMode
import com.hardysaint.webclaw.domain.model.ProviderId

@Entity(
    tableName = "saved_media",
    indices = [
        Index("isBookmarked"),
        Index("isFavorite"),
        Index("providerId"),
        Index("mediaType"),
        Index("savedAt")
    ]
)
data class SavedMediaEntity(
    @PrimaryKey val id: String,
    val providerId: String,
    val externalId: String,
    val title: String,
    val description: String?,
    val mediaType: String,
    val thumbnailUrl: String,
    val previewUrl: String?,
    val fullUrl: String?,
    val streamUrl: String?,
    val sourceUrl: String,
    val sourceDomain: String?,
    val author: String?,
    val authorUrl: String?,
    val publishedAt: String?,
    val width: Int?,
    val height: Int?,
    val durationMs: Long?,
    val fileSizeBytes: Long?,
    val mimeType: String?,
    val formatLabel: String?,
    val licenseShortName: String?,
    val licenseUrl: String?,
    val licenseAttribution: String?,
    val licenseRequiresAttribution: Boolean,
    val tagsSerialized: String,
    val playbackMode: String,
    val downloadPermission: String,
    val isBookmarked: Boolean,
    val isFavorite: Boolean,
    val savedAt: Long,
    val updatedAt: Long
) {
    fun toDomain(): MediaItem {
        val provider = ProviderId.fromId(providerId) ?: ProviderId.WIKIMEDIA
        val type = runCatching { MediaType.valueOf(mediaType) }.getOrDefault(MediaType.IMAGE)
        val playback = runCatching { PlaybackMode.valueOf(playbackMode) }.getOrDefault(PlaybackMode.IMAGE_VIEWER)
        val dlPerm = runCatching { DownloadPermission.valueOf(downloadPermission) }.getOrDefault(DownloadPermission.ALLOWED)
        val license = licenseShortName?.takeIf { it.isNotBlank() }?.let {
            LicenseInfo(
                shortName = it,
                url = licenseUrl,
                attributionText = licenseAttribution,
                requiresAttribution = licenseRequiresAttribution
            )
        }
        val tags = if (tagsSerialized.isBlank()) {
            emptyList()
        } else {
            tagsSerialized.split("\u001F").filter { it.isNotBlank() }
        }
        return MediaItem(
            id = id,
            providerId = provider,
            externalId = externalId,
            title = title,
            description = description,
            mediaType = type,
            thumbnailUrl = thumbnailUrl,
            previewUrl = previewUrl,
            fullUrl = fullUrl,
            streamUrl = streamUrl,
            sourceUrl = sourceUrl,
            sourceDomain = sourceDomain,
            author = author,
            authorUrl = authorUrl,
            publishedAt = publishedAt,
            width = width,
            height = height,
            durationMs = durationMs,
            fileSizeBytes = fileSizeBytes,
            mimeType = mimeType,
            formatLabel = formatLabel,
            license = license,
            tags = tags,
            playbackMode = playback,
            downloadPermission = dlPerm,
            // Videos (e.g. NASA / Internet Archive) store poster URL in fullUrl before stream resolution;
            // only treat them as resolved once a playable streamUrl is actually persisted.
            detailsResolved = if (playback == PlaybackMode.IN_APP_VIDEO) {
                !streamUrl.isNullOrBlank()
            } else {
                !fullUrl.isNullOrBlank()
            }
        )
    }

    companion object {
        fun fromDomain(
            item: MediaItem,
            isBookmarked: Boolean,
            isFavorite: Boolean,
            savedAt: Long = System.currentTimeMillis(),
            updatedAt: Long = System.currentTimeMillis()
        ): SavedMediaEntity = SavedMediaEntity(
            id = item.id,
            providerId = item.providerId.id,
            externalId = item.externalId,
            title = item.title,
            description = item.description,
            mediaType = item.mediaType.name,
            thumbnailUrl = item.thumbnailUrl,
            previewUrl = item.previewUrl,
            fullUrl = item.fullUrl,
            streamUrl = item.streamUrl,
            sourceUrl = item.sourceUrl,
            sourceDomain = item.sourceDomain,
            author = item.author,
            authorUrl = item.authorUrl,
            publishedAt = item.publishedAt,
            width = item.width,
            height = item.height,
            durationMs = item.durationMs,
            fileSizeBytes = item.fileSizeBytes,
            mimeType = item.mimeType,
            formatLabel = item.formatLabel,
            licenseShortName = item.license?.shortName,
            licenseUrl = item.license?.url,
            licenseAttribution = item.license?.attributionText,
            licenseRequiresAttribution = item.license?.requiresAttribution ?: true,
            tagsSerialized = item.tags.joinToString("\u001F"),
            playbackMode = item.playbackMode.name,
            downloadPermission = item.downloadPermission.name,
            isBookmarked = isBookmarked,
            isFavorite = isFavorite,
            savedAt = savedAt,
            updatedAt = updatedAt
        )
    }
}

@Entity(
    tableName = "collections",
    indices = [Index("updatedAt")]
)
data class CollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String?,
    val coverImageUrl: String?,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "collection_media_cross_ref",
    primaryKeys = ["collectionId", "mediaId"],
    foreignKeys = [
        ForeignKey(
            entity = CollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collectionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SavedMediaEntity::class,
            parentColumns = ["id"],
            childColumns = ["mediaId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("collectionId"), Index("mediaId"), Index("addedAt")]
)
data class CollectionMediaCrossRef(
    val collectionId: Long,
    val mediaId: String,
    val addedAt: Long
)

data class CollectionSummaryRow(
    val id: Long,
    val name: String,
    val description: String?,
    val coverImageUrl: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val itemCount: Int
)

@Entity(
    tableName = "search_history",
    indices = [Index(value = ["normalizedQuery"], unique = true), Index("timestamp")]
)
data class SearchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val query: String,
    val normalizedQuery: String,
    val timestamp: Long
)

@Entity(
    tableName = "view_history",
    indices = [Index("viewedAt"), Index("providerId")]
)
data class ViewHistoryEntity(
    @PrimaryKey val mediaId: String,
    val providerId: String,
    val externalId: String,
    val title: String,
    val mediaType: String,
    val thumbnailUrl: String,
    val previewUrl: String?,
    val fullUrl: String?,
    val streamUrl: String?,
    val sourceUrl: String,
    val sourceDomain: String?,
    val author: String?,
    val width: Int?,
    val height: Int?,
    val durationMs: Long?,
    val mimeType: String?,
    val formatLabel: String?,
    val licenseShortName: String?,
    val playbackMode: String,
    val downloadPermission: String,
    val viewedAt: Long
) {
    fun toMediaItem(): MediaItem {
        val playback = runCatching { PlaybackMode.valueOf(playbackMode) }.getOrDefault(PlaybackMode.IMAGE_VIEWER)
        return MediaItem(
            id = mediaId,
            providerId = ProviderId.fromId(providerId) ?: ProviderId.WIKIMEDIA,
            externalId = externalId,
            title = title,
            mediaType = runCatching { MediaType.valueOf(mediaType) }.getOrDefault(MediaType.IMAGE),
            thumbnailUrl = thumbnailUrl,
            previewUrl = previewUrl,
            fullUrl = fullUrl,
            streamUrl = streamUrl,
            sourceUrl = sourceUrl,
            sourceDomain = sourceDomain,
            author = author,
            width = width,
            height = height,
            durationMs = durationMs,
            mimeType = mimeType,
            formatLabel = formatLabel,
            license = licenseShortName?.let { LicenseInfo(shortName = it) },
            playbackMode = playback,
            downloadPermission = runCatching { DownloadPermission.valueOf(downloadPermission) }.getOrDefault(DownloadPermission.ALLOWED),
            detailsResolved = if (playback == PlaybackMode.IN_APP_VIDEO) {
                !streamUrl.isNullOrBlank()
            } else {
                !fullUrl.isNullOrBlank()
            }
        )
    }

    companion object {
        fun fromDomain(item: MediaItem, viewedAt: Long = System.currentTimeMillis()): ViewHistoryEntity =
            ViewHistoryEntity(
                mediaId = item.id,
                providerId = item.providerId.id,
                externalId = item.externalId,
                title = item.title,
                mediaType = item.mediaType.name,
                thumbnailUrl = item.thumbnailUrl,
                previewUrl = item.previewUrl,
                fullUrl = item.fullUrl,
                streamUrl = item.streamUrl,
                sourceUrl = item.sourceUrl,
                sourceDomain = item.sourceDomain,
                author = item.author,
                width = item.width,
                height = item.height,
                durationMs = item.durationMs,
                mimeType = item.mimeType,
                formatLabel = item.formatLabel,
                licenseShortName = item.license?.shortName,
                playbackMode = item.playbackMode.name,
                downloadPermission = item.downloadPermission.name,
                viewedAt = viewedAt
            )
    }
}

@Entity(
    tableName = "downloads",
    indices = [Index("mediaId"), Index("status"), Index("createdAt")]
)
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mediaId: String,
    val providerId: String,
    val title: String,
    val thumbnailUrl: String,
    val sourceUrl: String,
    val downloadUrl: String,
    val mimeType: String?,
    val fileName: String,
    val localUri: String?,
    val destinationFolder: String,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val status: String,
    val errorMessage: String?,
    val workRequestId: String?,
    val createdAt: Long,
    val updatedAt: Long
) {
    fun toDomain(): DownloadRecord = DownloadRecord(
        id = id,
        mediaId = mediaId,
        providerId = ProviderId.fromId(providerId) ?: ProviderId.WIKIMEDIA,
        title = title,
        thumbnailUrl = thumbnailUrl,
        sourceUrl = sourceUrl,
        downloadUrl = downloadUrl,
        mimeType = mimeType,
        fileName = fileName,
        localUri = localUri,
        destinationFolder = destinationFolder,
        totalBytes = totalBytes,
        downloadedBytes = downloadedBytes,
        status = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.FAILED),
        errorMessage = errorMessage,
        workRequestId = workRequestId,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}
