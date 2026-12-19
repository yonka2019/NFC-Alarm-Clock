package com.nfcalarmclock.wakey.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nfcalarmclock.wakey.core.SleepMath
import com.nfcalarmclock.wakey.core.WakeySettings
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: WakeySettings,
    onCycleChange: (Int) -> Unit,
    onLatencyChange: (Int) -> Unit,
    onSleepChange: (Int) -> Unit,
    onBack: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        Text("Settings", style = MaterialTheme.typography.headlineSmall, color = scheme.onBackground)
        Spacer(Modifier.height(24.dp))

        SliderRow(
            title = "Sleep cycle",
            value = settings.cycleMinutes,
            unit = "min",
            hint = "Median is ~96 min; 90 is a safe default.",
            range = SleepMath.MIN_CYCLE_MINUTES..SleepMath.MAX_CYCLE_MINUTES,
            step = 5,
            onChange = onCycleChange,
        )

        Spacer(Modifier.height(24.dp))

        SliderRow(
            title = "Time to fall asleep",
            value = settings.latencyMinutes,
            unit = "min",
            hint = "Added before the first cycle starts.",
            range = SleepMath.MIN_LATENCY_MINUTES..SleepMath.MAX_LATENCY_MINUTES,
            step = 1,
            onChange = onLatencyChange,
        )

        Spacer(Modifier.height(24.dp))

        SleepTimeRow(minutes = settings.sleepMinutes, onChange = onSleepChange)

        Spacer(Modifier.height(24.dp))
        val uriHandler = LocalUriHandler.current
        TextButton(
            onClick = {
                runCatching {
                    uriHandler.openUri(
                        "https://www.sleephealthfoundation.org.au/news-and-articles/the-sleep-calculator-is-just-scientific-hype",
                    )
                }
            },
        ) {
            Text("Why 90 minutes?")
        }

        Spacer(Modifier.height(32.dp))
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SliderRow(
    title: String,
    value: Int,
    unit: String,
    hint: String,
    range: IntRange,
    step: Int,
    onChange: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val steps = ((range.last - range.first) / step) - 1

    // Drag locally, commit once on release. Writing per pixel would round-trip
    // every frame through DataStore and leave the thumb lagging the finger.
    var dragged by remember(value) { mutableFloatStateOf(value.toFloat()) }
    fun snap(raw: Float): Int = ((raw / step).roundToInt() * step).coerceIn(range.first, range.last)
    val valueText = "${snap(dragged)} $unit"

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = scheme.onBackground)
        Text(valueText, style = MaterialTheme.typography.labelLarge, color = scheme.primary)
    }
    Slider(
        value = dragged,
        onValueChange = { dragged = it },
        // Material3 fires this synchronously after onValueChange, before any
        // recomposition, so read `dragged` live here. Capturing a composed-time
        // value commits one interaction behind.
        onValueChangeFinished = { onChange(snap(dragged)) },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        steps = steps.coerceAtLeast(0),
        modifier = Modifier.semantics {
            contentDescription = title
            stateDescription = valueText
        },
    )
    Text(hint, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
}

private fun formatSleep(minutes: Int): String = "%dh %02dm".format(minutes / 60, minutes % 60)

@Composable
private fun SleepTimeRow(minutes: Int, onChange: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var editing by remember { mutableStateOf(false) }
    val title = "Favorite sleep time"

    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Change") { editing = true },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = scheme.onBackground)
            Text(
                "${formatSleep(minutes)} ›",
                style = MaterialTheme.typography.labelLarge,
                color = scheme.primary,
            )
        }
        Text(
            "Shown starred in results.",
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
        )
    }

    if (editing) {
        SleepTimeDialog(
            title = title,
            initial = minutes,
            onDismiss = { editing = false },
            onConfirm = {
                editing = false
                onChange(it)
            },
        )
    }
}

@Composable
private fun SleepTimeDialog(
    title: String,
    initial: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var hours by remember { mutableStateOf((initial / 60).toString()) }
    var mins by remember { mutableStateOf("%02d".format(initial % 60)) }
    val h = hours.toIntOrNull()
    val m = mins.toIntOrNull()?.takeIf { it in 0..59 }
    val total = if (h != null && m != null) h * 60 + m else null
    val valid = total != null && total in SleepMath.MIN_SLEEP_MINUTES..SleepMath.MAX_SLEEP_MINUTES
    val numberKeys = KeyboardOptions(keyboardType = KeyboardType.Number)
    fun digits(raw: String) = raw.filter { it.isDigit() }.take(2)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = hours,
                        onValueChange = { hours = digits(it) },
                        label = { Text("Hours") },
                        singleLine = true,
                        isError = !valid,
                        keyboardOptions = numberKeys,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(12.dp))
                    OutlinedTextField(
                        value = mins,
                        onValueChange = { mins = digits(it) },
                        label = { Text("Minutes") },
                        singleLine = true,
                        isError = !valid,
                        keyboardOptions = numberKeys,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                // Range shown always, not only on error, so the limit is never colour-only.
                Text(
                    "${SleepMath.MIN_SLEEP_MINUTES / 60}h to ${SleepMath.MAX_SLEEP_MINUTES / 60}h.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (valid) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { total?.let(onConfirm) }, enabled = valid) { Text("OK") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
