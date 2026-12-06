package com.hardysaint.webclaw.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.hardysaint.webclaw.di.StreamHttpClient
import com.hardysaint.webclaw.domain.model.PlaybackQuality
import okhttp3.Call
import okhttp3.OkHttpClient
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExoPlayerFactory @Inject constructor(
    @StreamHttpClient private val okHttpClient: OkHttpClient
) {
    @OptIn(UnstableApi::class)
    fun create(
        context: Context,
        muted: Boolean = false,
        quality: PlaybackQuality = PlaybackQuality.AUTO
    ): ExoPlayer {
        val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient as Call.Factory)
        val mediaSourceFactory = DefaultMediaSourceFactory(context)
            .setDataSourceFactory(dataSourceFactory)

        val (minBufferMs, maxBufferMs, startBufferMs) = when (quality) {
            PlaybackQuality.DATA_SAVER -> Triple(4_000, 14_000, 1_200)
            PlaybackQuality.AUTO -> Triple(8_000, 30_000, 1_500)
            PlaybackQuality.HIGH -> Triple(12_000, 45_000, 2_000)
        }

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ minBufferMs,
                /* maxBufferMs = */ maxBufferMs,
                /* bufferForPlaybackMs = */ startBufferMs,
                /* bufferForPlaybackAfterRebufferMs = */ 3_000
            )
            .build()

        val trackSelector = DefaultTrackSelector(context).apply {
            parameters = when (quality) {
                PlaybackQuality.DATA_SAVER -> buildUponParameters()
                    .setMaxVideoSize(854, 480)
                    .setMaxVideoBitrate(1_200_000)
                    .build()
                PlaybackQuality.AUTO -> buildUponParameters()
                    .setMaxVideoSize(1920, 1080)
                    .build()
                PlaybackQuality.HIGH -> buildUponParameters()
                    .clearVideoSizeConstraints()
                    .clearViewportSizeConstraints()
                    .build()
            }
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        return ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                volume = if (muted) 0f else 1f
            }
    }
}
