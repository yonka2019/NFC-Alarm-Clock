package com.nfcalarmclock.wakey.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import android.text.format.DateFormat
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    now: ZonedDateTime,
    favorites: List<String>,
    onFavorite: (Int) -> Unit,
    onWakeAt: () -> Unit,
    onSleepNow: () -> Unit,
    onSettings: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(scheme.background, scheme.surface, scheme.background),
                )
            ),
    ) {
        StarField(Modifier.fillMaxSize())
        HomeContent(now, favorites, onFavorite, onWakeAt, onSleepNow, onSettings)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeContent(
    now: ZonedDateTime,
    favorites: List<String>,
    onFavorite: (Int) -> Unit,
    onWakeAt: () -> Unit,
    onSleepNow: () -> Unit,
    onSettings: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 20.dp),
    ) {
        val context = LocalContext.current
        val pattern = if (DateFormat.is24HourFormat(context)) "EEEE · HH:mm" else "EEEE · h:mm a"
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
        ) {
            Text("Wakey", style = MaterialTheme.typography.headlineSmall, color = scheme.onBackground)
            Text(
                now.format(DateTimeFormatter.ofPattern(pattern)),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(32.dp))

            ModeCard(
                icon = { drawSunrise(it) },
                title = "I want to wake up at…",
                subtitle = "Get the best bedtimes",
                onClick = onWakeAt,
            )
            Spacer(Modifier.height(16.dp))
            ModeCard(
                icon = { drawMoon(it) },
                title = "I want to sleep now",
                subtitle = "Get the best wake-up times",
                onClick = onSleepNow,
            )

            if (favorites.isNotEmpty()) {
                Spacer(Modifier.height(28.dp))
                Text(
                    "Saved",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    favorites.forEachIndexed { index, label ->
                        FavoriteBox(label = label, onClick = { onFavorite(index) })
                    }
                }
            }
        }

        // Declared last so it hit-tests ABOVE the scrolling Column. The Column
        // fills the Box, and once it became scrollable it owned pointer input
        // across the whole screen -- a gear declared before it is unreachable.
        IconButton(onClick = onSettings, modifier = Modifier.align(Alignment.TopEnd)) {
            Icon(
                Icons.Outlined.Settings,
                contentDescription = "Settings",
                tint = scheme.onSurfaceVariant,
            )
        }
    }
}

/** A saved search, small enough that several sit in one row. */
@Composable
private fun FavoriteBox(label: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = scheme.surfaceVariant,
            contentColor = scheme.onSurface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "★",
                modifier = Modifier.clearAndSetSemantics {},
                style = MaterialTheme.typography.labelLarge,
                color = scheme.primary,
            )
            Spacer(Modifier.size(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ModeCard(
    icon: DrawScope.(Color) -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    highlight: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlight) scheme.primary else scheme.surfaceVariant,
            contentColor = if (highlight) scheme.onPrimary else scheme.onSurface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (highlight) scheme.onPrimary else scheme.background),
                contentAlignment = Alignment.Center,
            ) {
                // Decorative: the title names the action. Canvas has no semantics.
                val tint = scheme.primary
                Canvas(Modifier.size(26.dp)) { icon(tint) }
            }
            Spacer(Modifier.size(16.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (highlight) scheme.onPrimary else scheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Half sun on the horizon, three rays. Fills the canvas square. */
private fun DrawScope.drawSunrise(color: Color) {
    val w = size.width
    val stroke = w * 0.09f
    val horizon = w * 0.72f
    val r = w * 0.26f
    val c = Offset(w / 2, horizon)
    drawArc(
        color = color,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(c.x - r, c.y - r),
        size = Size(r * 2, r * 2),
    )
    drawLine(color, Offset(w * 0.08f, horizon), Offset(w * 0.92f, horizon), stroke, StrokeCap.Round)
    // Rays at 90° and ±45°, starting a gap above the sun.
    val inner = r + w * 0.10f
    val outer = r + w * 0.24f
    for (deg in listOf(-135.0, -90.0, -45.0)) {
        val a = Math.toRadians(deg)
        val dx = kotlin.math.cos(a).toFloat()
        val dy = kotlin.math.sin(a).toFloat()
        drawLine(
            color,
            Offset(c.x + dx * inner, c.y + dy * inner),
            Offset(c.x + dx * outer, c.y + dy * outer),
            stroke,
            StrokeCap.Round,
        )
    }
}

/** Crescent: a disc minus an offset disc. Same visual weight as the sunrise. */
private fun DrawScope.drawMoon(color: Color) {
    val w = size.width
    val r = w * 0.40f
    val c = Offset(w / 2, w / 2)
    val disc = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r)) }
    val bite = Path().apply {
        addOval(androidx.compose.ui.geometry.Rect(Offset(c.x + r * 0.55f, c.y - r * 0.35f), r * 0.92f))
    }
    val crescent = Path().apply { op(disc, bite, PathOperation.Difference) }
    drawPath(crescent, color)
}
