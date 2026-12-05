package com.hardysaint.webclaw.ui.screens.viewer

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddToPhotos
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import com.hardysaint.webclaw.domain.model.MediaCollection
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.ui.components.ErrorState
import com.hardysaint.webclaw.ui.screens.collections.CollectionsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaViewerScreen(
    isSaved: Boolean,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onToggleSaved: (MediaItem) -> Unit,
    onSetFavorite: (MediaItem, Boolean) -> Unit,
    onOpenCollections: () -> Unit,
    viewModel: MediaViewerViewModel = hiltViewModel(),
    collectionsViewModel: CollectionsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val collections by collectionsViewModel.collections.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showCollectionPicker by remember { mutableStateOf(false) }
    val item = state.item

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = item?.title ?: "Media",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (item != null) {
                        IconButton(onClick = { shareUrl(context, item.sourceUrl, item.title) }) {
                            Icon(Icons.Outlined.Share, contentDescription = "Share source")
                        }
                        IconButton(onClick = { openHttpsUrl(context, item.sourceUrl) }) {
                            Icon(Icons.Outlined.OpenInNew, contentDescription = "Open original source")
                        }
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        when {
            state.isLoading -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary) }
            item == null -> ErrorState(
                message = state.error ?: "Media could not be loaded.",
                onRetry = viewModel::retry,
                modifier = Modifier.padding(padding),
            )
            else -> Column(
                modifier = Modifier.fillMaxSize().padding(padding),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        item.mediaType == MediaType.VIDEO -> VideoPlayer(item.mediaUrl)
                        item.mediaType == MediaType.OTHER -> UnsupportedMedia(item = item)
                        else -> ZoomableImage(item = item)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 330.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Text(item.title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = buildString {
                            append("Wikimedia Commons")
                            item.creator?.takeIf(String::isNotBlank)?.let { append(" · ").append(it) }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    item.description?.takeIf(String::isNotBlank)?.let { description ->
                        Text(
                            description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val metadata = listOfNotNull(
                        item.attribution?.let { "Attribution: $it" },
                        item.licenseName?.let { "License: $it" },
                        if (item.width != null && item.height != null) "${item.width} × ${item.height}" else null,
                        item.mimeType,
                        item.fileSizeBytes?.let(::formatFileSize),
                        item.publishedAt,
                    )
                    metadata.forEach { value ->
                        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(onClick = { onToggleSaved(item) }, modifier = Modifier.weight(1f)) {
                            Icon(
                                if (isSaved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = null,
                            )
                            Spacer(Modifier.size(6.dp))
                            Text(if (isSaved) "Saved" else "Save")
                        }
                        OutlinedButton(onClick = { onSetFavorite(item, !isFavorite) }, modifier = Modifier.weight(1f)) {
                            Icon(
                                if (isFavorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = null,
                                tint = if (isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.size(6.dp))
                            Text(if (isFavorite) "Favorited" else "Favorite")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(onClick = { showCollectionPicker = true }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.AddToPhotos, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text("Add to collection")
                        }
                        IconButton(onClick = { clipboard.setText(AnnotatedString(item.mediaUrl)) }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy original media URL")
                        }
                    }
                    Button(onClick = { openHttpsUrl(context, item.sourceUrl) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Open original source")
                        Spacer(Modifier.size(8.dp))
                        Icon(Icons.Outlined.OpenInNew, contentDescription = null)
                    }
                    if (item.licenseUrl != null) {
                        TextButton(onClick = { openHttpsUrl(context, item.licenseUrl) }) {
                            Text("Read license details")
                        }
                    }
                }
            }
        }
    }

    if (showCollectionPicker && item != null) {
        CollectionPickerDialog(
            collections = collections,
            onDismiss = { showCollectionPicker = false },
            onSelect = { collection ->
                collectionsViewModel.addItem(collection.id, item)
                showCollectionPicker = false
            },
            onCreateCollection = {
                showCollectionPicker = false
                onOpenCollections()
            },
        )
    }
}

@Composable
private fun ZoomableImage(item: MediaItem) {
    var scale by remember(item.id) { mutableStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }

    AsyncImage(
        model = item.mediaUrl,
        contentDescription = item.title,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.id) {
                detectTapGestures(onDoubleTap = {
                    scale = if (scale > 1f) 1f else 2.5f
                    if (scale == 1f) offset = Offset.Zero
                })
            }
            .pointerInput(item.id) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 5f)
                    offset = if (scale == 1f) Offset.Zero else offset + pan
                }
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            },
    )
}

@Composable
private fun VideoPlayer(url: String) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val exoPlayer = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(ExoMediaItem.fromUri(url))
            prepare()
            playWhenReady = true
        }
    }
    var resumeWhenForeground by remember(exoPlayer) { mutableStateOf(false) }

    DisposableEffect(exoPlayer, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    resumeWhenForeground = exoPlayer.isPlaying
                    exoPlayer.pause()
                }
                Lifecycle.Event.ON_RESUME -> if (resumeWhenForeground) exoPlayer.play()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.release()
        }
    }

    AndroidView(
        factory = { viewContext ->
            PlayerView(viewContext).apply {
                player = exoPlayer
                useController = true
                setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                keepScreenOn = true
            }
        },
        update = { it.player = exoPlayer },
        modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
    )
}

@Composable
private fun UnsupportedMedia(item: MediaItem) {
    Column(
        modifier = Modifier.padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("This file type can’t be previewed here", color = Color.White, style = MaterialTheme.typography.titleMedium)
        Text(
            item.mimeType ?: "Open the Commons page to view it with a compatible app.",
            color = Color.White.copy(alpha = 0.70f),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun CollectionPickerDialog(
    collections: List<MediaCollection>,
    onDismiss: () -> Unit,
    onSelect: (MediaCollection) -> Unit,
    onCreateCollection: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to collection") },
        text = {
            if (collections.isEmpty()) {
                Text("You haven’t created a collection yet.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    collections.forEach { collection ->
                        TextButton(onClick = { onSelect(collection) }, modifier = Modifier.fillMaxWidth()) {
                            Text(collection.name, modifier = Modifier.weight(1f))
                            Text("${collection.mediaCount}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (collections.isEmpty()) {
                TextButton(onClick = onCreateCollection) { Text("Open collections") }
            } else {
                TextButton(onClick = onDismiss) { Text("Done") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun openHttpsUrl(context: android.content.Context, value: String?) {
    val uri = value?.let(Uri::parse) ?: return
    if (isAllowedSourceUrl(uri.toString())) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
    }
}

private fun shareUrl(context: android.content.Context, url: String, title: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, url)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, "Share source link")) }
}

private fun formatFileSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> "${bytes / (1024 * 1024)} MB"
}
