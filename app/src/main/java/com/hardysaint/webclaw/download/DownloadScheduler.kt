package com.hardysaint.webclaw.download

import android.content.Context
import androidx.core.net.toUri
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

interface DownloadScheduler {
    fun schedule(downloadId: Long): String
    fun cancel(workRequestId: String)
    fun deleteLocalFile(localUri: String)
    fun deletePartialFile(downloadId: Long) {}
}

@Singleton
class WorkManagerDownloadScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) : DownloadScheduler {

    override fun schedule(downloadId: Long): String {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val input = Data.Builder()
            .putLong(MediaDownloadWorker.KEY_DOWNLOAD_ID, downloadId)
            .build()

        val request = OneTimeWorkRequestBuilder<MediaDownloadWorker>()
            .setConstraints(constraints)
            .setInputData(input)
            .addTag("webclaw_download_$downloadId")
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "webclaw_dl_$downloadId",
            ExistingWorkPolicy.REPLACE,
            request
        )
        return request.id.toString()
    }

    override fun cancel(workRequestId: String) {
        runCatching {
            WorkManager.getInstance(context).cancelWorkById(UUID.fromString(workRequestId))
        }
    }

    override fun deleteLocalFile(localUri: String) {
        runCatching {
            val uri = localUri.toUri()
            if (uri.scheme == "content") {
                context.contentResolver.delete(uri, null, null)
            } else if (uri.scheme == "file" && uri.path != null) {
                File(uri.path!!).delete()
            }
        }
    }

    override fun deletePartialFile(downloadId: Long) {
        runCatching {
            MediaDownloadWorker.partialFileFor(context, downloadId).delete()
        }
    }
}
