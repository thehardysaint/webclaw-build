package com.hardysaint.webclaw.ui.screens.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hardysaint.webclaw.core.util.ExternalActions
import com.hardysaint.webclaw.domain.model.ExploreCategory
import com.hardysaint.webclaw.domain.model.ExternalPlatform
import com.hardysaint.webclaw.domain.model.ExternalPlatformCatalog
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.ProviderStatus
import com.hardysaint.webclaw.domain.model.SortOption
import com.hardysaint.webclaw.ui.components.MediaTypeBadge
import com.hardysaint.webclaw.ui.components.ShimmerBox
import com.hardysaint.webclaw.ui.components.WebClawMediaImage

private val SpotlightCardShape = RoundedCornerShape(15.dp)
private val ClientHubCardShape = RoundedCornerShape(15.dp)
private val SpotlightScrimBrush = Brush.verticalGradient(
    colors = listOf(Color.Transparent, Color(0xCC0A0C10)),
    startY = 120f
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    onOpenCategory: (ExploreCategory, String) -> Unit,
    onOpenViewer: (MediaItem) -> Unit,
    onOpenProviders: () -> Unit,
    viewModel: ExploreViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val providers by viewModel.providerInfos.collectAsStateWithLifecycle()
    val credentials by viewModel.credentials.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Explore", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Open archives, social feeds & clients · no login required",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    onClick = {
                        val randomCat = state.visibleCategories.firstOrNull { it.isRandom }
                            ?: state.visibleCategories.first()
                        onOpenCategory(randomCat, viewModel.pickRandomTopic())
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.Shuffle,
                            contentDescription = "Random discovery",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Surprise",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Social & Video Clients Hub (no registration required; optional sign-in / custom frontends)
                item(key = "clients_hub") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Clients & Social Platforms", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "YouTube, TikTok, X, Reddit, Bluesky, Mastodon, Lemmy & more — no login required",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = onOpenProviders) {
                                Text("Configure")
                            }
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(ExternalPlatformCatalog.all, key = { "plat_${it.id}" }) { platform ->
                                val customBase = credentials.customFrontendFor(platform.id)
                                PlatformHubCard(
                                    platform = platform,
                                    hasCustomFrontend = customBase != null,
                                    onPrimaryClick = {
                                        val nativeId = platform.nativeProviderId
                                        if (nativeId != null) {
                                            onOpenCategory(
                                                ExploreCategory(
                                                    id = "client_${platform.id}",
                                                    title = platform.name,
                                                    subtitle = platform.tagline,
                                                    query = "",
                                                    feedLabel = platform.accessBadge,
                                                    accentHex = platform.accentHex,
                                                    preferredProviders = setOf(nativeId),
                                                    sortOption = SortOption.TRENDING
                                                ),
                                                ""
                                            )
                                        } else {
                                            ExternalActions.openExternalUrl(context, platform.buildBrowseUrl(customBase))
                                        }
                                    },
                                    onOpenExternal = {
                                        ExternalActions.openExternalUrl(context, platform.buildBrowseUrl(customBase))
                                    }
                                )
                            }
                        }
                    }
                }

                // Live spotlights from real providers
                items(state.previews, key = { "spot_${it.category.id}" }) { section ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(section.category.title, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    section.category.feedLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { onOpenCategory(section.category, section.category.query) }) {
                                Text("See all")
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }

                        if (section.isLoading) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(4) {
                                    ShimmerBox(
                                        modifier = Modifier
                                            .width(156.dp)
                                            .height(118.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                    )
                                }
                            }
                        } else if (section.items.isNotEmpty()) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(section.items, key = { "${section.category.id}_${it.id}" }) { item ->
                                    Box(
                                        modifier = Modifier
                                            .width(168.dp)
                                            .height(126.dp)
                                            .clip(SpotlightCardShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f), SpotlightCardShape)
                                            .clickable {
                                                viewModel.prepareQueue(section.items)
                                                onOpenViewer(item)
                                            }
                                    ) {
                                        WebClawMediaImage(
                                            candidateUrls = item.imageCandidateUrls(preferAnimated = false),
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Crop,
                                            fallbackLabel = item.mediaType.shortBadge,
                                            maxDecodePx = 380,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(SpotlightScrimBrush)
                                        )
                                        if (item.mediaType != MediaType.IMAGE) {
                                            MediaTypeBadge(
                                                mediaType = item.mediaType,
                                                durationMs = item.durationMs,
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(6.dp)
                                            )
                                        }
                                        Column(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(8.dp)
                                        ) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = item.providerId.shortName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.75f)
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = "Tap \"See all\" to browse this section.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }

                // Active provider pills
                item(key = "providers_strip") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Media Sources", style = MaterialTheme.typography.titleLarge)
                            TextButton(onClick = onOpenProviders) { Text("Manage") }
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(providers, key = { it.id.id }) { info ->
                                val dotColor = when (info.status) {
                                    ProviderStatus.AVAILABLE -> MaterialTheme.colorScheme.primary
                                    ProviderStatus.REQUIRES_API_KEY -> MaterialTheme.colorScheme.tertiary
                                    ProviderStatus.DISABLED -> MaterialTheme.colorScheme.outline
                                }
                                Surface(
                                    onClick = onOpenProviders,
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.border(
                                        0.75.dp,
                                        MaterialTheme.colorScheme.outlineVariant,
                                        RoundedCornerShape(12.dp)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(dotColor)
                                        )
                                        Column {
                                            Text(
                                                text = info.id.shortName,
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                            Text(
                                                text = info.status.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // All categories grid (2-column pairs)
                item(key = "categories_header") {
                    Text(
                        "Categories",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                val chunked = state.visibleCategories.chunked(2)
                items(chunked.size, key = { "cat_row_$it" }) { rowIdx ->
                    val pair = chunked[rowIdx]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { category ->
                            CategoryCard(
                                category = category,
                                onClick = {
                                    val query = if (category.isRandom) viewModel.pickRandomTopic() else category.query
                                    onOpenCategory(category, query)
                                },
                                onHide = { viewModel.hideCategory(category.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryCard(
    category: ExploreCategory,
    onClick: () -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(category.accentHex)
    Box(
        modifier = modifier
            .height(106.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.22f),
                        MaterialTheme.colorScheme.surfaceContainer
                    )
                )
            )
            .border(0.75.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                if (!category.isRandom) {
                    IconButton(
                        onClick = onHide,
                        modifier = Modifier.size(22.dp)
                    ) {
                        Icon(
                            Icons.Outlined.VisibilityOff,
                            contentDescription = "Hide ${category.title}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            Column {
                Text(
                    text = category.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = category.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PlatformHubCard(
    platform: ExternalPlatform,
    hasCustomFrontend: Boolean,
    onPrimaryClick: () -> Unit,
    onOpenExternal: () -> Unit
) {
    val accent = Color(platform.accentHex)
    val isLiveInApp = platform.nativeProviderId != null
    Column(
        modifier = Modifier
            .width(154.dp)
            .clip(ClientHubCardShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(
                width = 0.75.dp,
                color = if (isLiveInApp) accent.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
                shape = ClientHubCardShape
            )
            .clickable(onClick = onPrimaryClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    text = platform.shortName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = "Open ${platform.name}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(15.dp)
                    .clickable(onClick = onOpenExternal)
            )
        }
        Text(
            text = platform.tagline,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = if (isLiveInApp) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Text(
                text = if (hasCustomFrontend) "Custom URL" else platform.accessBadge,
                style = MaterialTheme.typography.labelSmall,
                color = if (isLiveInApp) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

