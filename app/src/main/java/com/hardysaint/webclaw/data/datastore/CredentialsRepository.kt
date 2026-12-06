package com.hardysaint.webclaw.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hardysaint.webclaw.data.network.RuntimeCredentialsHolder
import com.hardysaint.webclaw.domain.model.ServiceCredentials
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.credentialsDataStore: DataStore<Preferences> by preferencesDataStore(name = "webclaw_credentials")

/**
 * Stores optional user-supplied API keys, revocable app passwords (e.g. Bluesky), custom
 * Mastodon/Lemmy instance hosts, YouTube RSS channel IDs, and custom frontend URLs locally on
 * device. Keeps [RuntimeCredentialsHolder] synchronized in real time.
 */
@Singleton
class CredentialsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val runtimeHolder: RuntimeCredentialsHolder
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private object Keys {
        val UNSPLASH = stringPreferencesKey("unsplash_key")
        val PIXABAY = stringPreferencesKey("pixabay_key")
        val GIPHY = stringPreferencesKey("giphy_key")
        val YOUTUBE = stringPreferencesKey("youtube_key")
        val YOUTUBE_CHANNELS = stringPreferencesKey("youtube_channel_ids")
        val BLUESKY_ID = stringPreferencesKey("bluesky_identifier")
        val BLUESKY_PASS = stringPreferencesKey("bluesky_app_password")
        val MASTODON_HOST = stringPreferencesKey("mastodon_instance")
        val MASTODON_TOKEN = stringPreferencesKey("mastodon_token")
        val LEMMY_HOST = stringPreferencesKey("lemmy_instance")
        val FRONTEND_YT = stringPreferencesKey("frontend_youtube")
        val FRONTEND_X = stringPreferencesKey("frontend_x")
        val FRONTEND_REDDIT = stringPreferencesKey("frontend_reddit")
        val FRONTEND_TIKTOK = stringPreferencesKey("frontend_tiktok")
    }

    val userOverrides: Flow<ServiceCredentials> = context.credentialsDataStore.data
        .catch { ex -> if (ex is IOException) emit(emptyPreferences()) else throw ex }
        .map { p ->
            ServiceCredentials(
                unsplashAccessKey = p[Keys.UNSPLASH].orEmpty(),
                pixabayApiKey = p[Keys.PIXABAY].orEmpty(),
                giphyApiKey = p[Keys.GIPHY].orEmpty(),
                youtubeApiKey = p[Keys.YOUTUBE].orEmpty(),
                youtubeChannelIds = p[Keys.YOUTUBE_CHANNELS].orEmpty(),
                blueskyIdentifier = p[Keys.BLUESKY_ID].orEmpty(),
                blueskyAppPassword = p[Keys.BLUESKY_PASS].orEmpty(),
                mastodonInstance = p[Keys.MASTODON_HOST]?.ifBlank { null }
                    ?: ServiceCredentials.DEFAULT_MASTODON_INSTANCE,
                mastodonAccessToken = p[Keys.MASTODON_TOKEN].orEmpty(),
                lemmyInstance = p[Keys.LEMMY_HOST]?.ifBlank { null }
                    ?: ServiceCredentials.DEFAULT_LEMMY_INSTANCE,
                customYouTubeFrontend = p[Keys.FRONTEND_YT].orEmpty(),
                customXFrontend = p[Keys.FRONTEND_X].orEmpty(),
                customRedditFrontend = p[Keys.FRONTEND_REDDIT].orEmpty(),
                customTikTokFrontend = p[Keys.FRONTEND_TIKTOK].orEmpty()
            )
        }

    val effectiveCredentials = runtimeHolder.state

    init {
        scope.launch {
            userOverrides.collect { overrides ->
                runtimeHolder.updateUserOverrides(overrides)
            }
        }
    }

    suspend fun update(transform: (ServiceCredentials) -> ServiceCredentials) {
        var latest = runtimeHolder.current
        context.credentialsDataStore.edit { p ->
            val current = ServiceCredentials(
                unsplashAccessKey = p[Keys.UNSPLASH].orEmpty(),
                pixabayApiKey = p[Keys.PIXABAY].orEmpty(),
                giphyApiKey = p[Keys.GIPHY].orEmpty(),
                youtubeApiKey = p[Keys.YOUTUBE].orEmpty(),
                youtubeChannelIds = p[Keys.YOUTUBE_CHANNELS].orEmpty(),
                blueskyIdentifier = p[Keys.BLUESKY_ID].orEmpty(),
                blueskyAppPassword = p[Keys.BLUESKY_PASS].orEmpty(),
                mastodonInstance = p[Keys.MASTODON_HOST]?.ifBlank { null }
                    ?: ServiceCredentials.DEFAULT_MASTODON_INSTANCE,
                mastodonAccessToken = p[Keys.MASTODON_TOKEN].orEmpty(),
                lemmyInstance = p[Keys.LEMMY_HOST]?.ifBlank { null }
                    ?: ServiceCredentials.DEFAULT_LEMMY_INSTANCE,
                customYouTubeFrontend = p[Keys.FRONTEND_YT].orEmpty(),
                customXFrontend = p[Keys.FRONTEND_X].orEmpty(),
                customRedditFrontend = p[Keys.FRONTEND_REDDIT].orEmpty(),
                customTikTokFrontend = p[Keys.FRONTEND_TIKTOK].orEmpty()
            )
            val next = transform(current)
            latest = next
            p[Keys.UNSPLASH] = next.unsplashAccessKey.trim()
            p[Keys.PIXABAY] = next.pixabayApiKey.trim()
            p[Keys.GIPHY] = next.giphyApiKey.trim()
            p[Keys.YOUTUBE] = next.youtubeApiKey.trim()
            p[Keys.YOUTUBE_CHANNELS] = next.youtubeChannelIds.trim()
            p[Keys.BLUESKY_ID] = next.blueskyIdentifier.trim()
            p[Keys.BLUESKY_PASS] = next.blueskyAppPassword.trim()
            p[Keys.MASTODON_HOST] = ServiceCredentials.normalizeHost(
                next.mastodonInstance,
                ServiceCredentials.DEFAULT_MASTODON_INSTANCE
            )
            p[Keys.MASTODON_TOKEN] = next.mastodonAccessToken.trim()
            p[Keys.LEMMY_HOST] = ServiceCredentials.normalizeHost(
                next.lemmyInstance,
                ServiceCredentials.DEFAULT_LEMMY_INSTANCE
            )
            p[Keys.FRONTEND_YT] = next.customYouTubeFrontend.trim()
            p[Keys.FRONTEND_X] = next.customXFrontend.trim()
            p[Keys.FRONTEND_REDDIT] = next.customRedditFrontend.trim()
            p[Keys.FRONTEND_TIKTOK] = next.customTikTokFrontend.trim()
        }
        runtimeHolder.updateUserOverrides(latest)
    }

    suspend fun clearAll() {
        context.credentialsDataStore.edit { it.clear() }
        runtimeHolder.updateUserOverrides(ServiceCredentials())
    }
}
