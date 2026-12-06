package com.hardysaint.webclaw.ui.screens.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hardysaint.webclaw.ui.components.WebClawMediaImage
import com.hardysaint.webclaw.core.util.ExternalActions
import com.hardysaint.webclaw.core.util.FormatUtils
import com.hardysaint.webclaw.domain.model.DownloadRecord
import com.hardysaint.webclaw.domain.model.DownloadStatus
import com.hardysaint.webclaw.domain.repository.DownloadRepository
import com.hardysaint.webclaw.ui.components.EmptyStateView
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val downloadRepository: DownloadRepository
) : ViewModel() {

    val downloads: StateFlow<List<DownloadRecord>> = downloadRepository.observeDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun cancel(id: Long) {
        viewModelScope.launch {
            downloadRepository.cancelDownload(id)
            _messages.tryEmit("Download canceled")
        }
    }

    fun retry(id: Long) {
        viewModelScope.launch {
            downloadRepository.retryDownload(id)
                .onSuccess { _messages.tryEmit("Retrying download…") }
                .onFailure { _messages.tryEmit(it.message ?: "Retry failed") }
        }
    }

    fun delete(id: Long, deleteFile: Boolean) {
        viewModelScope.launch {
            downloadRepository.deleteDownload(id, deleteFile)
            _messages.tryEmit(if (deleteFile) "Deleted download & file" else "Removed from history")
        }
    }

    fun clearFinished() {
        viewModelScope.launch {
            downloadRepository.clearCompletedHistory()
            _messages.tryEmit("Cleared finished history entries")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    onBack: () -> Unit,
    viewModel: DownloadsViewModel = hiltViewModel()
) {
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Downloads") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (downloads.any { it.status in setOf(DownloadStatus.COMPLETED, DownloadStatus.FAILED, DownloadStatus.CANCELED) }) {
                        TextButton(onClick = viewModel::clearFinished) {
                            Text("Clear finished")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (downloads.isEmpty()) {
            EmptyStateView(
                icon = Icons.Outlined.Download,
                title = "No downloads yet",
                subtitle = "Download authorized open-license images, GIFs, and videos to view them offline. Change folder preferences in Settings.",
                modifier = Modifier.padding(innerPadding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(downloads, key = { it.id }) { record ->
                    DownloadItemCard(
                        record = record,
                        onOpen = {
                            if (record.status == DownloadStatus.COMPLETED && !record.localUri.isNullOrBlank()) {
                                ExternalActions.openLocalUri(context, record.localUri, record.mimeType)
                            } else {
                                ExternalActions.openExternalUrl(context, record.sourceUrl)
                            }
                        },
                        onCancel = { viewModel.cancel(record.id) },
                        onRetry = { viewModel.retry(record.id) },
                        onDelete = { viewModel.delete(record.id, deleteFile = false) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadItemCard(
    record: DownloadRecord,
    onOpen: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit
) {
    val badgeColor = when (record.status) {
        DownloadStatus.COMPLETED -> MaterialTheme.colorScheme.primaryContainer
        DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> MaterialTheme.colorScheme.secondaryContainer
        DownloadStatus.FAILED -> MaterialTheme.colorScheme.errorContainer
        DownloadStatus.PAUSED, DownloadStatus.CANCELED -> MaterialTheme.colorScheme.surfaceContainerHighest
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            WebClawMediaImage(
                candidateUrls = listOfNotNull(record.localUri, record.thumbnailUrl),
                contentDescription = record.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    record.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(shape = RoundedCornerShape(6.dp), color = badgeColor) {
                        Text(
                            record.status.label,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    val isPartial = (record.status == DownloadStatus.DOWNLOADING ||
                        record.status == DownloadStatus.CANCELED ||
                        record.status == DownloadStatus.FAILED) && record.downloadedBytes > 0L && record.totalBytes > 0L
                    val sizeText = when {
                        isPartial ->
                            "${FormatUtils.formatFileSize(record.downloadedBytes) ?: "0 B"} / ${FormatUtils.formatFileSize(record.totalBytes)}"
                        record.downloadedBytes > 0L -> FormatUtils.formatFileSize(record.downloadedBytes)
                        record.totalBytes > 0L -> FormatUtils.formatFileSize(record.totalBytes)
                        else -> null
                    }
                    Text(
                        listOfNotNull(record.providerId.shortName, sizeText).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            when (record.status) {
                DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING -> {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cancel download")
                    }
                }
                DownloadStatus.FAILED, DownloadStatus.CANCELED -> {
                    val resumable = record.downloadedBytes > 0L
                    IconButton(onClick = onRetry) {
                        Icon(
                            Icons.Outlined.Refresh,
                            contentDescription = if (resumable) "Resume download" else "Retry download",
                            tint = if (resumable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Remove entry")
                    }
                }
                DownloadStatus.COMPLETED, DownloadStatus.PAUSED -> {
                    IconButton(onClick = onOpen) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = "Open file")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Remove from history")
                    }
                }
            }
        }

        if (record.status == DownloadStatus.DOWNLOADING) {
            if (record.totalBytes > 0L) {
                LinearProgressIndicator(
                    progress = { record.progressFraction },
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                )
            }
        } else if (record.status == DownloadStatus.QUEUED) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)))
        }

        if (!record.errorMessage.isNullOrBlank()) {
            Text(
                text = record.errorMessage,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        } else if (record.status == DownloadStatus.COMPLETED) {
            Text(
                text = "Saved to ${record.destinationFolder}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
