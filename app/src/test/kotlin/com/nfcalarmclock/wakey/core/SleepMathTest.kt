package com.nfcalarmclock.wakey.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

// A zone whose DST rule has been legislatively fixed since 2007, so the
// spring-forward test cannot break on a tzdata update.
private val ZONE: ZoneId = ZoneId.of("America/New_York")

private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int): ZonedDateTime =
    ZonedDateTime.of(LocalDateTime.of(y, mo, d, h, mi), ZONE)

private fun SleepOption.hhmm(): String = "%02d:%02d".format(at.hour, at.minute)

class SleepMathTest {

    // 1. Cycle counts, order, durations and quality at default settings.
    @Test
    fun `bedtimes are ordered longest sleep first with correct durations`() {
        val options = SleepMath.bedtimesFor(LocalTime.of(7, 0), at(2026, 9, 21, 20, 0))

        assertEquals(listOf(6, 5, 4, 3), options.map { it.cycles })
        assertEquals(
            listOf(
                Duration.ofMinutes(540),
                Duration.ofMinutes(450),
                Duration.ofMinutes(360),
                Duration.ofMinutes(270),
            ),
            options.map { it.sleepDuration },
        )
        assertEquals(
            listOf(Quality.IDEAL, Quality.IDEAL, Quality.OK, Quality.MINIMUM),
            options.map { it.quality },
        )
    }

    // 2. Latency applied once, on the correct side, in WAKE_AT mode.
    //    07:00 - 9h00 - 14m = 21:46 ; - 7h30 - 14m = 23:16
    @Test
    fun `bedtime subtracts whole cycles and latency from the wake time`() {
        val options = SleepMath.bedtimesFor(LocalTime.of(7, 0), at(2026, 9, 21, 20, 0))

        assertEquals(listOf("21:46", "23:16", "00:46", "02:16"), options.map { it.hhmm() })
    }

    // 2b. Latency applied once, on the correct side, in SLEEP_NOW mode.
    //     23:00 + 14m asleep = 23:14 ; + 9h00 = 08:14 ; + 7h30 = 06:44
    @Test
    fun `wake times add latency once then whole cycles`() {
        val options = SleepMath.wakeTimesFor(at(2026, 9, 21, 23, 0))

        assertEquals(listOf("08:14", "06:44", "05:14", "03:44"), options.map { it.hhmm() })
        assertEquals(listOf(6, 5, 4, 3), options.map { it.cycles })
        assertTrue(options.none { it.isPast })
        assertEquals(6, options.single { it.isBest }.cycles)
    }

    // 3. Midnight wrap: asked at 23:00 for 07:00, the target is tomorrow.
    @Test
    fun `wake target rolls to tomorrow when the time already passed today`() {
        val target = SleepMath.nextOccurrence(LocalTime.of(7, 0), at(2026, 9, 21, 23, 0))

        assertEquals(22, target.dayOfMonth)
        assertEquals(7, target.hour)
    }

    // 4. Same time asked at 05:00 targets today.
    @Test
    fun `wake target stays today when the time is still ahead`() {
        val target = SleepMath.nextOccurrence(LocalTime.of(7, 0), at(2026, 9, 21, 5, 0))

        assertEquals(21, target.dayOfMonth)
        assertEquals(7, target.hour)
    }

    // 5. DST: America/New_York springs forward 2027-03-14 02:00 -> 03:00.
    //    Real elapsed sleep must stay exactly 9h + 14m. Naive wall-clock
    //    subtraction would say 23:46 and deliver only 8h14m of actual sleep,
    //    so the correct bedtime is one hour EARLIER on the clock.
    @Test
    fun `bedtime preserves real elapsed duration across spring forward`() {
        val now = at(2027, 3, 13, 18, 0)
        val target = SleepMath.nextOccurrence(LocalTime.of(9, 0), now)
        val sixCycles = SleepMath.bedtimesFor(LocalTime.of(9, 0), now).first()

        assertEquals(Duration.ofMinutes(554), Duration.between(sixCycles.at, target))
        assertEquals(13, sixCycles.at.dayOfMonth)
        assertEquals("22:46", sixCycles.hhmm())
    }

    // 6. A non-default cycle length propagates to every row.
    //    07:00 - 10h00 - 14m = 20:46
    @Test
    fun `custom cycle length changes every suggestion`() {
        val options = SleepMath.bedtimesFor(LocalTime.of(7, 0), at(2026, 9, 21, 20, 0), cycleMinutes = 100)

        assertEquals("20:46", options.first().hhmm())
        assertEquals(Duration.ofMinutes(600), options.first().sleepDuration)
    }

    // 6b. A custom latency shifts every row and is applied exactly once.
    @Test
    fun `zero latency removes the offset from every suggestion`() {
        val options = SleepMath.bedtimesFor(LocalTime.of(7, 0), at(2026, 9, 21, 20, 0), latencyMinutes = 0)

        assertEquals(listOf("22:00", "23:30", "01:00", "02:30"), options.map { it.hhmm() })
    }

    // 7. isPast marking, and BEST skipping past rows.
    @Test
    fun `best is the longest sleep that has not already passed`() {
        // At 22:30 the 6-cycle bedtime (21:46) is gone; 5-cycle (23:16) is next.
        val options = SleepMath.bedtimesFor(LocalTime.of(7, 0), at(2026, 9, 21, 22, 30))

        assertTrue(options.first { it.cycles == 6 }.isPast)
        assertFalse(options.first { it.cycles == 5 }.isPast)
        assertFalse(options.first { it.cycles == 6 }.isBest)
        assertEquals(5, options.single { it.isBest }.cycles)
    }

    // 8. All rows past -> no BEST at all.
    @Test
    fun `no best when every bedtime has already passed`() {
        // At 06:00 wanting 07:00: even 3 cycles needed a 02:16 bedtime.
        val options = SleepMath.bedtimesFor(LocalTime.of(7, 0), at(2026, 9, 21, 6, 0))

        assertTrue(options.all { it.isPast })
        assertNull(options.firstOrNull { it.isBest })
    }

    // 9. Favorite sleep length: 23:00 + 14m = 23:14 asleep ; + 8h = 07:14, between 6 and 5 cycles.
    @Test
    fun `sleep now inserts the favorite length in longest first order`() {
        val options = SleepMath.wakeTimesFor(at(2026, 9, 21, 23, 0), sleepMinutes = 480)

        assertEquals(listOf(6, 0, 5, 4, 3), options.map { it.cycles })
        val favorite = options.single { it.isFavorite }
        assertEquals("07:14", favorite.hhmm())
        assertEquals(Duration.ofMinutes(480), favorite.sleepDuration)
        assertFalse(favorite.isBest)
    }

    // 10. Wake at 07:00 with 8h: 07:00 - 8h - 14m = 22:46.
    @Test
    fun `bedtime for the favorite length subtracts latency too`() {
        val options = SleepMath.bedtimesFor(
            LocalTime.of(7, 0),
            at(2026, 9, 21, 20, 0),
            sleepMinutes = 480,
        )

        assertEquals(listOf("21:46", "22:46", "23:16", "00:46", "02:16"), options.map { it.hhmm() })
        assertEquals(6, options.single { it.isBest }.cycles)
    }

    // 11. A favorite equal to a cycle length marks that row instead of duplicating it.
    @Test
    fun `favorite matching a cycle row marks it without adding a row`() {
        val options = SleepMath.wakeTimesFor(at(2026, 9, 21, 23, 0), sleepMinutes = 450)

        assertEquals(listOf(6, 5, 4, 3), options.map { it.cycles })
        assertEquals(5, options.single { it.isFavorite }.cycles)
    }

    // 12. Favorite bedtime already gone -> past, never best.
    @Test
    fun `favorite bedtime in the past is marked past`() {
        val options = SleepMath.bedtimesFor(
            LocalTime.of(7, 0),
            at(2026, 9, 21, 23, 0),
            sleepMinutes = 480,
        )

        val favorite = options.single { it.isFavorite }
        assertTrue(favorite.isPast)
        assertFalse(favorite.isBest)
    }
}
