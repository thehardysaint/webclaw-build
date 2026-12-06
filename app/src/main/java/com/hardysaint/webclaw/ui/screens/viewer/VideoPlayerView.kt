package com.hardysaint.webclaw.ui.screens.viewer

import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.hardysaint.webclaw.LocalInPictureInPicture
import com.hardysaint.webclaw.R
import com.hardysaint.webclaw.core.util.FormatUtils
import com.hardysaint.webclaw.domain.model.PlaybackQuality
import com.hardysaint.webclaw.enterPictureInPictureSafe
import com.hardysaint.webclaw.player.ExoPlayerFactory
import com.hardysaint.webclaw.supportsPictureInPicture
import com.hardysaint.webclaw.ui.components.WebClawMediaImage
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun InAppVideoPlayer(
    streamUrl: String,
    posterCandidateUrls: List<String>,
    isActivePage: Boolean,
    autoplay: Boolean,
    mutedByDefault: Boolean,
    showChrome: Boolean,
    exoPlayerFactory: ExoPlayerFactory,
    onToggleChrome: () -> Unit,
    onOpenExternal: () -> Unit,
    modifier: Modifier = Modifier,
    playbackQuality: PlaybackQuality = PlaybackQuality.AUTO,
    aspectWidth: Int = 16,
    aspectHeight: Int = 9
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val inPip = LocalInPictureInPicture.current
    val canPip = remember(context) { context.supportsPictureInPicture() }

    val player = remember(streamUrl, playbackQuality) {
        exoPlayerFactory.create(context, muted = mutedByDefault, quality = playbackQuality).apply {
            setMediaItem(Media3Item.fromUri(streamUrl))
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
        }
    }

    var isPlaying by remember(streamUrl) { mutableStateOf(false) }
    var isEnded by remember(streamUrl) { mutableStateOf(false) }
    var isLooping by remember(streamUrl) { mutableStateOf(true) }
    var hasRenderedFirstFrame by remember(streamUrl) { mutableStateOf(false) }
    var userStarted by remember(streamUrl) { mutableStateOf(autoplay) }
    var isBuffering by remember(streamUrl) { mutableStateOf(autoplay) }
    var isMuted by remember(streamUrl) { mutableStateOf(mutedByDefault) }
    var durationMs by remember(streamUrl) { mutableLongStateOf(0L) }
    var positionMs by remember(streamUrl) { mutableLongStateOf(0L) }
    var playbackError by remember(streamUrl) { mutableStateOf<String?>(null) }
    var speed by remember(streamUrl) { mutableFloatStateOf(1f) }
    var speedMenuExpanded by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var isSeeking by remember { mutableStateOf(false) }
    var seekSliderPos by remember { mutableFloatStateOf(0f) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var seekOverlayDeltaSec by remember { mutableIntStateOf(0) }
    var seekOverlayToken by remember { mutableIntStateOf(0) }

    LaunchedEffect(seekOverlayToken) {
        if (seekOverlayToken > 0) {
            delay(650L)
            seekOverlayDeltaSec = 0
        }
    }

    fun seekRelative(deltaMs: Long) {
        if (durationMs <= 0L) return
        val target = (player.currentPosition + deltaMs).coerceIn(0L, durationMs)
        player.seekTo(target)
        positionMs = target
        isEnded = false
        seekOverlayDeltaSec = (deltaMs / 1000L).toInt()
        seekOverlayToken += 1
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    LaunchedEffect(isActivePage, userStarted, player) {
        if (isActivePage && userStarted && playbackError == null) {
            player.playWhenReady = true
        } else {
            player.pause()
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onRenderedFirstFrame() {
                hasRenderedFirstFrame = true
                isBuffering = false
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING && userStarted
                isEnded = state == Player.STATE_ENDED
                if (state == Player.STATE_READY) {
                    durationMs = player.duration.coerceAtLeast(0L)
                    playbackError = null
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                isPlaying = false
                playbackError = error.errorCodeName.replace('_', ' ') +
                    (error.localizedMessage?.let { " — $it" } ?: " — Unable to play video stream.")
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    DisposableEffect(lifecycleOwner, player, inPip) {
        val observer = LifecycleEventObserver { _, event ->
            // Keep playing when the user enters Picture-in-Picture mode.
            if (event == Lifecycle.Event.ON_STOP && !inPip) {
                player.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(player, isActivePage, isSeeking) {
        while (isActivePage) {
            if (!isSeeking) {
                positionMs = player.currentPosition.coerceAtLeast(0L)
                val dur = player.duration
                if (dur > 0L) durationMs = dur
            }
            delay(250L)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { containerSize = it }
            .pointerInput(streamUrl, durationMs, inPip) {
                detectTapGestures(
                    onTap = { onToggleChrome() },
                    onDoubleTap = { offset ->
                        if (inPip || containerSize.width <= 0 || durationMs <= 0L) return@detectTapGestures
                        val fraction = offset.x / containerSize.width.toFloat()
                        when {
                            fraction < 0.35f -> seekRelative(-10_000L)
                            fraction > 0.65f -> seekRelative(10_000L)
                            else -> {
                                if (isPlaying) {
                                    player.pause()
                                } else {
                                    if (isEnded) player.seekTo(0L)
                                    userStarted = true
                                    player.playWhenReady = true
                                    player.play()
                                }
                            }
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // TextureView-backed PlayerView avoids SurfaceView black-screen/flicker inside HorizontalPager.
        AndroidView(
            factory = { ctx ->
                val parent = FrameLayout(ctx)
                (LayoutInflater.from(ctx).inflate(R.layout.view_webclaw_player, parent, false) as PlayerView).apply {
                    this.player = player
                    this.resizeMode = resizeMode
                }
            },
            update = { view ->
                if (view.player !== player) view.player = player
                view.resizeMode = resizeMode
            },
            modifier = Modifier.fillMaxSize()
        )

        // Show crisp video poster thumbnail until the first real video frame is drawn.
        AnimatedVisibility(
            visible = !hasRenderedFirstFrame && posterCandidateUrls.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            WebClawMediaImage(
                candidateUrls = posterCandidateUrls,
                contentDescription = "Video preview thumbnail",
                contentScale = ContentScale.Fit,
                showShimmer = false,
                containerColor = Color.Black,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Transient double-tap seek indicator pill (-10s / +10s)
        AnimatedVisibility(
            visible = seekOverlayDeltaSec != 0 && !inPip,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(if (seekOverlayDeltaSec < 0) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(horizontal = 36.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xCC0A0C10),
                modifier = Modifier.border(0.75.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (seekOverlayDeltaSec < 0) Icons.Outlined.Replay10 else Icons.Outlined.Forward10,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (seekOverlayDeltaSec < 0) "${seekOverlayDeltaSec}s" else "+${seekOverlayDeltaSec}s",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }

        if (isBuffering && playbackError == null) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0x990A0C10))
                    .padding(14.dp)
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        if (playbackError != null && !inPip) {
            Column(
                modifier = Modifier
                    .padding(28.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xE811141B))
                    .border(0.75.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = "Unable to play stream in-app",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = playbackError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                    maxLines = 3
                )
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            playbackError = null
                            isBuffering = true
                            userStarted = true
                            player.setMediaItem(Media3Item.fromUri(streamUrl))
                            player.prepare()
                            player.playWhenReady = true
                        }
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Retry")
                    }
                    OutlinedButton(onClick = onOpenExternal) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Open original")
                    }
                }
            }
        }

        if ((showChrome || !userStarted || isEnded) && playbackError == null && !inPip) {
            // Center transport cluster: -10s / Play-Pause-Replay / +10s
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                if (hasRenderedFirstFrame && durationMs > 10_000L && showChrome) {
                    Surface(
                        onClick = { seekRelative(-10_000L) },
                        shape = CircleShape,
                        color = Color(0x8A080B10),
                        modifier = Modifier
                            .size(46.dp)
                            .border(0.75.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Replay10,
                                contentDescription = "Rewind 10 seconds",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                if (!isBuffering || !userStarted || isEnded) {
                    Surface(
                        onClick = {
                            if (isEnded) {
                                player.seekTo(0L)
                                isEnded = false
                                userStarted = true
                                player.playWhenReady = true
                                player.play()
                            } else if (isPlaying) {
                                player.pause()
                            } else {
                                userStarted = true
                                player.playWhenReady = true
                                player.play()
                            }
                        },
                        shape = CircleShape,
                        color = Color(0xA8080B10),
                        modifier = Modifier
                            .size(66.dp)
                            .border(1.25.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when {
                                    isEnded -> Icons.Outlined.Replay
                                    isPlaying -> Icons.Filled.Pause
                                    else -> Icons.Filled.PlayArrow
                                },
                                contentDescription = when {
                                    isEnded -> "Replay video"
                                    isPlaying -> "Pause video"
                                    else -> "Play video"
                                },
                                tint = Color.White,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                }

                if (hasRenderedFirstFrame && durationMs > 10_000L && showChrome) {
                    Surface(
                        onClick = { seekRelative(10_000L) },
                        shape = CircleShape,
                        color = Color(0x8A080B10),
                        modifier = Modifier
                            .size(46.dp)
                            .border(0.75.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Forward10,
                                contentDescription = "Forward 10 seconds",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }

        if (showChrome && playbackError == null && !inPip) {
            // Glassy video transport bar positioned above the viewer bottom actions
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 104.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xC20A0C10))
                    .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                val displayPos = if (isSeeking) seekSliderPos.toLong() else positionMs
                val maxDur = durationMs.coerceAtLeast(1L).toFloat()
                Slider(
                    value = displayPos.toFloat().coerceIn(0f, maxDur),
                    onValueChange = {
                        isSeeking = true
                        seekSliderPos = it
                    },
                    onValueChangeFinished = {
                        player.seekTo(seekSliderPos.toLong())
                        positionMs = seekSliderPos.toLong()
                        isSeeking = false
                        isEnded = false
                    },
                    valueRange = 0f..maxDur,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.height(28.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${FormatUtils.formatDuration(displayPos) ?: "0:00"} / ${FormatUtils.formatDuration(durationMs) ?: "--:--"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            if (speed != 1f) {
                                Surface(
                                    onClick = { speedMenuExpanded = true },
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                ) {
                                    Text(
                                        text = "${speed}×",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = { speedMenuExpanded = true },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Outlined.Speed, contentDescription = "Playback speed", tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                            DropdownMenu(
                                expanded = speedMenuExpanded,
                                onDismissRequest = { speedMenuExpanded = false }
                            ) {
                                listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { rate ->
                                    DropdownMenuItem(
                                        text = { Text("${rate}×" + if (rate == speed) " ✓" else "") },
                                        onClick = {
                                            speed = rate
                                            player.playbackParameters = PlaybackParameters(rate)
                                            speedMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = {
                                isLooping = !isLooping
                                player.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (isLooping) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat,
                                contentDescription = if (isLooping) "Loop enabled" else "Loop disabled",
                                tint = if (isLooping) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                resizeMode = when (resizeMode) {
                                    AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Outlined.AspectRatio, contentDescription = "Toggle aspect ratio", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        if (canPip) {
                            IconButton(
                                onClick = {
                                    context.enterPictureInPictureSafe(
                                        aspectWidth = aspectWidth,
                                        aspectHeight = aspectHeight
                                    )
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.PictureInPictureAlt,
                                    contentDescription = "Picture in picture",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                isMuted = !isMuted
                                player.volume = if (isMuted) 0f else 1f
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                                contentDescription = if (isMuted) "Unmute" else "Mute",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
