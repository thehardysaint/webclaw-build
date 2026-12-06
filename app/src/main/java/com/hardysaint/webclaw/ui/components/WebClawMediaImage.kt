package com.hardysaint.webclaw.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.gif.repeatCount
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.allowRgb565
import coil3.request.crossfade
import coil3.size.Precision
import com.hardysaint.webclaw.ui.theme.LocalReduceMotion

/**
 * Lightweight, high-FPS media image component backed by Coil 3 [AsyncImage] (avoiding the overhead
 * of SubcomposeAsyncImage inside scrolling staggered grids).
 *
 * Automatically cascades through [candidateUrls] whenever a thumbnail proxy or CDN returns an
 * error (e.g. Openverse 429/424 -> direct upstream file URL; Wikimedia step -> original), remembers
 * its [ImageRequest] across recompositions, displays a smooth shimmer skeleton while loading, and
 * offers an optional inline tap-to-retry pill if every candidate fails.
 */
@Composable
fun WebClawMediaImage(
    candidateUrls: List<String>,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    isAnimatedGif: Boolean = false,
    autoplayGif: Boolean = true,
    fallbackLabel: String? = null,
    showShimmer: Boolean = true,
    allowRetry: Boolean = false,
    maxDecodePx: Int? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    onLoaded: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val reduceMotion = LocalReduceMotion.current

    val cleanCandidates = remember(candidateUrls) {
        candidateUrls.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    var candidateIndex by remember(cleanCandidates) { mutableIntStateOf(0) }
    var retryNonce by remember(cleanCandidates) { mutableIntStateOf(0) }
    var isLoading by remember(cleanCandidates) { mutableStateOf(cleanCandidates.isNotEmpty()) }
    var isFailed by remember(cleanCandidates) { mutableStateOf(cleanCandidates.isEmpty()) }

    val activeUrl = cleanCandidates.getOrNull(candidateIndex)

    val request = remember(activeUrl, retryNonce, isAnimatedGif, autoplayGif, reduceMotion, maxDecodePx) {
        activeUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .precision(Precision.INEXACT)
                .allowHardware(!isAnimatedGif)
                .allowRgb565(!isAnimatedGif)
                .crossfade(if (reduceMotion || isAnimatedGif) 0 else 140)
                .apply {
                    if (maxDecodePx != null && !isAnimatedGif) {
                        size(maxDecodePx)
                    }
                    if (retryNonce > 0) {
                        memoryCachePolicy(CachePolicy.WRITE_ONLY)
                        diskCachePolicy(CachePolicy.WRITE_ONLY)
                        memoryCacheKey("${url}_r$retryNonce")
                    }
                    if (isAnimatedGif && !autoplayGif) {
                        repeatCount(0)
                    }
                }
                .build()
        }
    }

    Box(
        modifier = modifier.background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        if (request != null && !isFailed) {
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
                onLoading = {
                    isLoading = true
                },
                onSuccess = {
                    isLoading = false
                    isFailed = false
                    onLoaded?.invoke()
                },
                onError = {
                    if (candidateIndex + 1 < cleanCandidates.size) {
                        candidateIndex += 1
                        isLoading = true
                        isFailed = false
                    } else {
                        isLoading = false
                        isFailed = true
                    }
                }
            )
        }

        if (isLoading && showShimmer) {
            ShimmerBox(modifier = Modifier.fillMaxSize())
        }

        if (isFailed) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(containerColor)
                    .then(
                        if (allowRetry && cleanCandidates.isNotEmpty()) {
                            Modifier.clickable {
                                candidateIndex = 0
                                retryNonce += 1
                                isFailed = false
                                isLoading = true
                            }
                        } else {
                            Modifier
                        }
                    )
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.BrokenImage,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(24.dp)
                )
                if (!fallbackLabel.isNullOrBlank()) {
                    Text(
                        text = fallbackLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                if (allowRetry && cleanCandidates.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Retry preview",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "Retry",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
