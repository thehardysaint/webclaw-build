package com.hardysaint.webclaw.domain.model

import androidx.compose.runtime.Immutable

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("Follow system")
}

enum class GridDensity(val label: String, val compactColumns: Int, val mediumColumns: Int, val expandedColumns: Int) {
    COMFORTABLE("Comfortable", 2, 3, 4),
    COMPACT("Compact", 3, 4, 5),
    SPACIOUS("Spacious", 1, 2, 3)
}

enum class PlaybackQuality(val label: String) {
    AUTO("Auto"),
    HIGH("High"),
    DATA_SAVER("Data saver")
}

enum class DownloadFolderOption(val label: String, val relativeDir: String) {
    WEBCLAW_MEDIA("Media folders (WebClaw)", "WebClaw"),
    DOWNLOADS_FOLDER("Downloads/WebClaw", "Download/WebClaw"),
    APP_PRIVATE("App-private storage", "App/Downloads")
}

@Immutable
data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val gridDensity: GridDensity = GridDensity.COMFORTABLE,
    val reduceMotion: Boolean = false,
    val enabledProviders: Set<ProviderId> = ProviderId.defaultEnabledIds,
    val preferredMediaTypes: Set<MediaType> = emptySet(),
    val defaultSort: SortOption = SortOption.POPULAR,
    val autoplayGifs: Boolean = true,
    val autoplayVideoPreviews: Boolean = true,
    val playbackQuality: PlaybackQuality = PlaybackQuality.AUTO,
    val muteVideosByDefault: Boolean = false,
    val downloadFolder: DownloadFolderOption = DownloadFolderOption.WEBCLAW_MEDIA,
    val downloadNotifications: Boolean = true,
    val recordSearchHistory: Boolean = true,
    val recordBrowsingHistory: Boolean = true,
    val hiddenCategories: Set<String> = emptySet()
)
