package com.hardysaint.webclaw.di

import android.content.Context
import androidx.room.Room
import com.hardysaint.webclaw.BuildConfig
import com.hardysaint.webclaw.data.database.WebClawDatabase
import com.hardysaint.webclaw.data.database.dao.CollectionDao
import com.hardysaint.webclaw.data.database.dao.DownloadDao
import com.hardysaint.webclaw.data.database.dao.HistoryDao
import com.hardysaint.webclaw.data.database.dao.SavedMediaDao
import com.hardysaint.webclaw.data.datastore.PreferencesRepositoryImpl
import com.hardysaint.webclaw.data.network.HttpsRedirectInterceptor
import com.hardysaint.webclaw.data.network.ProviderApiCredentials
import com.hardysaint.webclaw.data.network.RuntimeCredentialsHolder
import com.hardysaint.webclaw.data.network.TransientRetryInterceptor
import com.hardysaint.webclaw.data.network.UserAgentInterceptor
import com.hardysaint.webclaw.data.network.api.BlueskyApi
import com.hardysaint.webclaw.data.network.api.ClevelandArtApi
import com.hardysaint.webclaw.data.network.api.DailymotionApi
import com.hardysaint.webclaw.data.network.api.GiphyApi
import com.hardysaint.webclaw.data.network.api.InternetArchiveApi
import com.hardysaint.webclaw.data.network.api.LemmyApi
import com.hardysaint.webclaw.data.network.api.MastodonApi
import com.hardysaint.webclaw.data.network.api.NasaApi
import com.hardysaint.webclaw.data.network.api.OpenverseApi
import com.hardysaint.webclaw.data.network.api.PeerTubeApi
import com.hardysaint.webclaw.data.network.api.PixabayApi
import com.hardysaint.webclaw.data.network.api.UnsplashApi
import com.hardysaint.webclaw.data.network.api.WikimediaApi
import com.hardysaint.webclaw.data.network.api.YouTubeApi
import com.hardysaint.webclaw.data.provider.BlueskyProvider
import com.hardysaint.webclaw.data.provider.ClevelandArtProvider
import com.hardysaint.webclaw.data.provider.DailymotionProvider
import com.hardysaint.webclaw.data.provider.DefaultProviderRegistry
import com.hardysaint.webclaw.data.provider.GiphyProvider
import com.hardysaint.webclaw.data.provider.InternetArchiveProvider
import com.hardysaint.webclaw.data.provider.LemmyProvider
import com.hardysaint.webclaw.data.provider.MastodonProvider
import com.hardysaint.webclaw.data.provider.NasaProvider
import com.hardysaint.webclaw.data.provider.OpenverseProvider
import com.hardysaint.webclaw.data.provider.PeerTubeProvider
import com.hardysaint.webclaw.data.provider.PixabayProvider
import com.hardysaint.webclaw.data.provider.UnsplashProvider
import com.hardysaint.webclaw.data.provider.WikimediaProvider
import com.hardysaint.webclaw.data.provider.YouTubeProvider
import com.hardysaint.webclaw.data.repository.DownloadRepositoryImpl
import com.hardysaint.webclaw.data.repository.HistoryRepositoryImpl
import com.hardysaint.webclaw.data.repository.LibraryRepositoryImpl
import com.hardysaint.webclaw.data.repository.MediaDiscoveryRepositoryImpl
import com.hardysaint.webclaw.domain.provider.MediaProvider
import com.hardysaint.webclaw.domain.provider.ProviderRegistry
import com.hardysaint.webclaw.domain.repository.DownloadRepository
import com.hardysaint.webclaw.domain.repository.HistoryRepository
import com.hardysaint.webclaw.domain.repository.LibraryRepository
import com.hardysaint.webclaw.domain.repository.MediaDiscoveryRepository
import com.hardysaint.webclaw.domain.repository.PreferencesRepository
import com.hardysaint.webclaw.download.DownloadScheduler
import com.hardysaint.webclaw.download.WorkManagerDownloadScheduler
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApiHttpClient

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class MediaHttpClient

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class StreamHttpClient

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    /**
     * JSON API pipeline used exclusively by Retrofit services so API discovery/search calls
     * never stall behind concurrent image thumbnail downloads.
     */
    @Provides
    @Singleton
    @ApiHttpClient
    fun provideApiOkHttpClient(@ApplicationContext context: Context): OkHttpClient {
        val cache = Cache(File(context.cacheDir, "http_cache"), 25L * 1024L * 1024L)
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
            redactHeader("Authorization")
        }
        val dispatcher = Dispatcher().apply {
            maxRequests = 48
            maxRequestsPerHost = 8
        }
        return OkHttpClient.Builder()
            .cache(cache)
            .dispatcher(dispatcher)
            .connectionPool(ConnectionPool(12, 5, TimeUnit.MINUTES))
            .addInterceptor(UserAgentInterceptor(defaultAccept = UserAgentInterceptor.ACCEPT_JSON))
            .addInterceptor(HttpsRedirectInterceptor())
            .addInterceptor(logging)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(16, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(true)
            .build()
    }

    /**
     * Dedicated image/thumbnail pipeline for Coil 3.
     * - Sends `Accept: image/*,*/*;q=0.5` (prevents HTTP 406 from Openverse thumbnail proxy).
     * - Sends descriptive `User-Agent` (prevents HTTP 403 from Wikimedia Commons).
     * - Upgrades `http://` redirects to `https://` without violating cleartext network security.
     * - Retries brief 429/5xx bursts with bounded backoff.
     * - Skips duplicate OkHttp disk caching because Coil manages its own 200 MB disk cache.
     */
    @Provides
    @Singleton
    @MediaHttpClient
    fun provideMediaOkHttpClient(): OkHttpClient {
        val dispatcher = Dispatcher().apply {
            maxRequests = 56
            maxRequestsPerHost = 10
        }
        return OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
            .addInterceptor(UserAgentInterceptor(defaultAccept = UserAgentInterceptor.ACCEPT_IMAGE))
            .addInterceptor(TransientRetryInterceptor(maxRetries = 2))
            .addInterceptor(HttpsRedirectInterceptor())
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(true)
            .build()
    }

    /**
     * Uncached streaming pipeline for Media3 ExoPlayer and WorkManager file downloads.
     * Supports HTTP `Range` (`206 Partial Content`) cleanly without cache contention and upgrades
     * `http://` archive redirects to `https://`.
     */
    @Provides
    @Singleton
    @StreamHttpClient
    fun provideStreamOkHttpClient(): OkHttpClient {
        val dispatcher = Dispatcher().apply {
            maxRequests = 16
            maxRequestsPerHost = 4
        }
        return OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(ConnectionPool(6, 5, TimeUnit.MINUTES))
            .addInterceptor(UserAgentInterceptor(defaultAccept = UserAgentInterceptor.ACCEPT_ANY))
            .addInterceptor(HttpsRedirectInterceptor())
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(true)
            .build()
    }

    @Provides
    @Singleton
    fun provideCredentials(): ProviderApiCredentials = ProviderApiCredentials(
        unsplashAccessKey = BuildConfig.UNSPLASH_ACCESS_KEY,
        pixabayApiKey = BuildConfig.PIXABAY_API_KEY,
        giphyApiKey = BuildConfig.GIPHY_API_KEY,
        youtubeApiKey = BuildConfig.YOUTUBE_API_KEY
    )

    @Provides
    @Singleton
    fun provideRuntimeCredentialsHolder(defaults: ProviderApiCredentials): RuntimeCredentialsHolder =
        RuntimeCredentialsHolder(defaults)

    private fun buildRetrofit(baseUrl: String, client: OkHttpClient, json: Json): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json; charset=UTF-8".toMediaType()))
            .build()

    @Provides @Singleton
    fun provideWikimediaApi(@ApiHttpClient client: OkHttpClient, json: Json): WikimediaApi =
        buildRetrofit("https://commons.wikimedia.org/", client, json).create(WikimediaApi::class.java)

    @Provides @Singleton
    fun provideNasaApi(@ApiHttpClient client: OkHttpClient, json: Json): NasaApi =
        buildRetrofit("https://images-api.nasa.gov/", client, json).create(NasaApi::class.java)

    @Provides @Singleton
    fun provideInternetArchiveApi(@ApiHttpClient client: OkHttpClient, json: Json): InternetArchiveApi =
        buildRetrofit("https://archive.org/", client, json).create(InternetArchiveApi::class.java)

    @Provides @Singleton
    fun provideOpenverseApi(@ApiHttpClient client: OkHttpClient, json: Json): OpenverseApi =
        buildRetrofit("https://api.openverse.org/", client, json).create(OpenverseApi::class.java)

    @Provides @Singleton
    fun provideClevelandArtApi(@ApiHttpClient client: OkHttpClient, json: Json): ClevelandArtApi =
        buildRetrofit("https://openaccess-api.clevelandart.org/", client, json).create(ClevelandArtApi::class.java)

    @Provides @Singleton
    fun providePeerTubeApi(@ApiHttpClient client: OkHttpClient, json: Json): PeerTubeApi =
        buildRetrofit("https://sepiasearch.org/", client, json).create(PeerTubeApi::class.java)

    @Provides @Singleton
    fun provideDailymotionApi(@ApiHttpClient client: OkHttpClient, json: Json): DailymotionApi =
        buildRetrofit("https://api.dailymotion.com/", client, json).create(DailymotionApi::class.java)

    @Provides @Singleton
    fun provideBlueskyApi(@ApiHttpClient client: OkHttpClient, json: Json): BlueskyApi =
        buildRetrofit("https://public.api.bsky.app/", client, json).create(BlueskyApi::class.java)

    @Provides @Singleton
    fun provideMastodonApi(@ApiHttpClient client: OkHttpClient, json: Json): MastodonApi =
        buildRetrofit("https://mastodon.social/", client, json).create(MastodonApi::class.java)

    @Provides @Singleton
    fun provideLemmyApi(@ApiHttpClient client: OkHttpClient, json: Json): LemmyApi =
        buildRetrofit("https://lemmy.world/", client, json).create(LemmyApi::class.java)

    @Provides @Singleton
    fun provideUnsplashApi(@ApiHttpClient client: OkHttpClient, json: Json): UnsplashApi =
        buildRetrofit("https://api.unsplash.com/", client, json).create(UnsplashApi::class.java)

    @Provides @Singleton
    fun providePixabayApi(@ApiHttpClient client: OkHttpClient, json: Json): PixabayApi =
        buildRetrofit("https://pixabay.com/", client, json).create(PixabayApi::class.java)

    @Provides @Singleton
    fun provideGiphyApi(@ApiHttpClient client: OkHttpClient, json: Json): GiphyApi =
        buildRetrofit("https://api.giphy.com/", client, json).create(GiphyApi::class.java)

    @Provides @Singleton
    fun provideYouTubeApi(@ApiHttpClient client: OkHttpClient, json: Json): YouTubeApi =
        buildRetrofit("https://www.googleapis.com/", client, json).create(YouTubeApi::class.java)
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): WebClawDatabase =
        Room.databaseBuilder(
            context,
            WebClawDatabase::class.java,
            WebClawDatabase.DATABASE_NAME
        ).fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides fun provideSavedMediaDao(db: WebClawDatabase): SavedMediaDao = db.savedMediaDao()
    @Provides fun provideCollectionDao(db: WebClawDatabase): CollectionDao = db.collectionDao()
    @Provides fun provideHistoryDao(db: WebClawDatabase): HistoryDao = db.historyDao()
    @Provides fun provideDownloadDao(db: WebClawDatabase): DownloadDao = db.downloadDao()
}

@Module
@InstallIn(SingletonComponent::class)
object ProviderModule {

    @Provides
    @Singleton
    fun provideMediaProviders(
        wikimedia: WikimediaProvider,
        nasa: NasaProvider,
        archive: InternetArchiveProvider,
        openverse: OpenverseProvider,
        clevelandArt: ClevelandArtProvider,
        youtube: YouTubeProvider,
        dailymotion: DailymotionProvider,
        peerTube: PeerTubeProvider,
        bluesky: BlueskyProvider,
        mastodon: MastodonProvider,
        lemmy: LemmyProvider,
        unsplash: UnsplashProvider,
        pixabay: PixabayProvider,
        giphy: GiphyProvider
    ): List<MediaProvider> = listOf(
        wikimedia,
        nasa,
        archive,
        openverse,
        clevelandArt,
        youtube,
        dailymotion,
        peerTube,
        bluesky,
        mastodon,
        lemmy,
        unsplash,
        pixabay,
        giphy
    )
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds @Singleton
    abstract fun bindProviderRegistry(impl: DefaultProviderRegistry): ProviderRegistry

    @Binds @Singleton
    abstract fun bindMediaDiscoveryRepository(impl: MediaDiscoveryRepositoryImpl): MediaDiscoveryRepository

    @Binds @Singleton
    abstract fun bindLibraryRepository(impl: LibraryRepositoryImpl): LibraryRepository

    @Binds @Singleton
    abstract fun bindHistoryRepository(impl: HistoryRepositoryImpl): HistoryRepository

    @Binds @Singleton
    abstract fun bindDownloadRepository(impl: DownloadRepositoryImpl): DownloadRepository

    @Binds @Singleton
    abstract fun bindPreferencesRepository(impl: PreferencesRepositoryImpl): PreferencesRepository

    @Binds @Singleton
    abstract fun bindDownloadScheduler(impl: WorkManagerDownloadScheduler): DownloadScheduler
}
