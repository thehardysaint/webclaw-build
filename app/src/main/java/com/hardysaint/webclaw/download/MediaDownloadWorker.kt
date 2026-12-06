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
import java.io.File
import java.io.OutputStream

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

        downloadDao.updateProgress(
            id = downloadId,
            status = DownloadStatus.DOWNLOADING.name,
            downloadedBytes = 0L,
            totalBytes = record.totalBytes
        )
        if (notifyEnabled) {
            notifications.showProgress(downloadId, record.title, 0, indeterminate = true)
        }

        var pendingUri: Uri? = null
        try {
            val request = Request.Builder().url(safeUrl).get().build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val msg = "Server returned HTTP ${response.code}"
                    downloadDao.updateProgress(
                        id = downloadId,
                        status = DownloadStatus.FAILED.name,
                        downloadedBytes = 0L,
                        totalBytes = record.totalBytes,
                        errorMessage = msg
                    )
                    if (notifyEnabled) notifications.showFailed(downloadId, record.title, msg)
                    return@withContext if (response.code >= 500) Result.retry() else Result.failure()
                }

                val body = response.body ?: throw IllegalStateException("Empty response body")
                val contentType = record.mimeType
                    ?: body.contentType()?.let { "${it.type}/${it.subtype}" }
                    ?: "application/octet-stream"
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: record.totalBytes

                val target = openOutputTarget(
                    fileName = record.fileName,
                    mimeType = contentType,
                    folderOption = prefs.downloadFolder
                )
                pendingUri = target.uri

                var downloaded = 0L
                var lastReportMs = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    target.outputStream.use { output ->
                        while (true) {
                            if (isStopped) throw CancellationException("Download canceled")
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 400L) {
                                lastReportMs = now
                                downloadDao.updateProgress(
                                    id = downloadId,
                                    status = DownloadStatus.DOWNLOADING.name,
                                    downloadedBytes = downloaded,
                                    totalBytes = totalBytes
                                )
                                if (notifyEnabled) {
                                    val pct = if (totalBytes > 0L) ((downloaded * 100L) / totalBytes).toInt() else 0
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

                target.onCommit()
                pendingUri = null

                downloadDao.updateProgress(
                    id = downloadId,
                    status = DownloadStatus.COMPLETED.name,
                    downloadedBytes = downloaded,
                    totalBytes = if (totalBytes > 0L) totalBytes else downloaded,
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
            downloadDao.updateProgress(
                id = downloadId,
                status = DownloadStatus.CANCELED.name,
                downloadedBytes = 0L,
                totalBytes = record.totalBytes,
                errorMessage = "Download canceled"
            )
            Result.failure()
        } catch (e: Exception) {
            cleanupPending(pendingUri)
            val msg = e.message?.take(160) ?: "Download error"
            downloadDao.updateProgress(
                id = downloadId,
                status = DownloadStatus.FAILED.name,
                downloadedBytes = 0L,
                totalBytes = record.totalBytes,
                errorMessage = msg
            )
            if (notifyEnabled) notifications.showFailed(downloadId, record.title, msg)
            Result.failure()
        }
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
    }
}
