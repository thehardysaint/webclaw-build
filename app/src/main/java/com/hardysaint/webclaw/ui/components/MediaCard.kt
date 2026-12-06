package com.hardysaint.webclaw.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hardysaint.webclaw.core.util.FormatUtils
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackMode
import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.ui.theme.BadgeAnim
import com.hardysaint.webclaw.ui.theme.BadgeArt
import com.hardysaint.webclaw.ui.theme.BadgeGif
import com.hardysaint.webclaw.ui.theme.BadgeScrim
import com.hardysaint.webclaw.ui.theme.BadgeVideo
import com.hardysaint.webclaw.ui.theme.BadgeWall
import com.hardysaint.webclaw.ui.theme.ClawAmber
import com.hardysaint.webclaw.ui.theme.ClawCyan
import com.hardysaint.webclaw.ui.theme.ClawIndigo
import com.hardysaint.webclaw.ui.theme.ClawRose
import com.hardysaint.webclaw.ui.theme.LocalReduceMotion

private val CompactCardShape = RoundedCornerShape(13.dp)
private val RegularCardShape = RoundedCornerShape(16.dp)
private val OverlayPillShape = RoundedCornerShape(7.dp)
private val TopCardScrimBrush = Brush.verticalGradient(
    colors = listOf(Color(0x6606080C), Color.Transparent)
)
private val BottomCardScrimBrush = Brush.verticalGradient(
    colors = listOf(Color.Transparent, Color(0x5206080C))
)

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
    val reduceMotion = LocalReduceMotion.current
    val shape = if (compact) CompactCardShape else RegularCardShape
    val maxTileDecodePx = if (compact) 380 else 560
    val candidates = remember(item.id, item.thumbnailUrl, item.previewUrl, item.fullUrl, autoplayGifs) {
        item.imageCandidateUrls(preferAnimated = autoplayGifs)
    }
    val bookmarkScale by animateFloatAsState(
        targetValue = if (isBookmarked) 1.08f else 1f,
        animationSpec = if (reduceMotion) tween(0) else spring(stiffness = Spring.StiffnessMediumLow),
        label = "bookmark_scale"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f), shape)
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
            WebClawMediaImage(
                candidateUrls = candidates,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                isAnimatedGif = item.mediaType == MediaType.GIF,
                autoplayGif = autoplayGifs,
                fallbackLabel = item.formatLabel ?: item.mediaType.shortBadge,
                allowRetry = true,
                maxDecodePx = maxTileDecodePx,
                modifier = Modifier.fillMaxSize()
            )

            // Subtle top & bottom gradient scrims (hoisted Brush instances — zero per-frame allocations)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .align(Alignment.TopCenter)
                    .background(TopCardScrimBrush)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .align(Alignment.BottomCenter)
                    .background(BottomCardScrimBrush)
            )

            // Top-left media type badge
            if (item.mediaType != MediaType.IMAGE) {
                MediaTypeBadge(
                    mediaType = item.mediaType,
                    durationMs = item.durationMs,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(if (compact) 6.dp else 8.dp)
                )
            } else if (item.formatLabel == "SVG") {
                SmallOverlayPill(
                    text = "SVG",
                    background = BadgeArt.copy(alpha = 0.9f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(if (compact) 6.dp else 8.dp)
                )
            }

            // Center frosted play glyph for video items
            if (item.mediaType == MediaType.VIDEO || item.playbackMode == PlaybackMode.EXTERNAL_ONLY) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(if (compact) 34.dp else 44.dp)
                        .clip(CircleShape)
                        .background(Color(0xAA080B10))
                        .border(1.25.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Play video",
                        tint = Color.White,
                        modifier = Modifier.size(if (compact) 20.dp else 26.dp)
                    )
                }
            }

            // Top-right quick bookmark toggle
            Surface(
                onClick = onBookmarkClick,
                shape = CircleShape,
                color = if (isBookmarked) MaterialTheme.colorScheme.primary else Color(0x9E080B10),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(if (compact) 5.dp else 7.dp)
                    .size(if (compact) 28.dp else 32.dp)
                    .graphicsLayer {
                        scaleX = bookmarkScale
                        scaleY = bookmarkScale
                    }
                    .border(
                        width = 0.75.dp,
                        color = if (isBookmarked) Color.Transparent else Color.White.copy(alpha = 0.24f),
                        shape = CircleShape
                    )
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

            // Bottom-right resolution / quality pill when supplied by source
            val resTag = if (item.mediaType == MediaType.IMAGE && item.width != null && item.height != null && !compact) {
                val maxSide = maxOf(item.width, item.height)
                when {
                    maxSide >= 3840 -> "4K"
                    maxSide >= 2560 -> "HD+"
                    else -> null
                }
            } else {
                null
            }
            if (resTag != null) {
                SmallOverlayPill(
                    text = resTag,
                    background = Color(0xAD080B10),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(7.dp)
                )
            }
        }

        if (!compact) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 11.dp, end = 3.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.5.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(providerAccentColor(item.providerId))
                        )
                        Spacer(Modifier.width(5.dp))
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
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(providerAccentColor(item.providerId))
                )
                Spacer(Modifier.width(4.dp))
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

fun providerAccentColor(providerId: ProviderId): Color = when (providerId) {
    ProviderId.WIKIMEDIA -> ClawCyan
    ProviderId.NASA -> BadgeAnim
    ProviderId.INTERNET_ARCHIVE -> ClawAmber
    ProviderId.OPENVERSE -> ClawIndigo
    ProviderId.CLEVELAND_ART -> Color(0xFF52D6A0)
    ProviderId.YOUTUBE -> ClawRose
    ProviderId.DAILYMOTION -> Color(0xFF33B5FF)
    ProviderId.PEERTUBE -> Color(0xFFF1680D)
    ProviderId.BLUESKY -> Color(0xFF1185FE)
    ProviderId.MASTODON -> Color(0xFF6364FF)
    ProviderId.LEMMY -> Color(0xFF00BC8C)
    ProviderId.UNSPLASH -> Color(0xFFD0D7E5)
    ProviderId.PIXABAY -> BadgeWall
    ProviderId.GIPHY -> BadgeGif
}

@Composable
fun MediaTypeBadge(
    mediaType: MediaType,
    modifier: Modifier = Modifier,
    durationMs: Long? = null
) {
    val bg = when (mediaType) {
        MediaType.VIDEO -> BadgeVideo.copy(alpha = 0.92f)
        MediaType.GIF -> BadgeGif.copy(alpha = 0.92f)
        MediaType.ANIMATION -> BadgeAnim.copy(alpha = 0.92f)
        MediaType.ILLUSTRATION -> BadgeArt.copy(alpha = 0.92f)
        MediaType.WALLPAPER -> BadgeWall.copy(alpha = 0.92f)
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
            .clip(OverlayPillShape)
            .background(background)
            .border(0.5.dp, Color.White.copy(alpha = 0.18f), OverlayPillShape)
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

/**
 * Draw-phase-only animated skeleton placeholder.
 * Reads animation progress solely inside [Modifier.drawBehind] so loading tiles never trigger
 * Compose recomposition or allocate per-frame `LinearGradient` objects while scrolling.
 */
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
    val pulseState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmer_alpha"
    )
    Box(
        modifier = modifier.drawBehind {
            drawRect(color = base)
            drawRect(color = highlight, alpha = 0.15f + pulseState.value * 0.65f)
        }
    )
}
