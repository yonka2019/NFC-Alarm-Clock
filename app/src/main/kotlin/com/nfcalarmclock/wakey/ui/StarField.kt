package com.nfcalarmclock.wakey.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.nfcalarmclock.wakey.ui.theme.LocalReducedMotion
import com.nfcalarmclock.wakey.ui.theme.NightText
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * One loop drives both twinkle and drift. Twinkle counts and drift laps are
 * whole numbers per loop, so the wrap at the end is seamless.
 */
private const val LOOP_MS = 1_200_000 // 20 min

private const val TAU = 2f * PI.toFloat()

private class Star(
    val x: Float,        // 0..1 of width at t = 0
    val y: Float,        // 0..1 of height
    val radiusDp: Float,
    val baseAlpha: Float,
    val twinkles: Int,   // per loop → period ≈ 4.3s – 10s
    val laps: Int,       // screen widths drifted per loop → ≈6.7 or 4 min per crossing
    val phase: Float,
)

/** Fixed seed: the same sky every launch, no jumping between visits. */
private val Sky: List<Star> = Random(2026).let { r ->
    List(38) {
        // Squared y thins the sky toward the bottom, where the cards sit.
        val y = r.nextFloat().let { it * it }
        val radius = 0.5f + r.nextFloat() * 0.9f
        Star(
            x = r.nextFloat(),
            y = y,
            radiusDp = radius,
            baseAlpha = 0.18f + r.nextFloat() * 0.32f,
            twinkles = (6 + r.nextInt(8)) * 20,
            // Bigger stars read as nearer, so they drift faster.
            laps = if (radius > 1.0f) 5 else 3,
            phase = r.nextFloat() * TAU,
        )
    }
}

/**
 * Decorative sky: stars twinkle and drift slowly left to right. Draw-phase
 * only — the clock is read inside the Canvas lambda, so no recomposition.
 * Reduced motion → static stars, no transition created.
 */
@Composable
fun StarField(modifier: Modifier = Modifier) {
    val reduced = LocalReducedMotion.current
    val clock: State<Float>? = if (reduced) {
        null
    } else {
        rememberInfiniteTransition(label = "stars").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(LOOP_MS, easing = LinearEasing), RepeatMode.Restart),
            label = "starClock",
        )
    }

    Canvas(modifier) {
        val t = clock?.value ?: 0f
        // Stars travel a margin past each edge, so they never pop in on screen.
        val margin = 8.dp.toPx()
        val span = size.width + 2 * margin
        for (s in Sky) {
            val wave = if (clock == null) 0.5f else 0.5f + 0.5f * sin(TAU * s.twinkles * t + s.phase)
            // Never fully out: dims to 30% of base, then back.
            val alpha = s.baseAlpha * (0.3f + 0.7f * wave)
            val x = (s.x + s.laps * t) % 1f
            val center = Offset(x * span - margin, s.y * size.height)
            val r = s.radiusDp.dp.toPx()
            drawCircle(NightText.copy(alpha = alpha * 0.12f), radius = r * 3.2f, center = center)
            drawCircle(NightText.copy(alpha = alpha), radius = r, center = center)
        }
    }
}
