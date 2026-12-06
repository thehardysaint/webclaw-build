package com.hardysaint.webclaw.data.repository

import com.hardysaint.webclaw.core.util.FormatUtils
import com.hardysaint.webclaw.core.util.UrlValidator
import com.hardysaint.webclaw.data.database.dao.DownloadDao
import com.hardysaint.webclaw.data.database.entity.DownloadEntity
import com.hardysaint.webclaw.domain.model.DownloadPermission
import com.hardysaint.webclaw.domain.model.DownloadRecord
import com.hardysaint.webclaw.domain.model.DownloadStatus
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.repository.DownloadRepository
import com.hardysaint.webclaw.domain.repository.MediaDiscoveryRepository
import com.hardysaint.webclaw.domain.repository.PreferencesRepository
import com.hardysaint.webclaw.download.DownloadScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadRepositoryImpl @Inject constructor(
    private val downloadDao: DownloadDao,
    private val discoveryRepository: MediaDiscoveryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val scheduler: DownloadScheduler
) : DownloadRepository {

    override fun observeDownloads(): Flow<List<DownloadRecord>> =
        downloadDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override fun observeCompletedDownloads(): Flow<List<DownloadRecord>> =
        downloadDao.observeCompleted().map { rows -> rows.map { it.toDomain() } }

    override fun observeDownloadForMedia(mediaId: String): Flow<DownloadRecord?> =
        downloadDao.observeLatestForMedia(mediaId).map { it?.toDomain() }

    override suspend fun enqueueDownload(item: MediaItem): Result<DownloadRecord> {
        if (item.downloadPermission != DownloadPermission.ALLOWED) {
            return Result.failure(
                IllegalStateException(
                    item.downloadPermission.reason ?: "Direct download is not authorized for this item."
                )
            )
        }

        val existing = downloadDao.getLatestForMedia(item.id)
        if (existing != null) {
            val status = runCatching { DownloadStatus.valueOf(existing.status) }.getOrNull()
            if (status == DownloadStatus.QUEUED || status == DownloadStatus.DOWNLOADING) {
                return Result.success(existing.toDomain())
            }
            if (status == DownloadStatus.COMPLETED && !existing.localUri.isNullOrBlank()) {
                return Result.failure(
                    DuplicateDownloadException("Already downloaded as ${existing.fileName}.")
                )
            }
        }

        val resolved = if (item.bestDownloadUrl == null || !item.detailsResolved) {
            discoveryRepository.getMediaDetails(item.id) ?: item
        } else {
            item
        }

        val rawDownloadUrl = resolved.bestDownloadUrl
            ?: return Result.failure(
                IllegalStateException("No direct downloadable file URL is available for this item.")
            )
        val safeUrl = UrlValidator.sanitizeHttpsUrl(rawDownloadUrl)
            ?: return Result.failure(IllegalArgumentException("Unsafe or invalid download URL."))

        val ext = FormatUtils.extensionFromMime(resolved.mimeType)
            ?: safeUrl.substringBefore('?').substringAfterLast('.', "").takeIf { it.length in 2..5 }
            ?: "bin"
        val fileName = FormatUtils.sanitizeFileName(resolved.title, ext)
        val folderOption = preferencesRepository.preferences.first().downloadFolder
        val now = System.currentTimeMillis()

        val id = downloadDao.insert(
            DownloadEntity(
                mediaId = resolved.id,
                providerId = resolved.providerId.id,
                title = resolved.title,
                thumbnailUrl = resolved.thumbnailUrl,
                sourceUrl = resolved.sourceUrl,
                downloadUrl = safeUrl,
                mimeType = resolved.mimeType,
                fileName = fileName,
                localUri = null,
                destinationFolder = folderOption.relativeDir,
                totalBytes = resolved.fileSizeBytes ?: -1L,
                downloadedBytes = 0L,
                status = DownloadStatus.QUEUED.name,
                errorMessage = null,
                workRequestId = null,
                createdAt = now,
                updatedAt = now
            )
        )

        val workId = scheduler.schedule(id)
        downloadDao.attachWorkRequest(id, workId, DownloadStatus.QUEUED.name, now)
        val created = downloadDao.getById(id)!!.toDomain()
        return Result.success(created)
    }

    override suspend fun retryDownload(downloadId: Long): Result<Unit> {
        val entity = downloadDao.getById(downloadId)
            ?: return Result.failure(IllegalArgumentException("Download entry not found."))
        val workId = scheduler.schedule(downloadId)
        downloadDao.attachWorkRequest(downloadId, workId, DownloadStatus.QUEUED.name)
        return Result.success(Unit)
    }

    override suspend fun cancelDownload(downloadId: Long) {
        val entity = downloadDao.getById(downloadId) ?: return
        entity.workRequestId?.let(scheduler::cancel)
        downloadDao.updateProgress(
            id = downloadId,
            status = DownloadStatus.CANCELED.name,
            downloadedBytes = entity.downloadedBytes,
            totalBytes = entity.totalBytes,
            errorMessage = "Canceled by user"
        )
    }

    override suspend fun deleteDownload(downloadId: Long, deleteLocalFile: Boolean) {
        val entity = downloadDao.getById(downloadId) ?: return
        if (entity.status == DownloadStatus.QUEUED.name || entity.status == DownloadStatus.DOWNLOADING.name) {
            entity.workRequestId?.let(scheduler::cancel)
        }
        if (deleteLocalFile && !entity.localUri.isNullOrBlank()) {
            scheduler.deleteLocalFile(entity.localUri)
        }
        scheduler.deletePartialFile(downloadId)
        downloadDao.deleteById(downloadId)
    }

    override suspend fun clearCompletedHistory() {
        downloadDao.clearFinished()
    }
}

class DuplicateDownloadException(message: String) : IllegalStateException(message)
