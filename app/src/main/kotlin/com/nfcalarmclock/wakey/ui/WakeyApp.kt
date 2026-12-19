package com.nfcalarmclock.wakey.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.nfcalarmclock.wakey.core.SettingsStore
import com.nfcalarmclock.wakey.core.WakeySettings
import com.nfcalarmclock.wakey.ui.theme.LocalReducedMotion
import com.nfcalarmclock.wakey.ui.theme.WakeyTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.text.format.DateFormat
import androidx.compose.ui.platform.LocalContext
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

enum class Mode { WAKE_AT, SLEEP_NOW }

sealed interface Screen {
    data object Home : Screen
    data class Picker(val initial: LocalTime) : Screen
    data class Results(val mode: Mode, val wakeTime: LocalTime?) : Screen
    data object Settings : Screen
}

/** Survives configuration changes. Every case stores only Bundle-safe primitives. */
private val ScreenSaver: Saver<Screen, Any> = listSaver(
    save = { screen ->
        when (screen) {
            Screen.Home -> listOf("home")
            Screen.Settings -> listOf("settings")
            is Screen.Picker -> listOf("picker", screen.initial.toSecondOfDay())
            is Screen.Results -> listOf(
                "results",
                screen.mode.name,
                screen.wakeTime?.toSecondOfDay(),
            )
        }
    },
    restore = { saved ->
        when (saved[0] as String) {
            "settings" -> Screen.Settings
            "picker" -> Screen.Picker(LocalTime.ofSecondOfDay((saved[1] as Int).toLong()))
            "results" -> Screen.Results(
                mode = Mode.valueOf(saved[1] as String),
                wakeTime = (saved[2] as Int?)?.let { LocalTime.ofSecondOfDay(it.toLong()) },
            )
            else -> Screen.Home
        }
    },
)

@Composable
fun WakeyApp(store: SettingsStore, onSetAlarm: (ZonedDateTime, String) -> Unit) {
    val settings by store.settings.collectAsStateWithLifecycle(initialValue = WakeySettings.DEFAULT)
    val scope = rememberCoroutineScope()
    val is24h = DateFormat.is24HourFormat(LocalContext.current)

    WakeyTheme {
        var screen: Screen by rememberSaveable(stateSaver = ScreenSaver) {
            mutableStateOf(Screen.Home)
        }

        BackHandler(enabled = screen != Screen.Home) { screen = Screen.Home }

        // One clock for the whole app; ticks on the minute boundary only.
        var now by remember { mutableStateOf(ZonedDateTime.now()) }
        // delay() runs on the uptime clock, which stops in deep sleep. Tying the
        // loop to RESUMED restarts it (and re-reads the wall clock) on every
        // resume, so `now` can never be stale while the user is looking at it.
        val lifecycleOwner = LocalLifecycleOwner.current
        LaunchedEffect(lifecycleOwner) {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    now = ZonedDateTime.now()
                    delay(1_000L * (60 - now.second))
                }
            }
        }

        // Only a wake-at search is savable, so a favorite is just a time.
        val labelFmt = remember(is24h) {
            DateTimeFormatter.ofPattern(if (is24h) "HH:mm" else "h:mm a")
        }
        val favoriteLabels = settings.favorites.map { it.format(labelFmt) }

        val reduced = LocalReducedMotion.current
        Surface(color = MaterialTheme.colorScheme.background) {
            AnimatedContent(
                targetState = screen,
                transitionSpec = {
                    if (reduced) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        fadeIn(tween(220)) togetherWith fadeOut(tween(160))
                    }
                },
                label = "screen",
                modifier = Modifier,
            ) { current ->
                when (current) {
                    Screen.Home -> HomeScreen(
                        now = now,
                        favorites = favoriteLabels,
                        onFavorite = { index ->
                            settings.favorites.getOrNull(index)?.let {
                                screen = Screen.Results(Mode.WAKE_AT, it)
                            }
                        },
                        onWakeAt = { screen = Screen.Picker(LocalTime.of(7, 0)) },
                        onSleepNow = { screen = Screen.Results(Mode.SLEEP_NOW, null) },
                        onSettings = { screen = Screen.Settings },
                    )

                    is Screen.Picker -> TimePickerScreen(
                        initial = current.initial,
                        onBack = { screen = Screen.Home },
                        onConfirm = { picked -> screen = Screen.Results(Mode.WAKE_AT, picked) },
                    )

                    is Screen.Results -> ResultsScreen(
                        mode = current.mode,
                        wakeTime = current.wakeTime,
                        now = now,
                        settings = settings,
                        isFavorite = current.wakeTime != null &&
                            current.wakeTime in settings.favorites,
                        onToggleFavorite = {
                            current.wakeTime?.let { t -> scope.launch { store.toggleFavorite(t) } }
                        },
                        onSetAlarm = onSetAlarm,
                        onBack = { screen = Screen.Home },
                    )

                    Screen.Settings -> SettingsScreen(
                        settings = settings,
                        onCycleChange = { scope.launch { store.setCycleMinutes(it) } },
                        onLatencyChange = { scope.launch { store.setLatencyMinutes(it) } },
                        onSleepChange = { scope.launch { store.setSleepMinutes(it) } },
                        onBack = { screen = Screen.Home },
                    )
                }
            }
        }
    }
}
