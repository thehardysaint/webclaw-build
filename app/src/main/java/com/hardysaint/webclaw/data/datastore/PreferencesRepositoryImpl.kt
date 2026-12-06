package com.hardysaint.webclaw.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hardysaint.webclaw.domain.model.AppPreferences
import com.hardysaint.webclaw.domain.model.DownloadFolderOption
import com.hardysaint.webclaw.domain.model.GridDensity
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackQuality
import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.domain.model.SortOption
import com.hardysaint.webclaw.domain.model.ThemeMode
import com.hardysaint.webclaw.domain.repository.PreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.webClawDataStore: DataStore<Preferences> by preferencesDataStore(name = "webclaw_prefs")

@Singleton
class PreferencesRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : PreferencesRepository {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val GRID_DENSITY = stringPreferencesKey("grid_density")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val ENABLED_PROVIDERS = stringSetPreferencesKey("enabled_providers")
        val SEEN_PROVIDERS = stringSetPreferencesKey("seen_providers")
        val PREFERRED_MEDIA_TYPES = stringSetPreferencesKey("preferred_media_types")
        val DEFAULT_SORT = stringPreferencesKey("default_sort")
        val AUTOPLAY_GIFS = booleanPreferencesKey("autoplay_gifs")
        val AUTOPLAY_VIDEO_PREVIEWS = booleanPreferencesKey("autoplay_video_previews")
        val PLAYBACK_QUALITY = stringPreferencesKey("playback_quality")
        val MUTE_VIDEOS = booleanPreferencesKey("mute_videos_default")
        val DOWNLOAD_FOLDER = stringPreferencesKey("download_folder")
        val DOWNLOAD_NOTIFICATIONS = booleanPreferencesKey("download_notifications")
        val RECORD_SEARCH_HISTORY = booleanPreferencesKey("record_search_history")
        val RECORD_BROWSING_HISTORY = booleanPreferencesKey("record_browsing_history")
        val HIDDEN_CATEGORIES = stringSetPreferencesKey("hidden_categories")
    }

    override val preferences: Flow<AppPreferences> = context.webClawDataStore.data
        .catch { ex ->
            if (ex is IOException) emit(emptyPreferences()) else throw ex
        }
        .map { prefs ->
            val enabledRaw = prefs[Keys.ENABLED_PROVIDERS]
            val seenRaw = prefs[Keys.SEEN_PROVIDERS]
            val enabledProviders = if (enabledRaw == null) {
                ProviderId.defaultEnabledIds
            } else {
                val saved = enabledRaw.mapNotNull(ProviderId::fromId).toMutableSet()
                // Auto-enable newly introduced zero-key providers for upgrading users without
                // re-enabling providers the user explicitly toggled off.
                val knownBefore = seenRaw?.mapNotNull(ProviderId::fromId)?.toSet()
                    ?: setOf(
                        ProviderId.WIKIMEDIA,
                        ProviderId.NASA,
                        ProviderId.INTERNET_ARCHIVE,
                        ProviderId.OPENVERSE,
                        ProviderId.CLEVELAND_ART,
                        ProviderId.UNSPLASH,
                        ProviderId.PIXABAY,
                        ProviderId.GIPHY
                    )
                for (id in ProviderId.defaultEnabledIds) {
                    if (id !in knownBefore) saved.add(id)
                }
                saved
            }

            val preferredTypes = prefs[Keys.PREFERRED_MEDIA_TYPES]
                .orEmpty()
                .mapNotNull { runCatching { MediaType.valueOf(it) }.getOrNull() }
                .toSet()

            AppPreferences(
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: ThemeMode.DARK,
                gridDensity = prefs[Keys.GRID_DENSITY]?.let { runCatching { GridDensity.valueOf(it) }.getOrNull() }
                    ?: GridDensity.COMFORTABLE,
                reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
                enabledProviders = enabledProviders,
                preferredMediaTypes = preferredTypes,
                defaultSort = prefs[Keys.DEFAULT_SORT]?.let { runCatching { SortOption.valueOf(it) }.getOrNull() }
                    ?: SortOption.POPULAR,
                autoplayGifs = prefs[Keys.AUTOPLAY_GIFS] ?: true,
                autoplayVideoPreviews = prefs[Keys.AUTOPLAY_VIDEO_PREVIEWS] ?: true,
                playbackQuality = prefs[Keys.PLAYBACK_QUALITY]?.let { runCatching { PlaybackQuality.valueOf(it) }.getOrNull() }
                    ?: PlaybackQuality.AUTO,
                muteVideosByDefault = prefs[Keys.MUTE_VIDEOS] ?: false,
                downloadFolder = prefs[Keys.DOWNLOAD_FOLDER]?.let { runCatching { DownloadFolderOption.valueOf(it) }.getOrNull() }
                    ?: DownloadFolderOption.WEBCLAW_MEDIA,
                downloadNotifications = prefs[Keys.DOWNLOAD_NOTIFICATIONS] ?: true,
                recordSearchHistory = prefs[Keys.RECORD_SEARCH_HISTORY] ?: true,
                recordBrowsingHistory = prefs[Keys.RECORD_BROWSING_HISTORY] ?: true,
                hiddenCategories = prefs[Keys.HIDDEN_CATEGORIES].orEmpty()
            )
        }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.webClawDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    override suspend fun setGridDensity(density: GridDensity) {
        context.webClawDataStore.edit { it[Keys.GRID_DENSITY] = density.name }
    }

    override suspend fun setReduceMotion(reduce: Boolean) {
        context.webClawDataStore.edit { it[Keys.REDUCE_MOTION] = reduce }
    }

    override suspend fun setProviderEnabled(providerId: ProviderId, enabled: Boolean) {
        context.webClawDataStore.edit { prefs ->
            val current = prefs[Keys.ENABLED_PROVIDERS]?.toMutableSet()
                ?: ProviderId.defaultEnabledIds.map { it.id }.toMutableSet()
            val seenBefore = prefs[Keys.SEEN_PROVIDERS]
            if (seenBefore == null && prefs[Keys.ENABLED_PROVIDERS] != null) {
                val legacyIds = setOf("wikimedia", "nasa", "internet_archive", "openverse", "cleveland_art", "unsplash", "pixabay", "giphy")
                for (id in ProviderId.defaultEnabledIds) {
                    if (id.id !in legacyIds) current.add(id.id)
                }
            }
            if (enabled) current.add(providerId.id) else current.remove(providerId.id)
            prefs[Keys.ENABLED_PROVIDERS] = current
            prefs[Keys.SEEN_PROVIDERS] = ProviderId.entries.map { it.id }.toSet()
        }
    }

    override suspend fun setPreferredMediaTypes(types: Set<MediaType>) {
        context.webClawDataStore.edit { it[Keys.PREFERRED_MEDIA_TYPES] = types.map { t -> t.name }.toSet() }
    }

    override suspend fun setDefaultSort(sort: SortOption) {
        context.webClawDataStore.edit { it[Keys.DEFAULT_SORT] = sort.name }
    }

    override suspend fun setAutoplayGifs(enabled: Boolean) {
        context.webClawDataStore.edit { it[Keys.AUTOPLAY_GIFS] = enabled }
    }

    override suspend fun setAutoplayVideoPreviews(enabled: Boolean) {
        context.webClawDataStore.edit { it[Keys.AUTOPLAY_VIDEO_PREVIEWS] = enabled }
    }

    override suspend fun setPlaybackQuality(quality: PlaybackQuality) {
        context.webClawDataStore.edit { it[Keys.PLAYBACK_QUALITY] = quality.name }
    }

    override suspend fun setMuteVideosByDefault(muted: Boolean) {
        context.webClawDataStore.edit { it[Keys.MUTE_VIDEOS] = muted }
    }

    override suspend fun setDownloadFolder(folder: DownloadFolderOption) {
        context.webClawDataStore.edit { it[Keys.DOWNLOAD_FOLDER] = folder.name }
    }

    override suspend fun setDownloadNotifications(enabled: Boolean) {
        context.webClawDataStore.edit { it[Keys.DOWNLOAD_NOTIFICATIONS] = enabled }
    }

    override suspend fun setRecordSearchHistory(enabled: Boolean) {
        context.webClawDataStore.edit { it[Keys.RECORD_SEARCH_HISTORY] = enabled }
    }

    override suspend fun setRecordBrowsingHistory(enabled: Boolean) {
        context.webClawDataStore.edit { it[Keys.RECORD_BROWSING_HISTORY] = enabled }
    }

    override suspend fun toggleHiddenCategory(categoryId: String) {
        context.webClawDataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_CATEGORIES].orEmpty().toMutableSet()
            if (!current.add(categoryId)) current.remove(categoryId)
            prefs[Keys.HIDDEN_CATEGORIES] = current
        }
    }
}
