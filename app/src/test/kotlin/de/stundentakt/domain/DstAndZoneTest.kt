package de.stundentakt.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/** MEAS-24: Zeitumstellung und Zeitzonenwechsel verkürzen ein laufendes Fenster nie. */
class DstAndZoneTest {
    private val fixed = FixedWindowCalculator()
    private fun z(year: Int, month: Int, day: Int, h: Int, m: Int = 0) = wall(BERLIN, year, month, day, h, m)

    @Test
    fun springForwardKeepsAlreadyKnownBoundaries() {
        // 2026-03-29: 02:00 -> 03:00. 4-h-Fenster: vor und nach der Umstellung dasselbe Fenster.
        val before = fixed.windowContaining(z(2026, 3, 29, 1, 30), 4 * 3600, BERLIN)
        val after = fixed.windowContaining(z(2026, 3, 29, 3, 30), 4 * 3600, BERLIN)
        assertEquals(before, after)
        assertEquals(z(2026, 3, 29, 0), before.startWallMillis)
        assertEquals(4 * HOUR, before.endWallMillis - before.startWallMillis)
    }

    @Test
    fun springForwardShortDayEndsTheLastWindowAtMidnight() {
        // 12-h-Fenster: 23-h-Tag -> zweites Fenster ist 11 h lang und endet um Mitternacht.
        val w = fixed.windowContaining(z(2026, 3, 29, 20), 12 * 3600, BERLIN)
        assertEquals(11 * HOUR, w.endWallMillis - w.startWallMillis)
        assertEquals(z(2026, 3, 30, 0), w.endWallMillis)
        // 24-h-Fenster = der ganze (23-h-)Tag
        val day = fixed.windowContaining(z(2026, 3, 29, 12), 24 * 3600, BERLIN)
        assertEquals(23 * HOUR, day.endWallMillis - day.startWallMillis)
    }

    @Test
    fun fallBackLongDayHasOneHourWindowsForEveryRealHour() {
        // 2026-10-25: 03:00 -> 02:00; 02:30 kommt zweimal vor und liegt in verschiedenen Fenstern.
        val first = z(2026, 10, 25, 2, 30)
        val second = first + HOUR
        val w1 = fixed.windowContaining(first, 3600, BERLIN)
        val w2 = fixed.windowContaining(second, 3600, BERLIN)
        assertNotEquals(w1, w2)
        assertEquals(HOUR, w1.endWallMillis - w1.startWallMillis)
        assertEquals(w1.endWallMillis, w2.startWallMillis)
    }

    @Test
    fun fallBackLongDayMakesTheLastBlockLongerInsteadOfAddingADwarfWindow() {
        val day = fixed.windowContaining(z(2026, 10, 25, 12), 24 * 3600, BERLIN)
        assertEquals(25 * HOUR, day.endWallMillis - day.startWallMillis)
        val w = fixed.windowContaining(z(2026, 10, 25, 23, 30), 12 * 3600, BERLIN)
        assertEquals(13 * HOUR, w.endWallMillis - w.startWallMillis)
    }

    @Test
    fun consumptionAcrossTheFallBackTransitionIsKeptInOneDailyWindow() {
        val clock = FakeClock(wall = z(2026, 10, 25, 2, 55), zone = BERLIN) // 02:55 CEST
        val calc = DefaultQuotaCalculator(clock)
        val pl = plan(windowSeconds = 24 * 3600, quotaSeconds = 600)
        val a = clock.use(2 * MIN) // endet 02:57 CEST
        clock.advanceMinutes(10) // jetzt 02:07 CET (nach Rückstellung)
        val b = clock.use(2 * MIN)
        val st = calc.status(pl, listOf(a, b))
        assertEquals(240, st.consumedSeconds)
        assertEquals(z(2026, 10, 26, 0), st.resetAtWallMillis)
    }

    @Test
    fun runningWindowIsNotShortenedWhenSpringForwardHappensDuringIt() {
        val clock = FakeClock(wall = z(2026, 3, 29, 1, 50), zone = BERLIN) // 01:50 CET
        val calc = DefaultQuotaCalculator(clock)
        val pl = plan(windowSeconds = 4 * 3600, quotaSeconds = 300)
        val endBefore = calc.status(pl, emptyList()).resetAtWallMillis!!
        val s = clock.use(5 * MIN) // 01:55
        clock.advanceMinutes(10) // jetzt real 02:05 CET = 03:05 CEST
        val st = calc.status(pl, listOf(s))
        assertEquals(endBefore, st.resetAtWallMillis)
        assertTrue(st.exhausted)
    }

    @Test
    fun wholeHourTimeZoneChangeKeepsConsumptionAndWindowEnd() {
        val clock = FakeClock(wall = utc(21, 10, 0), zone = ZoneId.of("Europe/Berlin"))
        val calc = DefaultQuotaCalculator(clock)
        val pl = plan(quotaSeconds = 300)
        val s = clock.use(3 * MIN)
        val before = calc.status(pl, listOf(s))
        clock.zone = ZoneId.of("Europe/Lisbon") // Dezember: UTC+0, ganzstündiger Versatz
        val after = calc.status(pl, listOf(s))
        assertEquals(before.consumedSeconds, after.consumedSeconds)
        assertEquals(before.resetAtWallMillis, after.resetAtWallMillis)
        assertFalse(after.exhausted)
    }

    @Test
    fun zoneChangeShiftsBoundariesToTheNewLocalTime() {
        // MEAS-24: Fenstergrenzen folgen der neuen Ortszeit (hier +5:30, Grenzen bei :30 UTC).
        val at = utc(21, 10, 40)
        val w = fixed.windowContaining(at, 3600, ZoneId.of("Asia/Kolkata"))
        assertEquals(utc(21, 10, 30), w.startWallMillis)
    }
}
