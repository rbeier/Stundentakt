package de.stundentakt.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SlidingWindowTest {
    private val clock = FakeClock(wall = utc(21, 10, 0), zone = UTC)
    private val calc = DefaultQuotaCalculator(clock)
    private val p = plan(mode = WindowMode.SLIDING, quotaSeconds = 300) // 60 min / 5 min

    @Test
    fun becomesFreeToTheSecondWhenTheOldestSegmentFallsOut() {
        val a = clock.use(3 * MIN) // 10:00-10:03
        clock.advanceMinutes(17)
        val b = clock.use(2 * MIN) // 10:20-10:22
        val segs = listOf(a, b)
        val st = calc.status(p, segs)
        assertTrue(st.exhausted)
        assertEquals(300, st.consumedSeconds)
        assertNull(st.resetAtWallMillis)
        // Das Fenster (10:00:00, 11:00:00] enthält noch alles; ab 11:00:01 fehlt die erste Sekunde.
        assertEquals((38 * 60 + 1).toInt(), st.nextFreeInSeconds)
        val change = calc.nextStatusChangeMonotonic(p, segs)
        assertEquals(clock.mono + (38 * 60 + 1) * 1000L, change)

        clock.advanceMillis(change!! - clock.mono - 1000) // 11:00:00
        assertTrue(calc.status(p, segs).exhausted)
        clock.advanceSeconds(1) // 11:00:01
        val free = calc.status(p, segs)
        assertFalse(free.exhausted)
        assertEquals(1, free.remainingSeconds)
        assertEquals(299, free.consumedSeconds)
    }

    @Test
    fun contiguousBlockFreesOneMinuteExactlySixtyMinutesAfterItsFirstMinute() {
        val s = clock.use(5 * MIN) // 10:00-10:05
        clock.advanceMinutes(56) // 11:01
        val st = calc.status(p, listOf(s))
        assertEquals(60, st.remainingSeconds)
        assertFalse(st.exhausted)
    }

    @Test
    fun crossingInsideALaterSegmentIsFoundAcrossBreakpoints() {
        // Kontingent 2 min: erst wenn auch das zweite Segment angeknabbert ist, sind 1 s frei.
        val two = plan(mode = WindowMode.SLIDING, quotaSeconds = 120)
        val a = clock.use(3 * MIN) // 10:00-10:03
        clock.advanceMinutes(17)
        val b = clock.use(2 * MIN) // 10:20-10:22
        val st = calc.status(two, listOf(a, b))
        assertTrue(st.exhausted)
        // frei, sobald Verbrauch <= 119 s: 80 min nach Start des 2. Segments + 1 s -> 11:20:01
        assertEquals(58 * 60 + 1, st.nextFreeInSeconds)
        assertEquals(clock.mono + (58 * 60 + 1) * 1000L, calc.nextStatusChangeMonotonic(two, listOf(a, b)))
    }

    @Test
    fun quotaZeroIsPermanentlyExhaustedWithoutNextFree() {
        val zero = plan(mode = WindowMode.SLIDING, quotaSeconds = 0)
        val st = calc.status(zero, emptyList())
        assertTrue(st.exhausted)
        assertEquals(0, st.remainingSeconds)
        assertNull(st.nextFreeInSeconds)
        assertNull(calc.nextStatusChangeMonotonic(zero, emptyList()))
    }

    @Test
    fun notExhaustedHasNoNextFreeAndNoStatusChange() {
        val s = clock.use(2 * MIN)
        val st = calc.status(p, listOf(s))
        assertFalse(st.exhausted)
        assertNull(st.nextFreeInSeconds)
        assertNull(calc.nextStatusChangeMonotonic(p, listOf(s)))
    }

    @Test
    fun segmentsOlderThanTheWindowDoNotCount() {
        val s = clock.use(5 * MIN)
        clock.advanceMinutes(61)
        assertEquals(0, calc.status(p, listOf(s)).consumedSeconds)
    }

    @Test
    fun maximumWindowOf24HoursWorks() {
        val day = plan(mode = WindowMode.SLIDING, windowSeconds = 24 * 3600, quotaSeconds = 600)
        val s = clock.use(10 * MIN)
        clock.advanceMinutes(23 * 60)
        val st = calc.status(day, listOf(s))
        assertTrue(st.exhausted)
        assertEquals(24 * 3600 - (10 + 23 * 60) * 60 + 1, st.nextFreeInSeconds)
    }

    @Test
    fun pausedSlidingPlanNeverBlocks() {
        val s = clock.use(10 * MIN)
        val st = calc.status(p.copy(enabled = false), listOf(s))
        assertFalse(st.exhausted)
        assertNull(st.nextFreeInSeconds)
        assertNull(calc.nextStatusChangeMonotonic(p.copy(enabled = false), listOf(s)))
    }

    @Test
    fun partialMillisecondsRoundConsistently() {
        val s = segment(clock, 100_500) // 100,5 s
        clock.advanceMillis(100_500)
        val st = calc.status(p, listOf(s))
        assertEquals(101, st.consumedSeconds)
        assertEquals(199, st.remainingSeconds)
    }
}
