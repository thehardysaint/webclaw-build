package com.hardysaint.webclaw.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import coil3.gif.repeatCount
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.hardysaint.webclaw.core.util.FormatUtils
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackMode
import com.hardysaint.webclaw.ui.theme.BadgeAnim
import com.hardysaint.webclaw.ui.theme.BadgeArt
import com.hardysaint.webclaw.ui.theme.BadgeGif
import com.hardysaint.webclaw.ui.theme.BadgeScrim
import com.hardysaint.webclaw.ui.theme.BadgeVideo
import com.hardysaint.webclaw.ui.theme.BadgeWall
import com.hardysaint.webclaw.ui.theme.LocalReduceMotion

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaCard(
    item: MediaItem,
    isBookmarked: Boolean,
    autoplayGifs: Boolean,
    onClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val context = LocalContext.current
    val reduceMotion = LocalReduceMotion.current
    val shape = RoundedCornerShape(14.dp)

    val imageUrl = if (item.mediaType == MediaType.GIF && autoplayGifs) {
        item.previewUrl ?: item.thumbnailUrl
    } else {
        item.thumbnailUrl
    }

    val request = ImageRequest.Builder(context)
        .data(imageUrl)
        .crossfade(!reduceMotion)
        .apply {
            if (!autoplayGifs && item.mediaType == MediaType.GIF) {
                repeatCount(0)
            }
        }
        .build()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onMoreClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(item.aspectRatio)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            SubcomposeAsyncImage(
                model = request,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    ShimmerBox(modifier = Modifier.fillMaxSize())
                },
                error = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BrokenImage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = item.formatLabel ?: item.mediaType.shortBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            )

            // Top-left media type badge (for non-standard image types)
            if (item.mediaType != MediaType.IMAGE) {
                MediaTypeBadge(
                    mediaType = item.mediaType,
                    durationMs = item.durationMs,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp)
                )
            } else if (item.formatLabel == "SVG") {
                SmallOverlayPill(
                    text = "SVG",
                    background = BadgeArt.copy(alpha = 0.88f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp)
                )
            }

            // Center subtle play glyph for videos
            if (item.mediaType == MediaType.VIDEO || item.playbackMode == PlaybackMode.EXTERNAL_ONLY) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(if (compact) 32.dp else 40.dp)
                        .clip(CircleShape)
                        .background(BadgeScrim)
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Play video",
                        tint = Color.White,
                        modifier = Modifier.size(if (compact) 20.dp else 24.dp)
                    )
                }
            }

            // Top-right quick bookmark button
            Surface(
                onClick = onBookmarkClick,
                shape = CircleShape,
                color = if (isBookmarked) MaterialTheme.colorScheme.primary else BadgeScrim,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(if (compact) 28.dp else 32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark",
                        tint = if (isBookmarked) MaterialTheme.colorScheme.onPrimary else Color.White,
                        modifier = Modifier.size(if (compact) 15.dp else 17.dp)
                    )
                }
            }

            // Bottom subtle gradient for contrast + resolution tag when available
            val resTag = FormatUtils.formatDuration(item.durationMs)
                ?: if (item.width != null && item.height != null && maxOf(item.width, item.height) >= 2560 && !compact) {
                    if (maxOf(item.width, item.height) >= 3840) "4K" else "HD+"
                } else null

            if (resTag != null && item.mediaType == MediaType.IMAGE) {
                SmallOverlayPill(
                    text = resTag,
                    background = BadgeScrim,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                )
            }
        }

        if (!compact) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 2.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = buildString {
                            append(item.providerId.shortName)
                            if (!item.author.isNullOrBlank()) {
                                append(" · ")
                                append(item.author)
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreHoriz,
                        contentDescription = "More actions for ${item.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 7.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.providerId.shortName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun MediaTypeBadge(
    mediaType: MediaType,
    durationMs: Long? = null,
    modifier: Modifier = Modifier
) {
    val bg = when (mediaType) {
        MediaType.VIDEO -> BadgeVideo.copy(alpha = 0.9f)
        MediaType.GIF -> BadgeGif.copy(alpha = 0.9f)
        MediaType.ANIMATION -> BadgeAnim.copy(alpha = 0.9f)
        MediaType.ILLUSTRATION -> BadgeArt.copy(alpha = 0.9f)
        MediaType.WALLPAPER -> BadgeWall.copy(alpha = 0.9f)
        MediaType.IMAGE, MediaType.OTHER -> BadgeScrim
    }
    val durationText = FormatUtils.formatDuration(durationMs)
    val label = if (durationText != null && (mediaType == MediaType.VIDEO || mediaType == MediaType.ANIMATION)) {
        durationText
    } else {
        mediaType.shortBadge
    }
    SmallOverlayPill(
        text = label,
        background = bg,
        leadingPlay = mediaType == MediaType.VIDEO,
        modifier = modifier
    )
}

@Composable
fun SmallOverlayPill(
    text: String,
    background: Color,
    modifier: Modifier = Modifier,
    leadingPlay: Boolean = false
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .padding(horizontal = 6.dp, vertical = 2.5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingPlay) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(11.dp)
            )
            Spacer(Modifier.width(1.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ShimmerBox(modifier: Modifier = Modifier) {
    val reduceMotion = LocalReduceMotion.current
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest
    if (reduceMotion) {
        Box(modifier = modifier.background(base))
        return
    }
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_shift"
    )
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(base, highlight, base),
                start = Offset(shift, 0f),
                end = Offset(shift + 320f, 320f)
            )
        )
    )
}
