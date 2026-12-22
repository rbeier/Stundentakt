package de.stundentakt.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Grundlage der Tick-Planung in Plan 04: für jede Konstellation der richtige Zeitpunkt. */
class NextStatusChangeTest {
    private val clock = FakeClock(wall = utc(21, 10, 0), zone = UTC)
    private val calc = DefaultQuotaCalculator(clock)

    private fun monoAt(wallMillis: Long) = clock.mono + (wallMillis - clock.wall)

    @Test
    fun fixedExhaustedChangesAtWindowEnd() {
        val p = plan(quotaSeconds = 300)
        val s = clock.use(5 * MIN)
        assertEquals(monoAt(utc(21, 11)), calc.nextStatusChangeMonotonic(p, listOf(s)))
    }

    @Test
    fun fixedWithPartialConsumptionChangesAtWindowEnd() {
        val p = plan(quotaSeconds = 300)
        val s = clock.use(1 * MIN)
        assertEquals(monoAt(utc(21, 11)), calc.nextStatusChangeMonotonic(p, listOf(s)))
    }

    @Test
    fun fixedWithoutConsumptionAndWithoutPeriodsHasNoChange() {
        assertNull(calc.nextStatusChangeMonotonic(plan(), emptyList()))
    }

    @Test
    fun fixedQuotaZeroAlwaysApplicableHasNoChange() {
        assertNull(calc.nextStatusChangeMonotonic(plan(quotaSeconds = 0), emptyList()))
    }

    @Test
    fun pausedPlanHasNoChange() {
        val p = plan(enabled = false, periods = listOf(ActivePeriod(WEEKDAYS, hm(12), hm(13))))
        assertNull(calc.nextStatusChangeMonotonic(p, emptyList()))
    }

    @Test
    fun applicabilityStartIsReportedWhenOutsideThePeriod() {
        val p = plan(quotaSeconds = 0, periods = listOf(ActivePeriod(WEEKDAYS, hm(12), hm(13))))
        assertEquals(monoAt(utc(21, 12)), calc.nextStatusChangeMonotonic(p, emptyList()))
    }

    @Test
    fun earlierPeriodEndBeatsLaterWindowEnd() {
        val p = plan(quotaSeconds = 300, periods = listOf(ActivePeriod(WEEKDAYS, hm(10), hm(10, 30))))
        val s = clock.use(5 * MIN) // erschöpft 10:05, Fenster bis 11:00, Geltung bis 10:30
        assertEquals(monoAt(utc(21, 10, 30)), calc.nextStatusChangeMonotonic(p, listOf(s)))
    }

    @Test
    fun earlierWindowEndBeatsLaterPeriodEnd() {
        val p = plan(quotaSeconds = 300, periods = listOf(ActivePeriod(WEEKDAYS, hm(8), hm(20))))
        val s = clock.use(5 * MIN)
        assertEquals(monoAt(utc(21, 11)), calc.nextStatusChangeMonotonic(p, listOf(s)))
    }

    @Test
    fun fixedAfterWallJumpReportsTheLaterMonotonicEndOfTheExhaustedWindow() {
        val p = plan(quotaSeconds = 300)
        val s = clock.use(5 * MIN)
        val expected = clock.mono + 55 * MIN
        clock.jumpWall(HOUR)
        assertEquals(expected, calc.nextStatusChangeMonotonic(p, listOf(s)))
    }

    @Test
    fun slidingExhaustedReportsTheMomentItBecomesFree() {
        val p = plan(mode = WindowMode.SLIDING, quotaSeconds = 300)
        val s = clock.use(5 * MIN)
        assertEquals(s.startMonotonicMillis + 60 * MIN + 1000, calc.nextStatusChangeMonotonic(p, listOf(s)))
    }

    @Test
    fun slidingNotApplicableStillReportsPeriodStart() {
        val p = plan(mode = WindowMode.SLIDING, quotaSeconds = 300, periods = listOf(ActivePeriod(WEEKDAYS, hm(12), hm(13))))
        assertEquals(monoAt(utc(21, 12)), calc.nextStatusChangeMonotonic(p, emptyList()))
    }

    @Test
    fun slidingFreeAtNextPeriodEndIfThatComesFirst() {
        val p = plan(mode = WindowMode.SLIDING, quotaSeconds = 300, periods = listOf(ActivePeriod(WEEKDAYS, hm(10), hm(10, 30))))
        val s = clock.use(5 * MIN)
        assertEquals(monoAt(utc(21, 10, 30)), calc.nextStatusChangeMonotonic(p, listOf(s)))
    }
}
