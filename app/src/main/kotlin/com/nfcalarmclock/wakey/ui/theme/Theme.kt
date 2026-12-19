package com.nfcalarmclock.wakey.ui.theme

import android.app.Activity
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** True when the user has turned system animations off. Never ignored. */
val LocalReducedMotion = staticCompositionLocalOf { false }

/**
 * Tracks the system animation scales live. Registering an observer rather than
 * reading once means toggling "Remove animations" while Wakey is open takes
 * effect immediately, not at next launch.
 */
@Composable
private fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    fun read(): Boolean {
        val animator = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        val transition = Settings.Global.getFloat(resolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f)
        return animator == 0f || transition == 0f
    }

    var reduced by remember(resolver) { mutableStateOf(read()) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduced = read()
            }
        }
        resolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer,
        )
        resolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.TRANSITION_ANIMATION_SCALE), false, observer,
        )
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return reduced
}

private val WakeyColors = darkColorScheme(
    primary = Sunrise,
    onPrimary = OnSunrise,
    secondary = NightIndigo,
    onSecondary = NightBase,
    background = NightBase,
    onBackground = NightText,
    surface = NightSurface,
    onSurface = NightText,
    surfaceVariant = NightSurfaceHigh,
    onSurfaceVariant = NightTextMuted,
    outline = NightOutline,
    outlineVariant = NightOutline,
    tertiary = NightIndigo,
    onTertiary = NightBase,
    tertiaryContainer = NightSurfaceHigh,
    onTertiaryContainer = NightText,
    secondaryContainer = NightSurfaceHigh,
    onSecondaryContainer = NightText,
    inverseSurface = NightText,
    inverseOnSurface = NightBase,
)

/**
 * Wakey has exactly one theme. There is no light scheme and no theme setting:
 * the app exists to be opened in a dark room. The system bars are forced to
 * light icons because the ground is always dark.
 */
@Composable
fun WakeyTheme(content: @Composable () -> Unit) {
    val reducedMotion = rememberReducedMotion()

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            // Hosted in NFC Alarm Clock's Fragment: never assume the cast.
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }

    CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
        MaterialTheme(
            colorScheme = WakeyColors,
            typography = WakeyTypography,
            content = content,
        )
    }
}
