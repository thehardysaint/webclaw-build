package com.hardysaint.webclaw.download

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hardysaint.webclaw.core.util.UrlValidator
import com.hardysaint.webclaw.data.database.dao.DownloadDao
import com.hardysaint.webclaw.di.StreamHttpClient
import com.hardysaint.webclaw.domain.model.DownloadFolderOption
import com.hardysaint.webclaw.domain.model.DownloadStatus
import com.hardysaint.webclaw.domain.repository.PreferencesRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

/**
 * Background media downloader backed by WorkManager + OkHttp.
 *
 * Stages bytes into an app-cache `.part` file so interrupted, failed, or canceled downloads can
 * seamlessly resume via HTTP `Range: bytes=<offset>-` (`206 Partial Content`) when retried. Once
 * all bytes arrive, the staged file is atomically written into Android `MediaStore` (API 29+) or
 * app-private Downloads (`FileProvider`) and the `.part` file is removed.
 */
@HiltWorker
class MediaDownloadWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted params: WorkerParameters,
    private val downloadDao: DownloadDao,
    @StreamHttpClient private val okHttpClient: OkHttpClient,
    private val preferencesRepository: PreferencesRepository,
    private val notifications: DownloadNotificationHelper
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val downloadId = inputData.getLong(KEY_DOWNLOAD_ID, -1L)
        if (downloadId <= 0L) return@withContext Result.failure()

        val record = downloadDao.getById(downloadId) ?: return@withContext Result.failure()
        val safeUrl = UrlValidator.sanitizeHttpsUrl(record.downloadUrl)
        if (safeUrl == null) {
            downloadDao.updateProgress(
                id = downloadId,
                status = DownloadStatus.FAILED.name,
                downloadedBytes = 0L,
                totalBytes = record.totalBytes,
                errorMessage = "Blocked unsafe download URL."
            )
            return@withContext Result.failure()
        }

        val prefs = preferencesRepository.preferences.first()
        val notifyEnabled = prefs.downloadNotifications

        val partFile = partialFileFor(appContext, downloadId).apply {
            parentFile?.mkdirs()
        }
        val existingOffset = if (partFile.exists()) partFile.length().coerceAtLeast(0L) else 0L

        downloadDao.updateProgress(
            id = downloadId,
            status = DownloadStatus.DOWNLOADING.name,
            downloadedBytes = existingOffset,
            totalBytes = record.totalBytes
        )
        if (notifyEnabled) {
            val initPct = if (record.totalBytes > 0L) {
                ((existingOffset * 100L) / record.totalBytes).toInt().coerceIn(0, 99)
            } else {
                0
            }
            notifications.showProgress(
                downloadId,
                record.title,
                initPct,
                indeterminate = record.totalBytes <= 0L
            )
        }

        var pendingUri: Uri? = null
        var currentBytes = existingOffset
        try {
            val (response, resumeOffset) = executeWithRangeFallback(safeUrl, existingOffset, partFile)
            response.use { resp ->
                if (!resp.isSuccessful) {
                    val msg = "Server returned HTTP ${resp.code}"
                    downloadDao.updateProgress(
                        id = downloadId,
                        status = DownloadStatus.FAILED.name,
                        downloadedBytes = currentBytes,
                        totalBytes = record.totalBytes,
                        errorMessage = msg
                    )
                    if (notifyEnabled) notifications.showFailed(downloadId, record.title, msg)
                    return@withContext if (resp.code >= 500 || resp.code == 429) Result.retry() else Result.failure()
                }

                val body = resp.body ?: throw IllegalStateException("Empty response body")
                val contentType = record.mimeType
                    ?: body.contentType()?.let { "${it.type}/${it.subtype}" }
                    ?: "application/octet-stream"

                val isResumed = resp.code == 206 && resumeOffset > 0L
                val remainingLength = body.contentLength().takeIf { it > 0L } ?: -1L
                val parsedRangeTotal = parseContentRangeTotal(resp.header("Content-Range"))
                val totalBytes = when {
                    parsedRangeTotal != null -> parsedRangeTotal
                    isResumed && remainingLength > 0L -> resumeOffset + remainingLength
                    remainingLength > 0L -> remainingLength
                    else -> record.totalBytes
                }

                // Basic free-space guard before streaming large media.
                val needed = if (totalBytes > 0L) (totalBytes - (if (isResumed) resumeOffset else 0L)).coerceAtLeast(0L) else 0L
                val freeCache = partFile.parentFile?.usableSpace ?: Long.MAX_VALUE
                if (needed > 0L && needed + MIN_FREE_HEADROOM_BYTES > freeCache) {
                    throw IllegalStateException("Not enough free storage space to download this file.")
                }

                if (!isResumed && partFile.exists()) {
                    partFile.delete()
                }
                currentBytes = if (isResumed) resumeOffset else 0L

                var lastReportMs = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(partFile, isResumed).use { output ->
                        while (true) {
                            if (isStopped) throw CancellationException("Download canceled")
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            currentBytes += read

                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 400L) {
                                lastReportMs = now
                                downloadDao.updateProgress(
                                    id = downloadId,
                                    status = DownloadStatus.DOWNLOADING.name,
                                    downloadedBytes = currentBytes,
                                    totalBytes = totalBytes
                                )
                                if (notifyEnabled) {
                                    val pct = if (totalBytes > 0L) {
                                        ((currentBytes * 100L) / totalBytes).toInt().coerceIn(0, 99)
                                    } else {
                                        0
                                    }
                                    notifications.showProgress(
                                        downloadId,
                                        record.title,
                                        pct,
                                        indeterminate = totalBytes <= 0L
                                    )
                                }
                            }
                        }
                        output.flush()
                    }
                }

                // Atomically commit staged file into MediaStore / Downloads folder.
                val target = openOutputTarget(
                    fileName = record.fileName,
                    mimeType = contentType,
                    folderOption = prefs.downloadFolder
                )
                pendingUri = target.uri

                partFile.inputStream().use { stagedIn ->
                    target.outputStream.use { destOut ->
                        stagedIn.copyTo(destOut, bufferSize = 32 * 1024)
                        destOut.flush()
                    }
                }
                target.onCommit()
                pendingUri = null
                partFile.delete()

                val finalSize = currentBytes
                downloadDao.updateProgress(
                    id = downloadId,
                    status = DownloadStatus.COMPLETED.name,
                    downloadedBytes = finalSize,
                    totalBytes = if (totalBytes > 0L) totalBytes else finalSize,
                    localUri = target.uri.toString(),
                    errorMessage = null
                )
                if (notifyEnabled) {
                    notifications.showCompleted(downloadId, record.title, record.fileName)
                }
                Result.success()
            }
        } catch (ce: CancellationException) {
            cleanupPending(pendingUri)
            // Keep partFile intact so tapping Retry/Resume continues via HTTP Range!
            downloadDao.updateProgress(
                id = downloadId,
                status = DownloadStatus.CANCELED.name,
                downloadedBytes = currentBytes,
                totalBytes = record.totalBytes,
                errorMessage = if (currentBytes > 0L) "Paused — tap Retry to resume" else "Download canceled"
            )
            Result.failure()
        } catch (e: Exception) {
            cleanupPending(pendingUri)
            val msg = e.message?.take(160) ?: "Download error"
            downloadDao.updateProgress(
                id = downloadId,
                status = DownloadStatus.FAILED.name,
                downloadedBytes = currentBytes,
                totalBytes = record.totalBytes,
                errorMessage = msg
            )
            if (notifyEnabled) notifications.showFailed(downloadId, record.title, msg)
            Result.failure()
        }
    }

    private fun executeWithRangeFallback(
        url: String,
        existingOffset: Long,
        partFile: File
    ): Pair<Response, Long> {
        if (existingOffset <= 0L) {
            val req = Request.Builder().url(url).get().build()
            return okHttpClient.newCall(req).execute() to 0L
        }
        val rangedReq = Request.Builder()
            .url(url)
            .header("Range", "bytes=$existingOffset-")
            .get()
            .build()
        val rangedResp = okHttpClient.newCall(rangedReq).execute()
        if (rangedResp.code == 416) {
            // Range no longer satisfiable (file changed or complete on server); restart cleanly.
            rangedResp.close()
            partFile.delete()
            val freshReq = Request.Builder().url(url).get().build()
            return okHttpClient.newCall(freshReq).execute() to 0L
        }
        val acceptedOffset = if (rangedResp.code == 206) existingOffset else 0L
        return rangedResp to acceptedOffset
    }

    private fun cleanupPending(uri: Uri?) {
        if (uri == null) return
        runCatching {
            if (uri.scheme == "content") {
                appContext.contentResolver.delete(uri, null, null)
            }
        }
    }

    private data class OutputTarget(
        val uri: Uri,
        val outputStream: OutputStream,
        val onCommit: () -> Unit
    )

    private fun openOutputTarget(
        fileName: String,
        mimeType: String,
        folderOption: DownloadFolderOption
    ): OutputTarget {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && folderOption != DownloadFolderOption.APP_PRIVATE) {
            val resolver = appContext.contentResolver
            val (collection, relativePath) = when {
                folderOption == DownloadFolderOption.DOWNLOADS_FOLDER ->
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_DOWNLOADS}/WebClaw"
                mimeType.startsWith("image/") ->
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_PICTURES}/WebClaw"
                mimeType.startsWith("video/") ->
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MOVIES}/WebClaw"
                else ->
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_DOWNLOADS}/WebClaw"
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val uri = resolver.insert(collection, values)
                ?: throw IllegalStateException("Could not create MediaStore destination file.")
            val stream = resolver.openOutputStream(uri)
                ?: throw IllegalStateException("Could not open MediaStore output stream.")
            return OutputTarget(
                uri = uri,
                outputStream = stream,
                onCommit = {
                    val finalize = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                    resolver.update(uri, finalize, null, null)
                }
            )
        }

        val dir = File(appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "WebClaw").apply {
            mkdirs()
        }
        val destFile = uniqueFile(dir, fileName)
        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            destFile
        )
        return OutputTarget(
            uri = uri,
            outputStream = destFile.outputStream(),
            onCommit = {}
        )
    }

    private fun uniqueFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val stem = fileName.substringBeforeLast('.')
        val ext = fileName.substringAfterLast('.', "")
        var counter = 1
        while (candidate.exists() && counter < 999) {
            val suffix = if (ext.isNotBlank() && stem != fileName) "${stem}_$counter.$ext" else "${fileName}_$counter"
            candidate = File(dir, suffix)
            counter++
        }
        return candidate
    }

    companion object {
        const val KEY_DOWNLOAD_ID = "download_id"
        private const val MIN_FREE_HEADROOM_BYTES = 16L * 1024L * 1024L

        fun partialFileFor(context: Context, downloadId: Long): File =
            File(File(context.cacheDir, "partial_downloads"), "dl_$downloadId.part")

        /**
         * Parses total byte length from an HTTP `Content-Range` header (e.g. `bytes 1024-2047/4096`).
         */
        internal fun parseContentRangeTotal(header: String?): Long? {
            if (header.isNullOrBlank()) return null
            val slash = header.lastIndexOf('/')
            if (slash < 0 || slash + 1 >= header.length) return null
            val raw = header.substring(slash + 1).trim()
            if (raw == "*") return null
            return raw.toLongOrNull()?.takeIf { it > 0L }
        }
    }
}
