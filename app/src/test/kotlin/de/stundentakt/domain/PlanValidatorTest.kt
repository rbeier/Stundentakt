package de.stundentakt.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanValidatorTest {
    private val v = PlanValidator()

    @Test
    fun validPlanHasNoViolations() {
        assertTrue(v.isValid(plan()))
        assertTrue(v.validate(plan()).isEmpty())
    }

    @Test
    fun planWithoutAppsIsRejected() {
        assertEquals(listOf(PlanViolation.NO_APPS), v.validate(plan(apps = emptySet())))
    }

    @Test
    fun onlyTheListedWindowLengthsAreAllowed() {
        assertEquals(
            listOf(900, 1800, 3600, 7200, 10800, 14400, 21600, 43200, 86400),
            PlanValidator.ALLOWED_WINDOW_LENGTHS_SECONDS,
        )
        PlanValidator.ALLOWED_WINDOW_LENGTHS_SECONDS.forEach { assertTrue(v.isValid(plan(windowSeconds = it, quotaSeconds = 60))) }
        assertEquals(listOf(PlanViolation.WINDOW_LENGTH_NOT_ALLOWED), v.validate(plan(windowSeconds = 5400)))
    }

    @Test
    fun quotaMustNotExceedTheWindowButMayEqualOrBeZero() {
        assertTrue(v.isValid(plan(quotaSeconds = 3600)))
        assertTrue(v.isValid(plan(quotaSeconds = 0)))
        assertEquals(listOf(PlanViolation.QUOTA_EXCEEDS_WINDOW), v.validate(plan(quotaSeconds = 3601)))
        assertTrue(PlanViolation.QUOTA_NEGATIVE in v.validate(plan(quotaSeconds = -1)))
    }

    @Test
    fun slidingWindowsAreLimitedToTwentyFourHours() {
        assertTrue(v.isValid(plan(mode = WindowMode.SLIDING, windowSeconds = 86400, quotaSeconds = 60)))
        val tooLong = v.validate(plan(mode = WindowMode.SLIDING, windowSeconds = 90000, quotaSeconds = 60))
        assertTrue(PlanViolation.SLIDING_WINDOW_TOO_LONG in tooLong)
        // Feste Fenster sind davon nicht betroffen, aber ebenfalls nur aus der Liste.
        assertFalse(PlanViolation.SLIDING_WINDOW_TOO_LONG in v.validate(plan(windowSeconds = 90000)))
    }

    @Test
    fun periodsMustBeWithinMinuteRangeAndHaveDays() {
        assertTrue(PlanViolation.PERIOD_MINUTE_OUT_OF_RANGE in v.validate(plan(periods = listOf(ActivePeriod(WEEKDAYS, 0, 1440)))))
        assertTrue(PlanViolation.PERIOD_MINUTE_OUT_OF_RANGE in v.validate(plan(periods = listOf(ActivePeriod(WEEKDAYS, -1, 10)))))
        assertTrue(PlanViolation.PERIOD_WITHOUT_DAYS in v.validate(plan(periods = listOf(ActivePeriod(emptySet(), 60, 120)))))
        assertTrue(v.isValid(plan(periods = listOf(ActivePeriod(WEEKDAYS, 0, 1439)))))
    }

    @Test
    fun allViolationsAreReportedTogether() {
        val bad = plan(apps = emptySet(), windowSeconds = 5400, quotaSeconds = 9000)
        assertEquals(
            listOf(PlanViolation.NO_APPS, PlanViolation.WINDOW_LENGTH_NOT_ALLOWED, PlanViolation.QUOTA_EXCEEDS_WINDOW),
            v.validate(bad),
        )
    }
}
