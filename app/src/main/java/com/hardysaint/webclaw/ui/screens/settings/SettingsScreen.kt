package com.hardysaint.webclaw.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Copyright
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hardysaint.webclaw.BuildConfig
import com.hardysaint.webclaw.core.util.ExternalActions
import com.hardysaint.webclaw.core.util.FormatUtils
import com.hardysaint.webclaw.domain.model.DefaultExploreCategories
import com.hardysaint.webclaw.domain.model.DownloadFolderOption
import com.hardysaint.webclaw.domain.model.GridDensity
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackQuality
import com.hardysaint.webclaw.domain.model.ProviderStatus
import com.hardysaint.webclaw.domain.model.SortOption
import com.hardysaint.webclaw.domain.model.ThemeMode
import com.hardysaint.webclaw.ui.components.WebClawBrandMark

private enum class InfoDialogType {
    LICENSES, PRIVACY, ATTRIBUTION
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onOpenProviders: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenHistory: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val providers by viewModel.providerInfos.collectAsStateWithLifecycle()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var activeDialog by remember { mutableStateOf<InfoDialogType?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    val readyCount = providers.count { it.status == ProviderStatus.AVAILABLE }
    val keyCount = providers.count { it.status == ProviderStatus.REQUIRES_API_KEY }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text("Settings", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Personalize appearance, sources, playback & privacy",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Appearance
            item(key = "appearance") {
                SettingsGroup("Appearance") {
                    ChipSettingBlock("Theme") {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ChipSettingBlock("Grid density") {
                        GridDensity.entries.forEach { density ->
                            FilterChip(
                                selected = prefs.gridDensity == density,
                                onClick = { viewModel.setGridDensity(density) },
                                label = { Text(density.label) }
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SwitchSettingRow(
                        title = "Reduce animations",
                        subtitle = "Disables shimmer gradients and crossfade transitions",
                        checked = prefs.reduceMotion,
                        onCheckedChange = viewModel::setReduceMotion
                    )
                }
            }

            // Discovery & Providers
            item(key = "discovery") {
                SettingsGroup("Discovery & Sources") {
                    NavSettingRow(
                        icon = Icons.Outlined.Hub,
                        title = "Sources & optional sign-in",
                        subtitle = "$readyCount live (no login needed) · $keyCount optional key sources",
                        onClick = onOpenProviders
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ChipSettingBlock("Default feed sort") {
                        SortOption.entries.forEach { sort ->
                            FilterChip(
                                selected = prefs.defaultSort == sort,
                                onClick = { viewModel.setDefaultSort(sort) },
                                label = { Text(sort.label) }
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ChipSettingBlock(
                        title = "Prioritized media types (local ordering)",
                        subtitle = "Moves selected types higher in the All feed without external tracking"
                    ) {
                        MediaType.entries.forEach { type ->
                            FilterChip(
                                selected = type in prefs.preferredMediaTypes,
                                onClick = { viewModel.togglePreferredMediaType(type) },
                                label = { Text(type.label) }
                            )
                        }
                    }
                    if (prefs.hiddenCategories.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ChipSettingBlock("Hidden Explore categories (tap to restore)") {
                            prefs.hiddenCategories.forEach { catId ->
                                val title = DefaultExploreCategories.all.firstOrNull { it.id == catId }?.title ?: catId
                                FilterChip(
                                    selected = false,
                                    onClick = { viewModel.restoreHiddenCategory(catId) },
                                    leadingIcon = { Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                    label = { Text(title) }
                                )
                            }
                        }
                    }
                }
            }

            // Playback
            item(key = "playback") {
                SettingsGroup("Playback") {
                    SwitchSettingRow(
                        title = "Autoplay animated GIFs",
                        subtitle = "Animate GIF previews in grids and viewer automatically",
                        checked = prefs.autoplayGifs,
                        onCheckedChange = viewModel::setAutoplayGifs
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SwitchSettingRow(
                        title = "Autoplay videos in viewer",
                        subtitle = "Disable to hold on the video poster until you tap play",
                        checked = prefs.autoplayVideoPreviews,
                        onCheckedChange = viewModel::setAutoplayVideoPreviews
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SwitchSettingRow(
                        title = "Mute videos by default",
                        subtitle = "Start in-app video playback muted until toggled",
                        checked = prefs.muteVideosByDefault,
                        onCheckedChange = viewModel::setMuteVideos
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ChipSettingBlock("Preferred quality") {
                        PlaybackQuality.entries.forEach { quality ->
                            FilterChip(
                                selected = prefs.playbackQuality == quality,
                                onClick = { viewModel.setPlaybackQuality(quality) },
                                label = { Text(quality.label) }
                            )
                        }
                    }
                }
            }

            // Downloads
            item(key = "downloads") {
                SettingsGroup("Downloads") {
                    NavSettingRow(
                        icon = Icons.Outlined.Download,
                        title = "Download manager",
                        subtitle = "View active, completed, or failed downloads",
                        onClick = onOpenDownloads
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ChipSettingBlock("Storage location") {
                        DownloadFolderOption.entries.forEach { opt ->
                            FilterChip(
                                selected = prefs.downloadFolder == opt,
                                onClick = { viewModel.setDownloadFolder(opt) },
                                leadingIcon = { Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                label = { Text(opt.label) }
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SwitchSettingRow(
                        title = "Download notifications",
                        subtitle = "Show progress and completion notifications",
                        checked = prefs.downloadNotifications,
                        onCheckedChange = viewModel::setDownloadNotifications
                    )
                }
            }

            // Privacy & Storage
            item(key = "privacy") {
                SettingsGroup("Privacy & Local Data") {
                    SwitchSettingRow(
                        title = "Save search history",
                        subtitle = "Stored locally on device only",
                        checked = prefs.recordSearchHistory,
                        onCheckedChange = viewModel::setRecordSearchHistory
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SwitchSettingRow(
                        title = "Save browsing history",
                        subtitle = "Records recently opened media locally",
                        checked = prefs.recordBrowsingHistory,
                        onCheckedChange = viewModel::setRecordBrowsingHistory
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    NavSettingRow(
                        icon = Icons.Outlined.History,
                        title = "Manage browsing history",
                        subtitle = "Review or remove individual entries",
                        onClick = onOpenHistory
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    NavSettingRow(
                        icon = Icons.Outlined.DeleteOutline,
                        title = "Clear search history",
                        subtitle = "Deletes all stored search queries",
                        onClick = viewModel::clearSearchHistory
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    NavSettingRow(
                        icon = Icons.Outlined.DeleteOutline,
                        title = "Clear browsing history",
                        subtitle = "Deletes all recently viewed media entries",
                        onClick = viewModel::clearBrowsingHistory
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    val cacheSubtitle = when (val bytes = cacheSizeBytes) {
                        null -> "Calculating cache usage…"
                        0L -> "Empty · no cached images or responses"
                        else -> "Using ${FormatUtils.formatFileSize(bytes) ?: "0 B"} · tap to clear"
                    }
                    NavSettingRow(
                        icon = Icons.Outlined.CleaningServices,
                        title = "Clear image cache",
                        subtitle = cacheSubtitle,
                        onClick = viewModel::clearImageCache
                    )
                }
            }

            // Application & Legal
            item(key = "application") {
                SettingsGroup("Application") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WebClawBrandMark(size = 44.dp)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text("WebClaw", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · Apache-2.0",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Maintained by thehardysaint",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    NavSettingRow(
                        icon = Icons.Outlined.Code,
                        title = "Open-source licenses",
                        subtitle = "AndroidX, Compose, Coil, Media3, OkHttp, Retrofit, Hilt, Room",
                        onClick = { activeDialog = InfoDialogType.LICENSES }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    NavSettingRow(
                        icon = Icons.Outlined.PrivacyTip,
                        title = "Privacy policy",
                        subtitle = "Local-first architecture, zero analytics",
                        onClick = { activeDialog = InfoDialogType.PRIVACY }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    NavSettingRow(
                        icon = Icons.Outlined.Copyright,
                        title = "Terms & attribution",
                        subtitle = "Respecting third-party media licenses & creators",
                        onClick = { activeDialog = InfoDialogType.ATTRIBUTION }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    NavSettingRow(
                        icon = Icons.AutoMirrored.Outlined.OpenInNew,
                        title = "GitHub repository",
                        subtitle = BuildConfig.REPO_URL.removePrefix("https://"),
                        onClick = { ExternalActions.openExternalUrl(context, BuildConfig.REPO_URL) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    NavSettingRow(
                        icon = Icons.Outlined.BugReport,
                        title = "Report an issue",
                        subtitle = "Open GitHub Issues tracker",
                        onClick = { ExternalActions.openExternalUrl(context, "${BuildConfig.REPO_URL}/issues") }
                    )
                }
            }

            item(key = "bottom_space") { Spacer(Modifier.height(16.dp)) }
        }
    }

    activeDialog?.let { dialogType ->
        val (title, body) = when (dialogType) {
            InfoDialogType.LICENSES -> "Open-Source Licenses" to """
                WebClaw is licensed under the Apache License, Version 2.0.

                Major open-source dependencies:
                • Kotlin & Kotlin Coroutines / Serialization — Apache-2.0
                • AndroidX Jetpack Compose, Material 3, Room, DataStore, WorkManager, Navigation — Apache-2.0
                • AndroidX Media3 (ExoPlayer) — Apache-2.0
                • Dagger / Hilt — Apache-2.0
                • Coil 3 (Compose, OkHttp, GIF, SVG, Video) — Apache-2.0
                • Retrofit & OkHttp (Square) — Apache-2.0
            """.trimIndent()

            InfoDialogType.PRIVACY -> "Privacy Policy" to """
                WebClaw is designed with local-first privacy:
                • Zero third-party analytics, crash telemetry, or ad SDKs.
                • Bookmarks, favorites, collections, search history, and browsing history remain strictly on your device in Room & DataStore.
                • Network requests are made directly over HTTPS to the public media providers you have enabled (Wikimedia Commons, NASA Images, Internet Archive, Openverse, and any optional API-key provider you configure).
                • Each external provider applies its own privacy policy when serving search queries or media files.
            """.trimIndent()

            InfoDialogType.ATTRIBUTION -> "Terms & Attribution" to """
                WebClaw is a visual media discovery client and viewer. It does not host or own the third-party media surfaced from external catalogs.
                • Always review each item's license and attribution banner in Media Details before reusing or redistributing downloaded media.
                • Platforms that disallow external playback or downloading (such as YouTube) open in their official app or browser.
                • Powered by public APIs including Wikimedia Commons, NASA Image and Video Library, Internet Archive, and Openverse (plus optional Unsplash, Pixabay, GIPHY, and YouTube integrations when configured).
            """.trimIndent()
        }
        AlertDialog(
            onDismissRequest = { activeDialog = null },
            title = { Text(title) },
            text = {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                TextButton(onClick = { activeDialog = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
        ) {
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipSettingBlock(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun SwitchSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.bodyLarge) },
        supportingContent = { Text(subtitle, style = MaterialTheme.typography.bodySmall) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onCheckedChange) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable { onCheckedChange(!checked) }
    )
}

@Composable
private fun NavSettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.bodyLarge) },
        supportingContent = { Text(subtitle, style = MaterialTheme.typography.bodySmall) },
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        trailingContent = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick)
    )
}
