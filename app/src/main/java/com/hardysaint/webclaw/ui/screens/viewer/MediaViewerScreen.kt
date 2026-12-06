package com.hardysaint.webclaw.ui.screens.viewer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.gif.repeatCount
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.hardysaint.webclaw.LocalInPictureInPicture
import com.hardysaint.webclaw.core.util.ExternalActions
import com.hardysaint.webclaw.core.util.FormatUtils
import com.hardysaint.webclaw.domain.model.DownloadPermission
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.PlaybackMode
import com.hardysaint.webclaw.domain.model.PlaybackQuality
import com.hardysaint.webclaw.ui.components.AddToCollectionSheet
import com.hardysaint.webclaw.ui.components.ErrorStateView
import com.hardysaint.webclaw.ui.components.WebClawMediaImage
import java.util.Locale
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun MediaViewerScreen(
    onBack: () -> Unit,
    onOpenDetails: (MediaItem) -> Unit,
    viewModel: MediaViewerViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val savedIds by viewModel.savedIds.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val selectedCollectionIds by viewModel.selectedItemCollectionIds.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val inPip = LocalInPictureInPicture.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showChrome by remember { mutableStateOf(true) }
    var isCurrentPageZoomed by remember { mutableStateOf(false) }
    var showCollectionSheet by remember { mutableStateOf(false) }
    var dismissDragOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Black,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color.Black)
        ) {
            when {
                state.isLoadingInitial -> {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                state.error != null || state.queue.isEmpty() -> {
                    ErrorStateView(
                        title = "Media unavailable",
                        message = state.error ?: "Could not locate this media item.",
                        onRetry = onBack
                    )
                }

                else -> {
                    val pagerState = rememberPagerState(
                        initialPage = state.initialIndex.coerceIn(0, (state.queue.size - 1).coerceAtLeast(0)),
                        pageCount = { state.queue.size }
                    )

                    LaunchedEffect(pagerState, prefs.playbackQuality) {
                        snapshotFlow { pagerState.settledPage }
                            .distinctUntilChanged()
                            .collect { page ->
                                isCurrentPageZoomed = false
                                dismissDragOffsetY = 0f
                                viewModel.onPageSettled(page)

                                // Warm Coil cache for neighboring pages when not in Data Saver mode.
                                if (prefs.playbackQuality != PlaybackQuality.DATA_SAVER) {
                                    val loader = SingletonImageLoader.get(context)
                                    listOf(page + 1, page - 1).forEach { neighborIdx ->
                                        val neighbor = state.queue.getOrNull(neighborIdx) ?: return@forEach
                                        val prefetchUrl = neighbor.viewerImageCandidateUrls(prefs.playbackQuality).firstOrNull()
                                            ?: return@forEach
                                        loader.enqueue(
                                            ImageRequest.Builder(context)
                                                .data(prefetchUrl)
                                                .build()
                                        )
                                    }
                                }
                            }
                    }

                    val dismissProgress = (kotlin.math.abs(dismissDragOffsetY) / 480f).coerceIn(0f, 1f)
                    val dismissModifier = if (!isCurrentPageZoomed && !inPip) {
                        Modifier
                            .pointerInput(pagerState.settledPage) {
                                detectVerticalDragGestures(
                                    onVerticalDrag = { _, dragAmount ->
                                        val next = dismissDragOffsetY + dragAmount
                                        if (next >= 0f || dismissDragOffsetY > 0f) {
                                            dismissDragOffsetY = next.coerceAtLeast(0f)
                                        }
                                    },
                                    onDragEnd = {
                                        if (dismissDragOffsetY > 240f) {
                                            onBack()
                                        } else {
                                            dismissDragOffsetY = 0f
                                        }
                                    },
                                    onDragCancel = { dismissDragOffsetY = 0f }
                                )
                            }
                            .graphicsLayer {
                                translationY = dismissDragOffsetY
                                val s = 1f - (dismissProgress * 0.14f)
                                scaleX = s
                                scaleY = s
                                alpha = 1f - (dismissProgress * 0.35f)
                            }
                    } else {
                        Modifier
                    }

                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = !isCurrentPageZoomed && dismissDragOffsetY < 10f,
                        key = { idx -> state.queue[idx].id },
                        modifier = Modifier
                            .fillMaxSize()
                            .then(dismissModifier)
                    ) { pageIndex ->
                        val item = state.queue[pageIndex]
                        val isResolving = item.id in state.resolvingIds
                        val isActive = pageIndex == pagerState.settledPage

                        when (item.playbackMode) {
                            PlaybackMode.IMAGE_VIEWER -> ZoomableImagePage(
                                item = item,
                                playbackQuality = prefs.playbackQuality,
                                onToggleChrome = { showChrome = !showChrome },
                                onZoomChanged = { zoomed ->
                                    if (pageIndex == pagerState.currentPage) {
                                        isCurrentPageZoomed = zoomed
                                    }
                                }
                            )

                            PlaybackMode.ANIMATED_IMAGE -> AnimatedGifPage(
                                item = item,
                                showChrome = showChrome,
                                initialPlaying = prefs.autoplayGifs,
                                onToggleChrome = { showChrome = !showChrome }
                            )

                            PlaybackMode.IN_APP_VIDEO -> {
                                val stream = item.streamUrl
                                val posters = remember(item.id, item.thumbnailUrl, item.previewUrl, item.fullUrl) {
                                    item.imageCandidateUrls(preferAnimated = false)
                                }
                                when {
                                    stream != null -> InAppVideoPlayer(
                                        streamUrl = stream,
                                        posterCandidateUrls = posters,
                                        isActivePage = isActive,
                                        autoplay = prefs.autoplayVideoPreviews,
                                        mutedByDefault = prefs.muteVideosByDefault,
                                        playbackQuality = prefs.playbackQuality,
                                        showChrome = showChrome,
                                        exoPlayerFactory = viewModel.exoPlayerFactory,
                                        onToggleChrome = { showChrome = !showChrome },
                                        onOpenExternal = { ExternalActions.openExternalUrl(context, item.sourceUrl) },
                                        aspectWidth = item.width ?: 16,
                                        aspectHeight = item.height ?: 9
                                    )

                                    isResolving || !item.detailsResolved -> {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            WebClawMediaImage(
                                                candidateUrls = posters,
                                                contentDescription = item.title,
                                                contentScale = ContentScale.Fit,
                                                showShimmer = false,
                                                containerColor = Color.Black,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(Color(0xCC0A0C10))
                                                    .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                                                    .padding(horizontal = 22.dp, vertical = 18.dp)
                                            ) {
                                                CircularProgressIndicator(
                                                    color = MaterialTheme.colorScheme.primary,
                                                    strokeWidth = 2.8.dp,
                                                    modifier = Modifier.size(32.dp)
                                                )
                                                Spacer(Modifier.height(10.dp))
                                                Text(
                                                    "Loading video stream…",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }

                                    else -> ExternalPlaybackPage(
                                        item = item,
                                        note = "No directly playable MP4/WebM stream was returned by ${item.providerId.displayName}. Retry or open the original page to watch.",
                                        onToggleChrome = { showChrome = !showChrome },
                                        onOpenExternal = { ExternalActions.openExternalUrl(context, item.sourceUrl) },
                                        onRetry = { viewModel.retryResolve(item.id) }
                                    )
                                }
                            }

                            PlaybackMode.EXTERNAL_ONLY -> ExternalPlaybackPage(
                                item = item,
                                note = "${item.providerId.displayName} requires playback on its official platform to respect platform terms.",
                                onToggleChrome = { showChrome = !showChrome },
                                onOpenExternal = { ExternalActions.openExternalUrl(context, item.sourceUrl) }
                            )

                            PlaybackMode.UNSUPPORTED -> UnsupportedMediaPage(
                                item = item,
                                onToggleChrome = { showChrome = !showChrome },
                                onOpenExternal = { ExternalActions.openExternalUrl(context, item.sourceUrl) }
                            )
                        }
                    }

                    val currentItem = state.queue.getOrNull(pagerState.currentPage)

                    // Top overlay bar
                    AnimatedVisibility(
                        visible = showChrome && currentItem != null && !inPip,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.TopCenter)
                    ) {
                        currentItem?.let { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0xD9000000), Color.Transparent)
                                        )
                                    )
                                    .statusBarsPadding()
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = onBack) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = buildList {
                                        add(item.providerId.displayName)
                                        FormatUtils.formatDimensions(item.width, item.height)?.let(::add)
                                        item.formatLabel?.let(::add)
                                    }.joinToString(" · ")
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.78f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (state.queue.size > 1) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0x88000000)
                                    ) {
                                        Text(
                                            text = "${pagerState.currentPage + 1}/${state.queue.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                IconButton(onClick = { onOpenDetails(item) }) {
                                    Icon(Icons.Outlined.Info, contentDescription = "Media details", tint = Color.White)
                                }
                            }
                        }
                    }

                    // Bottom overlay action dock
                    AnimatedVisibility(
                        visible = showChrome && currentItem != null && !inPip,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        currentItem?.let { item ->
                            val isSaved = item.id in savedIds
                            val isFav = item.id in favoriteIds
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color(0xE6000000))
                                        )
                                    )
                                    .navigationBarsPadding()
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                if (!item.author.isNullOrBlank() || !item.license?.shortName.isNullOrBlank()) {
                                    Text(
                                        text = listOfNotNull(item.author, item.license?.shortName).joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.78f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ViewerActionButton(
                                        icon = if (isFav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                        label = "Like",
                                        tint = if (isFav) MaterialTheme.colorScheme.error else Color.White,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.toggleFavorite(item)
                                        }
                                    )
                                    ViewerActionButton(
                                        icon = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                        label = if (isSaved) "Saved" else "Save",
                                        tint = if (isSaved) MaterialTheme.colorScheme.primary else Color.White,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.toggleBookmark(item)
                                        }
                                    )
                                    ViewerActionButton(
                                        icon = Icons.Outlined.CollectionsBookmark,
                                        label = "Board",
                                        onClick = {
                                            viewModel.setCollectionSheetTarget(item.id)
                                            showCollectionSheet = true
                                        }
                                    )
                                    ViewerActionButton(
                                        icon = Icons.Outlined.Download,
                                        label = "Download",
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            if (item.downloadPermission == DownloadPermission.ALLOWED) {
                                                viewModel.enqueueDownload(item)
                                            } else {
                                                ExternalActions.openExternalUrl(context, item.sourceUrl)
                                            }
                                        }
                                    )
                                    ViewerActionButton(
                                        icon = Icons.Outlined.Share,
                                        label = "Share",
                                        onClick = { ExternalActions.shareMedia(context, item) }
                                    )
                                    ViewerActionButton(
                                        icon = Icons.AutoMirrored.Outlined.OpenInNew,
                                        label = "Source",
                                        onClick = { ExternalActions.openExternalUrl(context, item.sourceUrl) }
                                    )
                                }
                            }
                        }
                    }

                    if (showCollectionSheet && currentItem != null) {
                        AddToCollectionSheet(
                            collections = collections,
                            selectedCollectionIds = selectedCollectionIds,
                            onDismiss = {
                                showCollectionSheet = false
                                viewModel.setCollectionSheetTarget(null)
                            },
                            onToggleCollection = { colId, add ->
                                viewModel.toggleCollectionMembership(colId, currentItem, add)
                            },
                            onCreateCollection = { name, desc ->
                                viewModel.createCollectionAndAdd(name, desc, currentItem)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewerActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = Color.White
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .padding(horizontal = 4.dp)
    ) {
        IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
    }
}

@Composable
private fun ZoomableImagePage(
    item: MediaItem,
    playbackQuality: PlaybackQuality,
    onToggleChrome: () -> Unit,
    onZoomChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    fun clampOffset(raw: Offset, targetScale: Float): Offset {
        if (targetScale <= 1f) return Offset.Zero
        val maxX = (containerSize.width * (targetScale - 1f)) / 2f
        val maxY = (containerSize.height * (targetScale - 1f)) / 2f
        return Offset(
            x = raw.x.coerceIn(-maxX, maxX),
            y = raw.y.coerceIn(-maxY, maxY)
        )
    }

    val candidates = remember(item.id, item.fullUrl, item.previewUrl, item.thumbnailUrl, item.fileSizeBytes, item.mimeType, playbackQuality) {
        item.viewerImageCandidateUrls(playbackQuality)
    }
    var candidateIndex by remember(candidates) { mutableIntStateOf(0) }
    var retryNonce by remember(candidates) { mutableIntStateOf(0) }
    var isLoading by remember(candidates) { mutableStateOf(candidates.isNotEmpty()) }
    var isFailed by remember(candidates) { mutableStateOf(candidates.isEmpty()) }
    val activeUrl = candidates.getOrNull(candidateIndex)
    val imageRequest = remember(activeUrl, retryNonce) {
        activeUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .apply {
                    if (retryNonce > 0) {
                        memoryCachePolicy(CachePolicy.WRITE_ONLY)
                        diskCachePolicy(CachePolicy.WRITE_ONLY)
                        memoryCacheKey("${url}_vr$retryNonce")
                    }
                }
                .build()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .pointerInput(item.id) {
                detectTapGestures(
                    onTap = { onToggleChrome() },
                    onDoubleTap = { tap ->
                        if (scale > 1.1f) {
                            scale = 1f
                            offset = Offset.Zero
                            onZoomChanged(false)
                        } else {
                            val target = 2.6f
                            val center = Offset(containerSize.width / 2f, containerSize.height / 2f)
                            val delta = (center - tap) * (target - 1f)
                            scale = target
                            offset = clampOffset(delta, target)
                            onZoomChanged(true)
                        }
                    }
                )
            }
            .pointerInput(item.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()

                        if (pointerCount >= 2 || scale > 1.02f) {
                            val newScale = (scale * zoomChange).coerceIn(1f, 5f)
                            val newOffset = if (newScale > 1.02f) {
                                clampOffset(offset + panChange, newScale)
                            } else {
                                Offset.Zero
                            }
                            scale = newScale
                            offset = newOffset
                            onZoomChanged(newScale > 1.02f)
                            event.changes.forEach { change ->
                                if (change.positionChanged()) change.consume()
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Keep already-cached thumbnail visible immediately while higher resolution streams in.
        if (isLoading && activeUrl != item.thumbnailUrl) {
            AsyncImage(
                model = item.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (imageRequest != null && !isFailed) {
            AsyncImage(
                model = imageRequest,
                contentDescription = item.title,
                contentScale = ContentScale.Fit,
                onLoading = { isLoading = true },
                onSuccess = {
                    isLoading = false
                    isFailed = false
                },
                onError = {
                    if (candidateIndex + 1 < candidates.size) {
                        candidateIndex += 1
                        isLoading = true
                    } else {
                        isLoading = false
                        isFailed = true
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
            )
        }

        if (isLoading) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0x880A0C10))
                    .padding(12.dp)
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.6.dp,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        if (isFailed) {
            Column(
                modifier = Modifier
                    .padding(28.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xE011141B))
                    .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Could not load preview", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(
                    "The remote host may be temporarily rate-limiting requests.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = {
                        candidateIndex = 0
                        retryNonce += 1
                        isFailed = false
                        isLoading = true
                    }
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Retry image")
                }
            }
        }

        if (scale > 1.05f) {
            Surface(
                onClick = {
                    scale = 1f
                    offset = Offset.Zero
                    onZoomChanged(false)
                },
                shape = RoundedCornerShape(20.dp),
                color = Color(0xB80A0C10),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = 100.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Outlined.FitScreen, contentDescription = "Fit to screen", tint = Color.White, modifier = Modifier.size(16.dp))
                    Text("Fit (${String.format(Locale.US, "%.1f", scale)}×)", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun AnimatedGifPage(
    item: MediaItem,
    showChrome: Boolean,
    initialPlaying: Boolean,
    onToggleChrome: () -> Unit
) {
    val context = LocalContext.current
    var isPlaying by remember(item.id) { mutableStateOf(initialPlaying) }
    var replayNonce by remember(item.id) { mutableIntStateOf(0) }

    val candidates = remember(item.id, item.fullUrl, item.previewUrl, item.thumbnailUrl) {
        item.imageCandidateUrls(preferAnimated = true)
    }
    var candidateIndex by remember(candidates) { mutableIntStateOf(0) }
    var isLoading by remember(candidates) { mutableStateOf(candidates.isNotEmpty()) }
    var isFailed by remember(candidates) { mutableStateOf(candidates.isEmpty()) }

    val gifUrl = candidates.getOrNull(candidateIndex) ?: item.thumbnailUrl
    val request = remember(gifUrl, isPlaying, replayNonce) {
        ImageRequest.Builder(context)
            .data(gifUrl)
            .memoryCacheKey("${gifUrl}_${isPlaying}_$replayNonce")
            .repeatCount(if (isPlaying) -1 else 0)
            .crossfade(false)
            .build()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.id) { detectTapGestures(onTap = { onToggleChrome() }) },
        contentAlignment = Alignment.Center
    ) {
        if (isLoading && gifUrl != item.thumbnailUrl) {
            AsyncImage(
                model = item.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (!isFailed) {
            AsyncImage(
                model = request,
                contentDescription = item.title,
                contentScale = ContentScale.Fit,
                onLoading = { isLoading = true },
                onSuccess = {
                    isLoading = false
                    isFailed = false
                },
                onError = {
                    if (candidateIndex + 1 < candidates.size) {
                        candidateIndex += 1
                        isLoading = true
                    } else {
                        isLoading = false
                        isFailed = true
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        if (isLoading) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        if (isFailed) {
            Button(
                onClick = {
                    candidateIndex = 0
                    replayNonce += 1
                    isFailed = false
                    isLoading = true
                }
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Retry GIF")
            }
        }

        if (showChrome) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 104.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xC20A0C10))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { isPlaying = !isPlaying }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause GIF" else "Play GIF",
                        tint = Color.White
                    )
                }
                Text(
                    text = if (isPlaying) "GIF Playing" else "GIF Paused",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
                IconButton(
                    onClick = {
                        isPlaying = true
                        replayNonce++
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Outlined.Replay, contentDescription = "Replay GIF", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun ExternalPlaybackPage(
    item: MediaItem,
    note: String,
    onToggleChrome: () -> Unit,
    onOpenExternal: () -> Unit,
    onRetry: (() -> Unit)? = null
) {
    val posters = remember(item.id, item.thumbnailUrl, item.previewUrl, item.fullUrl) {
        item.imageCandidateUrls(preferAnimated = false)
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.id) { detectTapGestures(onTap = { onToggleChrome() }) },
        contentAlignment = Alignment.Center
    ) {
        WebClawMediaImage(
            candidateUrls = posters,
            contentDescription = item.title,
            contentScale = ContentScale.Fit,
            showShimmer = false,
            containerColor = Color.Black,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x88000000))
        )
        Column(
            modifier = Modifier
                .padding(28.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xE811141B))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(32.dp)
                )
            }
            Text(
                text = "Open on ${item.providerId.displayName}",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.78f),
                textAlign = TextAlign.Center
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (onRetry != null) {
                    OutlinedButton(onClick = onRetry) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Retry")
                    }
                }
                Button(onClick = onOpenExternal) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Watch on ${item.providerId.shortName}")
                }
            }
        }
    }
}

@Composable
private fun UnsupportedMediaPage(
    item: MediaItem,
    onToggleChrome: () -> Unit,
    onOpenExternal: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.id) { detectTapGestures(onTap = { onToggleChrome() }) },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(28.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xE811141B))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                Icons.Outlined.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = "Preview not supported (${item.formatLabel ?: item.mimeType ?: "file"})",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                text = "This file format cannot be rendered inside WebClaw's viewer. You can open it directly on ${item.providerId.displayName}.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.75f),
                textAlign = TextAlign.Center
            )
            Button(onClick = onOpenExternal) {
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open original source")
            }
        }
    }
}
