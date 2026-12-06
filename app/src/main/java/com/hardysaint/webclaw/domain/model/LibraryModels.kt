package com.hardysaint.webclaw.domain.model

data class MediaCollection(
    val id: Long = 0L,
    val name: String,
    val description: String? = null,
    val coverImageUrl: String? = null,
    val itemCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class CollectionDetail(
    val collection: MediaCollection,
    val items: List<MediaItem>
)

enum class SavedSortOrder(val label: String) {
    RECENTLY_SAVED("Recently saved"),
    TITLE_ASC("Title A–Z"),
    PROVIDER("Provider"),
    MEDIA_TYPE("Media type")
}

enum class DownloadStatus(val label: String) {
    QUEUED("Queued"),
    DOWNLOADING("Downloading"),
    PAUSED("Paused"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELED("Canceled")
}

data class DownloadRecord(
    val id: Long = 0L,
    val mediaId: String,
    val providerId: ProviderId,
    val title: String,
    val thumbnailUrl: String,
    val sourceUrl: String,
    val downloadUrl: String,
    val mimeType: String?,
    val fileName: String,
    val localUri: String? = null,
    val destinationFolder: String,
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val errorMessage: String? = null,
    val workRequestId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val progressFraction: Float
        get() = if (totalBytes > 0L) {
            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

data class SearchHistoryItem(
    val id: Long,
    val query: String,
    val timestamp: Long
)

data class ViewHistoryItem(
    val media: MediaItem,
    val viewedAt: Long
)
