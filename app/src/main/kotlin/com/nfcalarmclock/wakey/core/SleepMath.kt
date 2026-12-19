package com.nfcalarmclock.wakey.core

import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime

enum class Quality { IDEAL, OK, MINIMUM }

data class SleepOption(
    val at: ZonedDateTime,
    val cycles: Int,
    val sleepDuration: Duration,
    val quality: Quality,
    val isPast: Boolean,
    val isBest: Boolean,
    /** The user's own sleep length. `cycles` is 0 unless it equals a cycle row. */
    val isFavorite: Boolean = false,
)

/**
 * All of Wakey's arithmetic. Pure: no Android, no clock reads, no I/O.
 * `now` is always passed in so every case is testable.
 */
object SleepMath {

    val CYCLE_COUNTS = listOf(6, 5, 4, 3)

    const val DEFAULT_CYCLE_MINUTES = 90
    const val DEFAULT_LATENCY_MINUTES = 14
    const val MIN_CYCLE_MINUTES = 60
    const val MAX_CYCLE_MINUTES = 120
    const val MIN_LATENCY_MINUTES = 0
    const val MAX_LATENCY_MINUTES = 45
    const val DEFAULT_SLEEP_MINUTES = 480
    const val MIN_SLEEP_MINUTES = 180
    const val MAX_SLEEP_MINUTES = 840

    fun qualityFor(cycles: Int): Quality = when {
        cycles >= 5 -> Quality.IDEAL
        cycles == 4 -> Quality.OK
        else -> Quality.MINIMUM
    }

    /**
     * The next time the wall clock reads [time], strictly after [from].
     * `plusDays` is date-based, so the wall-clock hour survives a DST shift.
     */
    fun nextOccurrence(time: LocalTime, from: ZonedDateTime): ZonedDateTime {
        val today = from.with(time)
        return if (today.isAfter(from)) today else today.plusDays(1)
    }

    /**
     * Bedtimes landing [CYCLE_COUNTS] whole cycles before [wakeTime].
     * Minute arithmetic on ZonedDateTime is instant-based, so real elapsed
     * sleep stays exact across a DST boundary even as the wall clock shifts.
     */
    fun bedtimesFor(
        wakeTime: LocalTime,
        now: ZonedDateTime,
        cycleMinutes: Int = DEFAULT_CYCLE_MINUTES,
        latencyMinutes: Int = DEFAULT_LATENCY_MINUTES,
        sleepMinutes: Int? = null,
    ): List<SleepOption> {
        val target = nextOccurrence(wakeTime, now)
        val times = CYCLE_COUNTS.map { cycles ->
            cycles to target.minusMinutes(cycles.toLong() * cycleMinutes + latencyMinutes)
        }
        val bestCycles = times.firstOrNull { (_, at) -> !at.isBefore(now) }?.first
        val rows = times.map { (cycles, at) ->
            SleepOption(
                at = at,
                cycles = cycles,
                sleepDuration = Duration.ofMinutes(cycles.toLong() * cycleMinutes),
                quality = qualityFor(cycles),
                isPast = at.isBefore(now),
                isBest = cycles == bestCycles,
            )
        }
        if (sleepMinutes == null) return rows
        val at = target.minusMinutes(sleepMinutes.toLong() + latencyMinutes)
        return withFavorite(rows, sleepMinutes, cycleMinutes, at, isPast = at.isBefore(now))
    }

    /** Wake times for falling asleep starting [now]. Every row is in the future. */
    fun wakeTimesFor(
        now: ZonedDateTime,
        cycleMinutes: Int = DEFAULT_CYCLE_MINUTES,
        latencyMinutes: Int = DEFAULT_LATENCY_MINUTES,
        sleepMinutes: Int? = null,
    ): List<SleepOption> {
        val asleepAt = asleepBy(now, latencyMinutes)
        val best = CYCLE_COUNTS.first()
        val rows = CYCLE_COUNTS.map { cycles ->
            SleepOption(
                at = asleepAt.plusMinutes(cycles.toLong() * cycleMinutes),
                cycles = cycles,
                sleepDuration = Duration.ofMinutes(cycles.toLong() * cycleMinutes),
                quality = qualityFor(cycles),
                isPast = false,
                isBest = cycles == best,
            )
        }
        if (sleepMinutes == null) return rows
        val at = asleepAt.plusMinutes(sleepMinutes.toLong())
        return withFavorite(rows, sleepMinutes, cycleMinutes, at, isPast = false)
    }

    /**
     * Adds the user's own sleep length, kept in the same longest-first order as
     * the cycle rows. When it matches a cycle row exactly, that row is marked instead.
     */
    private fun withFavorite(
        rows: List<SleepOption>,
        sleepMinutes: Int,
        cycleMinutes: Int,
        at: ZonedDateTime,
        isPast: Boolean,
    ): List<SleepOption> {
        val duration = Duration.ofMinutes(sleepMinutes.toLong())
        if (rows.any { it.sleepDuration == duration }) {
            return rows.map { if (it.sleepDuration == duration) it.copy(isFavorite = true) else it }
        }
        val favorite = SleepOption(
            at = at,
            cycles = 0,
            sleepDuration = duration,
            quality = qualityFor(sleepMinutes / cycleMinutes),
            isPast = isPast,
            isBest = false,
            isFavorite = true,
        )
        return (rows + favorite).sortedByDescending { it.sleepDuration }
    }

    /** When someone lying down at [now] is actually asleep. For the results header. */
    fun asleepBy(now: ZonedDateTime, latencyMinutes: Int = DEFAULT_LATENCY_MINUTES): ZonedDateTime =
        now.plusMinutes(latencyMinutes.toLong())
}
