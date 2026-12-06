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
import com.hardysaint.webclaw.data.network.ProviderApiCredentials
import com.hardysaint.webclaw.data.network.UserAgentInterceptor
import com.hardysaint.webclaw.data.network.api.GiphyApi
import com.hardysaint.webclaw.data.network.api.InternetArchiveApi
import com.hardysaint.webclaw.data.network.api.NasaApi
import com.hardysaint.webclaw.data.network.api.OpenverseApi
import com.hardysaint.webclaw.data.network.api.PixabayApi
import com.hardysaint.webclaw.data.network.api.UnsplashApi
import com.hardysaint.webclaw.data.network.api.WikimediaApi
import com.hardysaint.webclaw.data.network.api.YouTubeApi
import com.hardysaint.webclaw.data.provider.DefaultProviderRegistry
import com.hardysaint.webclaw.data.provider.GiphyProvider
import com.hardysaint.webclaw.data.provider.InternetArchiveProvider
import com.hardysaint.webclaw.data.provider.NasaProvider
import com.hardysaint.webclaw.data.provider.OpenverseProvider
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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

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

    @Provides
    @Singleton
    fun provideOkHttpClient(@ApplicationContext context: Context): OkHttpClient {
        val cache = Cache(File(context.cacheDir, "http_cache"), 25L * 1024L * 1024L)
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
            redactHeader("Authorization")
        }
        return OkHttpClient.Builder()
            .cache(cache)
            .addInterceptor(UserAgentInterceptor())
            .addInterceptor(logging)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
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

    private fun buildRetrofit(baseUrl: String, client: OkHttpClient, json: Json): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json; charset=UTF-8".toMediaType()))
            .build()

    @Provides @Singleton
    fun provideWikimediaApi(client: OkHttpClient, json: Json): WikimediaApi =
        buildRetrofit("https://commons.wikimedia.org/", client, json).create(WikimediaApi::class.java)

    @Provides @Singleton
    fun provideNasaApi(client: OkHttpClient, json: Json): NasaApi =
        buildRetrofit("https://images-api.nasa.gov/", client, json).create(NasaApi::class.java)

    @Provides @Singleton
    fun provideInternetArchiveApi(client: OkHttpClient, json: Json): InternetArchiveApi =
        buildRetrofit("https://archive.org/", client, json).create(InternetArchiveApi::class.java)

    @Provides @Singleton
    fun provideOpenverseApi(client: OkHttpClient, json: Json): OpenverseApi =
        buildRetrofit("https://api.openverse.org/", client, json).create(OpenverseApi::class.java)

    @Provides @Singleton
    fun provideUnsplashApi(client: OkHttpClient, json: Json): UnsplashApi =
        buildRetrofit("https://api.unsplash.com/", client, json).create(UnsplashApi::class.java)

    @Provides @Singleton
    fun providePixabayApi(client: OkHttpClient, json: Json): PixabayApi =
        buildRetrofit("https://pixabay.com/", client, json).create(PixabayApi::class.java)

    @Provides @Singleton
    fun provideGiphyApi(client: OkHttpClient, json: Json): GiphyApi =
        buildRetrofit("https://api.giphy.com/", client, json).create(GiphyApi::class.java)

    @Provides @Singleton
    fun provideYouTubeApi(client: OkHttpClient, json: Json): YouTubeApi =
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
        unsplash: UnsplashProvider,
        pixabay: PixabayProvider,
        giphy: GiphyProvider,
        youtube: YouTubeProvider
    ): List<MediaProvider> = listOf(
        wikimedia,
        nasa,
        archive,
        openverse,
        unsplash,
        pixabay,
        giphy,
        youtube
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
