package de.stundentakt.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ROB-04, ROB-10 bis ROB-15, MEAS-12: Zeitsprünge der Wanduhr, Neustart. */
class TimeManipulationTest {
    private val clock = FakeClock(wall = utc(21, 10, 0), zone = UTC)
    private val calc = DefaultQuotaCalculator(clock)
    private val p = plan(quotaSeconds = 300)

    @Test
    fun wallClockTwoHoursBackDuringSessionKeepsConsumptionAndEndsAtMonotonicTime() {
        val startWall = clock.wall
        val startMono = clock.mono
        clock.advanceMinutes(3) // 10:03
        clock.jumpWall(-2 * HOUR) // Nutzer stellt auf 08:03
        clock.advanceMinutes(2) // 08:05, real 5 min Nutzung
        val s = UsageSegment(PlanId(1), startWall, clock.wall, startMono, clock.mono, clock.boot)

        // Der Detektor erkennt den Sprung; als Dauer gilt das monotone Delta (MEAS-12).
        assertEquals(-2 * HOUR, TimeJumpDetector().detect(s)!!.deviationMillis)
        assertEquals(5 * MIN, s.durationMillis)

        val st = calc.status(p, listOf(s))
        assertEquals(300, st.consumedSeconds) // unverändert
        assertTrue(st.exhausted)
        assertEquals(utc(21, 9), st.resetAtWallMillis) // Ende = monotone Endzeit, in der jetzigen Wanduhr

        clock.advanceMillis(54 * MIN + 59_000)
        assertTrue(calc.status(p, listOf(s)).exhausted)
        clock.advanceSeconds(1)
        assertFalse(calc.status(p, listOf(s)).exhausted)
    }

    @Test
    fun wallClockOneHourForwardDoesNotGiveDoubleQuotaInTheSameRealHour() {
        val s = clock.use(5 * MIN) // 10:00-10:05, erschöpft
        clock.jumpWall(HOUR) // 11:05 Wanduhr, real noch 10:05
        val st = calc.status(p, listOf(s))
        assertTrue("altes Fenster lebt auf der monotonen Achse weiter", st.exhausted)
        assertEquals(utc(21, 12), st.resetAtWallMillis) // 55 min ab jetzt

        clock.advanceMillis(54 * MIN + 59_000)
        assertTrue(calc.status(p, listOf(s)).exhausted)
        clock.advanceSeconds(1)
        assertFalse(calc.status(p, listOf(s)).exhausted)
    }

    @Test
    fun forwardJumpWithoutExhaustionStillShowsTheSmallerRemainder() {
        val s = clock.use(2 * MIN)
        clock.jumpWall(HOUR)
        val st = calc.status(p, listOf(s))
        assertEquals(180, st.remainingSeconds) // nicht 300 aus dem neuen Wanduhrfenster
        assertEquals(120, st.consumedSeconds)
    }

    @Test
    fun backwardJumpAcrossWindowBoundaryDoesNotReviveTheClosedWindow() {
        clock.wall = utc(21, 10, 55)
        val s1 = clock.use(5 * MIN) // 10:55-11:00, Fenster 10 erschöpft
        clock.advanceMinutes(3) // 11:03
        val s2 = clock.use(2 * MIN) // 11:03-11:05, im neuen Fenster
        clock.jumpWall(-HOUR) // Wanduhr 10:05
        val st = calc.status(p, listOf(s1, s2))
        assertFalse("abgeschlossenes Fenster darf nicht wieder sperren", st.exhausted)
        assertEquals(120, st.consumedSeconds) // nur die 2 Minuten aus dem realen 11-Uhr-Fenster
        assertEquals(180, st.remainingSeconds)
    }

    @Test
    fun backwardJumpAcrossBoundaryKeepsTheRunningWindowsConsumption() {
        clock.wall = utc(21, 11, 0)
        val s = clock.use(5 * MIN) // 11:00-11:05, Fenster 11 erschöpft
        clock.jumpWall(-HOUR) // 10:05
        assertTrue(calc.status(p, listOf(s)).exhausted)
    }

    @Test
    fun jumpByAnOddAmountKeepsTheOldWindowAliveUntilItsMonotonicEnd() {
        val s = clock.use(5 * MIN) // 10:00-10:05 exhausted, Fenster endet monoton in 55 min
        clock.jumpWall(-(2 * HOUR + 30 * MIN)) // 07:35: neues Wanduhrfenster endet in 25 min
        clock.advanceMinutes(30) // altes Fenster lebt noch 25 min
        assertTrue(calc.status(p, listOf(s)).exhausted)
        clock.advanceMinutes(25)
        assertFalse(calc.status(p, listOf(s)).exhausted)
    }

    @Test
    fun timeJumpDoesNotChangeSlidingConsumption() {
        val sl = plan(mode = WindowMode.SLIDING, quotaSeconds = 300)
        val s = clock.use(5 * MIN)
        clock.jumpWall(-3 * HOUR)
        assertTrue(calc.status(sl, listOf(s)).exhausted)
        clock.jumpWall(+10 * HOUR)
        assertTrue(calc.status(sl, listOf(s)).exhausted)
    }

    @Test
    fun rebootKeepsConsumptionAndNeverComparesMonotonicValuesAcrossBoots() {
        val s = clock.use(3 * MIN) // 10:00-10:03, Boot 1
        clock.reboot("boot-2", wallDowntimeMillis = 60_000) // 10:04, monoton 0
        val st = calc.status(p, listOf(s))
        assertEquals(180, st.consumedSeconds) // über die Wanduhr, ROB-02
        val s2 = clock.use(2 * MIN) // Boot 2
        assertTrue(calc.status(p, listOf(s, s2)).exhausted)
    }

    @Test
    fun rebootKeepsSlidingConsumptionViaWallClock() {
        val sl = plan(mode = WindowMode.SLIDING, quotaSeconds = 300)
        val s = clock.use(5 * MIN)
        clock.reboot("boot-2", wallDowntimeMillis = 60_000)
        val st = calc.status(sl, listOf(s))
        assertTrue(st.exhausted)
        // 10:00-10:05 fällt 11:00 heraus; jetzt 10:06 -> frei ab 11:00:01 = 54 min 1 s
        assertEquals(54 * 60 + 1, st.nextFreeInSeconds)
    }

    @Test
    fun staleSegmentFromAnotherBootWithMatchingNumbersIsNotMisreadAsRecent() {
        // Alte Boot-Zeit: monotone Werte 0..5 min - auf dem neuen Boot wäre das "jetzt".
        val old = UsageSegment(PlanId(1), utc(19, 10), utc(19, 10, 5), 0, 5 * MIN, "boot-0")
        assertEquals(0, calc.status(p, listOf(old)).consumedSeconds)
        assertEquals(0, calc.status(p.copy(windowMode = WindowMode.SLIDING), listOf(old)).consumedSeconds)
    }

    @Test
    fun detectorUsesTheStrictFiveSecondThreshold() {
        val d = TimeJumpDetector()
        assertEquals(null, d.detect(65_000, 60_000)) // genau 5 s
        assertNotNull(d.detect(65_001, 60_000))
        assertTrue(d.detect(65_001, 60_000)!!.isForward)
        assertFalse(d.detect(1_000, 60_000)!!.isForward)
        assertEquals(null, d.detect(55_000, 60_000)) // genau -5 s
    }

    @Test
    fun detectorNoticeThresholdIsFiveMinutes() {
        assertFalse(TimeJump(5 * MIN).exceedsNoticeThreshold)
        assertTrue(TimeJump(5 * MIN + 1).exceedsNoticeThreshold)
        assertTrue(TimeJump(-6 * MIN).exceedsNoticeThreshold)
    }

    @Test
    fun detectorComparesSamplesOnlyWithinOneBoot() {
        val d = TimeJumpDetector()
        val a = clock.sample()
        clock.advanceMinutes(1)
        clock.jumpWall(HOUR)
        assertEquals(HOUR, d.detect(a, clock.sample())!!.deviationMillis)
        clock.reboot("boot-2")
        assertEquals(null, d.detect(a, clock.sample()))
        assertEquals(null, d.detect(segment(clock, MIN)))
    }
}
