package de.stundentakt.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FixedWindowTest {
    private val clock = FakeClock(wall = utc(21, 10, 0), zone = UTC)
    private val calc = DefaultQuotaCalculator(clock)
    private val p = plan(quotaSeconds = 300) // FIXED, 1 h, 5 min

    @Test
    fun consumptionExhaustionAndResetExactlyAtTheHour() {
        val segs = mutableListOf<UsageSegment>()
        segs += clock.use(3 * MIN)
        calc.status(p, segs).let {
            assertEquals(180, it.consumedSeconds)
            assertEquals(120, it.remainingSeconds)
            assertFalse(it.exhausted)
            assertEquals(utc(21, 11), it.resetAtWallMillis)
            assertNull(it.nextFreeInSeconds)
        }
        segs += clock.use(2 * MIN) // 10:05
        calc.status(p, segs).let {
            assertTrue(it.exhausted)
            assertEquals(0, it.remainingSeconds)
            assertEquals(300, it.consumedSeconds)
        }
        clock.advanceMillis(54 * MIN + 59_000) // 10:59:59
        assertTrue(calc.status(p, segs).exhausted)
        clock.advanceSeconds(1) // 11:00:00
        calc.status(p, segs).let {
            assertFalse(it.exhausted)
            assertEquals(0, it.consumedSeconds)
            assertEquals(300, it.remainingSeconds)
            assertEquals(utc(21, 12), it.resetAtWallMillis)
        }
    }

    @Test
    fun sessionAcrossWindowBoundaryIsSplitAndBothWindowsAreCharged() {
        clock.wall = utc(21, 10, 58)
        val s = clock.use(5 * MIN) // 10:58 - 11:03, nicht vorab geteilt
        // Neues Fenster (Uhr 11:03): nur die 3 Minuten danach.
        assertEquals(180, calc.status(p, listOf(s)).consumedSeconds)
        // Beide Fenster direkt befragt, solange das alte noch lebt (Uhr 10:59, Segment vollständig bekannt).
        val atTen59 = TimeSample(utc(21, 10, 59), s.startMonotonicMillis + MIN, s.bootId)
        val windows = FixedWindowCalculator().aliveWindows(3600, listOf(s), atTen59, UTC)
        assertEquals(120_000L, windows.first { it.startWallMillis == utc(21, 10) }.consumedMillis)
        assertEquals(180_000L, windows.first { it.startWallMillis == utc(21, 11) }.consumedMillis)
    }

    @Test
    fun allAllowedWindowLengthsAlignToMidnight() {
        val fixed = FixedWindowCalculator()
        val midnight = utc(21)
        val now = utc(21, 13, 37, 21)
        for (len in PlanValidator.ALLOWED_WINDOW_LENGTHS_SECONDS) {
            val w = fixed.windowContaining(now, len, UTC)
            assertEquals("Länge $len", 0L, (w.startWallMillis - midnight) % (len * 1000L))
            assertEquals(len * 1000L, w.endWallMillis - w.startWallMillis)
            assertTrue(w.startWallMillis <= now && now < w.endWallMillis)
        }
        // 15 min: 13:30; 4 h: 12:00; 24 h: ganzer Tag
        assertEquals(utc(21, 13, 30), fixed.windowContaining(now, 900, UTC).startWallMillis)
        assertEquals(utc(21, 12), fixed.windowContaining(now, 4 * 3600, UTC).startWallMillis)
        assertEquals(utc(22), fixed.windowContaining(now, 24 * 3600, UTC).endWallMillis)
    }

    @Test
    fun alignmentUsesLocalMidnightNotUtc() {
        // Berlin im Winter: UTC+1, Mitternacht Ortszeit = 23:00 UTC; 4-h-Fenster 00-04 lokal.
        val at = wall(BERLIN, 2026, 12, 21, 5, 0)
        val w = FixedWindowCalculator().windowContaining(at, 4 * 3600, BERLIN)
        assertEquals(wall(BERLIN, 2026, 12, 21, 4, 0), w.startWallMillis)
        assertEquals(wall(BERLIN, 2026, 12, 21, 8, 0), w.endWallMillis)
    }

    @Test
    fun windowBoundaryItselfBelongsToTheNewWindow() {
        val w = FixedWindowCalculator().windowContaining(utc(21, 11), 3600, UTC)
        assertEquals(utc(21, 11), w.startWallMillis)
    }

    @Test
    fun quotaZeroIsExhaustedFromTheFirstSecondWithoutNegativeRemaining() {
        val zero = plan(quotaSeconds = 0)
        val st = calc.status(zero, emptyList())
        assertTrue(st.exhausted)
        assertEquals(0, st.remainingSeconds)
        assertEquals(0, st.consumedSeconds)
        // Auch mit Überschuss bleibt der Rest bei 0.
        val over = clock.use(10 * MIN)
        assertEquals(0, calc.status(p, listOf(over)).remainingSeconds)
        assertTrue(calc.status(p, listOf(over)).consumedSeconds >= 300)
    }

    @Test
    fun pausedPlanDoesNotBlockButKeepsItsNumbers() {
        val paused = p.copy(enabled = false)
        val s = clock.use(10 * MIN)
        val st = calc.status(paused, listOf(s))
        assertFalse(st.applicable)
        assertFalse(st.exhausted)
        assertEquals(600, st.consumedSeconds)
        assertFalse(calc.isApplicableNow(paused))
    }

    @Test
    fun consumptionSurvivesLeavingAndReenteringTheActivePeriod() {
        // Geltungszeit 10:00-10:20 und 10:40-11:00 im selben festen Fenster.
        val periods = listOf(ActivePeriod(WEEKDAYS, hm(10), hm(10, 20)), ActivePeriod(WEEKDAYS, hm(10, 40), hm(11)))
        val pl = plan(periods = periods)
        val s = clock.use(4 * MIN) // 10:00-10:04
        clock.advanceMinutes(16) // 10:20: außerhalb
        assertFalse(calc.isApplicableNow(pl))
        assertEquals(240, calc.status(pl, listOf(s)).consumedSeconds)
        clock.advanceMinutes(21) // 10:41: wieder innerhalb
        assertTrue(calc.isApplicableNow(pl))
        val st = calc.status(pl, listOf(s))
        assertEquals(240, st.consumedSeconds)
        assertEquals(60, st.remainingSeconds)
    }

    @Test
    fun activePeriodShorterThanWindowDoesNotShrinkTheQuota() {
        // Fenster 1 h, Geltungszeit nur 10:00-10:10, Kontingent 5 min: die vollen 5 min sind nutzbar.
        val pl = plan(periods = listOf(ActivePeriod(WEEKDAYS, hm(10), hm(10, 10))))
        val st = calc.status(pl, emptyList())
        assertTrue(st.applicable)
        assertEquals(300, st.remainingSeconds)
        val s = clock.use(5 * MIN)
        assertTrue(calc.status(pl, listOf(s)).exhausted)
    }

    @Test
    fun segmentsOfOtherPlansAreIgnored() {
        val other = clock.use(10 * MIN, planId = 99)
        assertEquals(0, calc.status(p, listOf(other)).consumedSeconds)
    }

    @Test
    fun zeroLengthAndNegativeSegmentsCountAsNothing() {
        val zero = segment(clock, 0)
        val negative = zero.copy(endMonotonicMillis = zero.startMonotonicMillis - 5)
        assertEquals(0, calc.status(p, listOf(zero, negative)).consumedSeconds)
    }

    @Test
    fun windowsOverlappingEnumeratesEveryTouchedWindow() {
        val ws = FixedWindowCalculator().windowsOverlapping(utc(21, 10, 30), utc(21, 12, 10), 3600, UTC)
        assertEquals(listOf(utc(21, 10), utc(21, 11), utc(21, 12)), ws.map { it.startWallMillis })
        assertTrue(FixedWindowCalculator().windowsOverlapping(utc(21, 10), utc(21, 10), 3600, UTC).isEmpty())
    }
}
