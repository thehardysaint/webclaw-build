package com.hardysaint.webclaw.ui.screens.details

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Copyright
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hardysaint.webclaw.ui.components.WebClawMediaImage
import com.hardysaint.webclaw.core.util.ExternalActions
import com.hardysaint.webclaw.core.util.FormatUtils
import com.hardysaint.webclaw.domain.model.DownloadPermission
import com.hardysaint.webclaw.domain.model.DownloadStatus
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.ui.components.AddToCollectionSheet
import com.hardysaint.webclaw.ui.components.ErrorStateView
import com.hardysaint.webclaw.ui.components.MediaTypeBadge

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MediaDetailsScreen(
    onBack: () -> Unit,
    onOpenViewer: (MediaItem) -> Unit,
    onSearchTag: (String) -> Unit,
    onOpenDownloads: () -> Unit,
    viewModel: MediaDetailsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isBookmarked by viewModel.isBookmarked.collectAsStateWithLifecycle()
    val isFavorite by viewModel.isFavorite.collectAsStateWithLifecycle()
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val memberIds by viewModel.memberCollectionIds.collectAsStateWithLifecycle()
    val download by viewModel.downloadRecord.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showCollectionSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Media Details") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    state.item?.let { item ->
                        IconButton(onClick = { ExternalActions.shareMedia(context, item) }) {
                            Icon(Icons.Outlined.Share, contentDescription = "Share")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        val item = state.item
        when {
            item == null && state.isLoading -> {
                Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            item == null -> {
                ErrorStateView(
                    title = "Details unavailable",
                    message = state.error ?: "Unable to load media metadata.",
                    onRetry = viewModel::load,
                    modifier = Modifier.padding(innerPadding)
                )
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Tappable hero preview
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(item.aspectRatio.coerceIn(0.8f, 1.85f))
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { onOpenViewer(item) }
                    ) {
                        WebClawMediaImage(
                            candidateUrls = item.viewerImageCandidateUrls(),
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            fallbackLabel = item.formatLabel ?: item.mediaType.shortBadge,
                            allowRetry = true,
                            modifier = Modifier.fillMaxSize()
                        )
                        MediaTypeBadge(
                            mediaType = item.mediaType,
                            durationMs = item.durationMs,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Full viewer", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    if (state.isLoading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    // Title & author
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(item.title, style = MaterialTheme.typography.headlineSmall)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = item.providerId.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            if (!item.author.isNullOrBlank()) {
                                Text(
                                    text = "by ${item.author}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (item.authorUrl != null) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable(enabled = item.authorUrl != null) {
                                        ExternalActions.openExternalUrl(context, item.authorUrl)
                                    }
                                )
                            }
                        }
                    }

                    // Primary actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = viewModel::toggleBookmark,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBookmarked) "Bookmarked" else "Bookmark")
                        }
                        FilledTonalButton(
                            onClick = viewModel::toggleFavorite
                        ) {
                            Icon(
                                if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        FilledTonalButton(
                            onClick = { showCollectionSheet = true }
                        ) {
                            Icon(Icons.Outlined.CollectionsBookmark, contentDescription = "Add to collection", modifier = Modifier.size(18.dp))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val canDownload = item.downloadPermission == DownloadPermission.ALLOWED
                        Button(
                            onClick = {
                                if (download?.status == DownloadStatus.COMPLETED && !download?.localUri.isNullOrBlank()) {
                                    ExternalActions.openLocalUri(context, download!!.localUri!!, download!!.mimeType)
                                } else if (download?.status == DownloadStatus.DOWNLOADING || download?.status == DownloadStatus.QUEUED) {
                                    onOpenDownloads()
                                } else if (canDownload) {
                                    viewModel.enqueueDownload()
                                } else {
                                    ExternalActions.openExternalUrl(context, item.sourceUrl)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                if (canDownload) Icons.Outlined.Download else Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                when {
                                    download?.status == DownloadStatus.COMPLETED -> "Open file"
                                    download?.status == DownloadStatus.DOWNLOADING -> "Downloading…"
                                    download?.status == DownloadStatus.QUEUED -> "Queued…"
                                    canDownload -> "Download"
                                    else -> "Open to download"
                                }
                            )
                        }
                        OutlinedButton(
                            onClick = { onSearchTag(viewModel.similarQuery(item)) }
                        ) {
                            Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Similar")
                        }
                    }

                    Text(
                        text = "Bookmarking saves metadata & source link only — files are only saved to storage when you tap Download.",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (item.downloadPermission != DownloadPermission.ALLOWED && item.downloadPermission.reason != null) {
                        Text(
                            text = item.downloadPermission.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }

                    // Description (only if supplied by source)
                    item.description?.let { desc ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Description", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Metadata card — strictly source-supplied fields only!
                    val rows = buildList {
                        add("Provider" to item.providerId.displayName)
                        item.sourceDomain?.let { add("Source" to it) }
                        item.author?.let { add("Creator" to it) }
                        item.publishedAt?.let { add("Published" to it) }
                        FormatUtils.formatDimensions(item.width, item.height)?.let { add("Dimensions" to "$it px") }
                        FormatUtils.formatResolutionLabel(item.width, item.height)?.let { add("Resolution" to it) }
                        FormatUtils.formatDuration(item.durationMs)?.let { add("Duration" to it) }
                        item.formatLabel?.let { add("Format" to it) }
                        item.mimeType?.let { add("MIME type" to it) }
                        FormatUtils.formatFileSize(item.fileSizeBytes)?.let { add("File size" to it) }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Technical & Source Info", style = MaterialTheme.typography.titleMedium)
                        rows.forEachIndexed { idx, (label, value) ->
                            if (idx > 0) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = value,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // License & attribution card
                    item.license?.let { license ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.Copyright,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("License & Attribution", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                text = license.shortName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (license.requiresAttribution) "Attribution required" else "Attribution optional / recommended",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            license.attributionText?.let { credit ->
                                Text(
                                    text = credit,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                license.url?.let { url ->
                                    OutlinedButton(onClick = { ExternalActions.openExternalUrl(context, url) }) {
                                        Text("Read license")
                                    }
                                }
                                license.attributionText?.let { credit ->
                                    OutlinedButton(onClick = {
                                        ExternalActions.copyToClipboard(context, "Attribution", credit, "Attribution copied")
                                    }) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("Copy credit")
                                    }
                                }
                            }
                        }
                    }

                    // Tags
                    if (item.tags.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Tags", style = MaterialTheme.typography.titleMedium)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                item.tags.forEach { tag ->
                                    AssistChip(
                                        onClick = { onSearchTag(tag) },
                                        label = { Text(tag) }
                                    )
                                }
                            }
                        }
                    }

                    // Original URL & Copy actions
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Original URL", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = item.sourceUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { ExternalActions.openExternalUrl(context, item.sourceUrl) }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { ExternalActions.openExternalUrl(context, item.sourceUrl) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open source")
                            }
                            OutlinedButton(
                                onClick = {
                                    ExternalActions.copyToClipboard(
                                        context,
                                        "Media URL",
                                        item.fullUrl ?: item.streamUrl ?: item.sourceUrl
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy URL")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCollectionSheet) {
        AddToCollectionSheet(
            collections = collections,
            selectedCollectionIds = memberIds,
            onDismiss = { showCollectionSheet = false },
            onToggleCollection = viewModel::toggleCollection,
            onCreateCollection = viewModel::createCollectionAndAdd
        )
    }
}
