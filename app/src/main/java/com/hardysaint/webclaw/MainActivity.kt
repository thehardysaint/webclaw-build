package com.hardysaint.webclaw

import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hardysaint.webclaw.domain.model.AppPreferences
import com.hardysaint.webclaw.domain.model.ThemeMode
import com.hardysaint.webclaw.domain.repository.PreferencesRepository
import com.hardysaint.webclaw.navigation.WebClawAppScaffold
import com.hardysaint.webclaw.ui.theme.WebClawTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

val LocalInPictureInPicture = compositionLocalOf { false }

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var preferencesRepository: PreferencesRepository

    private val isInPipState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            val prefs by preferencesRepository.preferences.collectAsStateWithLifecycle(
                initialValue = AppPreferences()
            )
            val isDark = when (prefs.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            DisposableEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
                onDispose {}
            }

            CompositionLocalProvider(LocalInPictureInPicture provides isInPipState.value) {
                WebClawTheme(
                    themeMode = prefs.themeMode,
                    reduceMotion = prefs.reduceMotion
                ) {
                    WebClawAppScaffold()
                }
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipState.value = isInPictureInPictureMode
    }
}

fun Context.supportsPictureInPicture(): Boolean =
    packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

fun Context.enterPictureInPictureSafe(aspectWidth: Int = 16, aspectHeight: Int = 9): Boolean {
    if (!supportsPictureInPicture()) return false
    val activity = findComponentActivity() ?: return false
    val safeW = aspectWidth.coerceAtLeast(1)
    val safeH = aspectHeight.coerceAtLeast(1)
    // Android enforces PiP aspect ratio within [1/2.39, 2.39].
    val ratio = (safeW.toFloat() / safeH.toFloat()).coerceIn(0.45f, 2.35f)
    val rational = Rational((ratio * 1000).toInt(), 1000)
    return runCatching {
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(rational)
            .build()
        activity.enterPictureInPictureMode(params)
    }.getOrDefault(false)
}

private tailrec fun Context.findComponentActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findComponentActivity()
    else -> null
}
