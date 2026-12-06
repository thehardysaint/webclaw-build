package com.hardysaint.webclaw

import android.app.Application
import android.os.Build
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.memory.MemoryCache
import coil3.network.ConnectivityChecker
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.request.maxBitmapSize
import coil3.serviceLoaderEnabled
import coil3.size.Precision
import coil3.size.Size
import coil3.svg.SvgDecoder
import coil3.util.DebugLogger
import coil3.util.Logger
import coil3.video.VideoFrameDecoder
import com.hardysaint.webclaw.data.datastore.CredentialsRepository
import com.hardysaint.webclaw.di.MediaHttpClient
import com.hardysaint.webclaw.download.DownloadNotificationHelper
import dagger.hilt.android.HiltAndroidApp
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import java.io.File
import javax.inject.Inject

@HiltAndroidApp
class WebClawApplication : Application(), SingletonImageLoader.Factory, Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject @MediaHttpClient lateinit var mediaOkHttpClient: OkHttpClient
    @Inject lateinit var notificationHelper: DownloadNotificationHelper
    @Inject lateinit var credentialsRepository: CredentialsRepository

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        notificationHelper.ensureChannel()
        // Touch credentialsRepository so optional local API keys / accounts start syncing eagerly on IO.
        credentialsRepository.effectiveCredentials
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val imageCacheDir = File(cacheDir, "coil_image_cache")
        return ImageLoader.Builder(context)
            .crossfade(140)
            // Keep memory usage low and scrolling smooth by using GPU hardware bitmaps,
            // RGB_565 when alpha is absent, INEXACT sizing (no upscaling), and a 2560px safety cap.
            .allowHardware(true)
            .precision(Precision.INEXACT)
            .maxBitmapSize(Size(2560, 2560))
            // Register fetchers and decoders explicitly so Coil never falls back to an
            // unconfigured default OkHttp fetcher missing our User-Agent / Accept / HTTPS rules.
            .serviceLoaderEnabled(false)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, percent = 0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(imageCacheDir.toOkioPath())
                    .maxSizeBytes(200L * 1024L * 1024L)
                    .build()
            }
            .components {
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { mediaOkHttpClient },
                        connectivityChecker = { _ -> ConnectivityChecker.ONLINE }
                    )
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(AnimatedImageDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
                add(SvgDecoder.Factory())
                add(VideoFrameDecoder.Factory())
            }
            .apply {
                if (BuildConfig.DEBUG) {
                    logger(DebugLogger(Logger.Level.Warn))
                }
            }
            .build()
    }
}
