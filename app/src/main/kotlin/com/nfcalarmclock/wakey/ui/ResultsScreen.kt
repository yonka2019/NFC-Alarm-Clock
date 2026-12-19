package com.nfcalarmclock.wakey.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import android.text.format.DateFormat
import com.nfcalarmclock.wakey.core.Quality
import com.nfcalarmclock.wakey.core.SleepMath
import com.nfcalarmclock.wakey.core.SleepOption
import com.nfcalarmclock.wakey.core.WakeySettings
import com.nfcalarmclock.wakey.ui.theme.QualityIdeal
import com.nfcalarmclock.wakey.ui.theme.QualityMinimum
import com.nfcalarmclock.wakey.ui.theme.QualityOk
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@Composable
fun ResultsScreen(
    mode: Mode,
    wakeTime: LocalTime?,
    now: ZonedDateTime,
    settings: WakeySettings,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    /** Adds a one-time NFC Alarm Clock alarm. Replaces Wakey's system Clock hand-off. */
    onSetAlarm: (ZonedDateTime, String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
    val fmt = remember(pattern) { DateTimeFormatter.ofPattern(pattern) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun setAlarm(at: ZonedDateTime, label: String) {
        onSetAlarm(at, label)
        scope.launch { snackbar.showSnackbar("Alarm set for ${at.format(fmt)}.") }
    }

    val target = wakeTime ?: LocalTime.of(7, 0)

    val options = remember(mode, target, now, settings) {
        when (mode) {
            Mode.WAKE_AT -> SleepMath.bedtimesFor(
                target,
                now,
                settings.cycleMinutes,
                settings.latencyMinutes,
                settings.sleepMinutes,
            )

            Mode.SLEEP_NOW -> SleepMath.wakeTimesFor(
                now,
                settings.cycleMinutes,
                settings.latencyMinutes,
                settings.sleepMinutes,
            )
        }
    }

    val title = when (mode) {
        Mode.WAKE_AT -> "Go to bed at"
        Mode.SLEEP_NOW -> "Wake up at"
    }
    val subtitle = when (mode) {
        Mode.WAKE_AT ->
            if (options.all { it.isPast }) {
                "Not enough time left before ${target.format(fmt)}."
            } else {
                "To wake at ${target.format(fmt)}"
            }

        Mode.SLEEP_NOW ->
            "Asleep by ${SleepMath.asleepBy(now, settings.latencyMinutes).format(fmt)}"
    }

    Scaffold(
        containerColor = scheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { inner ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(inner)
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onBackground,
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
                // Only a wake-at search is worth saving. "Sleep now" is already one
                // tap from Home, so starring it would pin a duplicate of that card.
                if (mode == Mode.WAKE_AT) {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            if (isFavorite) Icons.Filled.Star else Icons.Outlined.Star,
                            contentDescription = if (isFavorite) {
                                "Remove from Home"
                            } else {
                                "Save to Home"
                            },
                            tint = if (isFavorite) scheme.primary else scheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // The rows below set a bedtime reminder. This sets the alarm that
            // actually wakes you -- otherwise you leave with a reminder to go to
            // bed and nothing to get up to.
            if (mode == Mode.WAKE_AT) {
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        setAlarm(SleepMath.nextOccurrence(target, now), "Wakey \u00b7 wake up")
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Set alarm for ${target.format(fmt)}")
                }
            }

            Spacer(Modifier.height(20.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(options, key = { it.cycles }) { option ->
                    OptionRow(
                        option = option,
                        timeText = option.at.format(fmt),
                        onClick = {
                            val label = when (mode) {
                                Mode.WAKE_AT -> "Wakey · bedtime"
                                Mode.SLEEP_NOW ->
                                    if (option.cycles == 0) {
                                        "Wakey · ${durationText(option)}"
                                    } else {
                                        "Wakey · ${option.cycles} cycles"
                                    }
                            }
                            setAlarm(option.at, label)
                        },
                    )
                }
            }

            TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun OptionRow(
    option: SleepOption,
    timeText: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dot = when (option.quality) {
        Quality.IDEAL -> QualityIdeal
        Quality.OK -> QualityOk
        Quality.MINIMUM -> QualityMinimum
    }
    val durationText = durationText(option)
    val tierText = when (option.quality) {
        Quality.IDEAL -> "Ideal"
        Quality.OK -> "OK"
        Quality.MINIMUM -> "Short"
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = when {
                // Faint amber wash, composited so the card stays opaque.
                option.isFavorite -> scheme.primary.copy(alpha = 0.10f).compositeOver(scheme.surface)
                option.isBest -> scheme.surfaceVariant
                else -> scheme.surface
            },
            contentColor = scheme.onSurface,
        ),
        border = if (option.isFavorite) BorderStroke(1.5.dp, scheme.primary) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dot)
                    .alpha(if (option.isPast) 0.42f else 1f),
            )
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    timeText,
                    style = MaterialTheme.typography.displayMedium,
                    modifier = Modifier.alpha(if (option.isPast) 0.42f else 1f),
                )
                Text(
                    when {
                        option.cycles == 0 -> "$durationText · $tierText · Your sleep time"
                        option.isFavorite -> "${option.cycles} cycles · $durationText · $tierText · Yours"
                        else -> "${option.cycles} cycles · $durationText · $tierText"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant,
                )
            }
            if (option.isBest) {
                Text(
                    "BEST",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.primary,
                )
            } else if (option.isPast) {
                Text(
                    "PASSED",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            if (option.isFavorite) {
                // Decorative: the label line already says "Your sleep time" / "Yours".
                Icon(
                    Icons.Filled.Star,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(20.dp)
                        .alpha(if (option.isPast) 0.42f else 1f),
                )
            }
        }
    }
}

/** Duration.toMinutesPart() is API 31; minSdk is 26, so split by hand. */
private fun durationText(option: SleepOption): String {
    val totalMinutes = option.sleepDuration.toMinutes()
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (minutes == 0L) "${hours}h" else "${hours}h ${minutes}m"
}
