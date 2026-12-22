package de.stundentakt.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek

class ActivePeriodEvaluatorTest {
    private val e = ActivePeriodEvaluator()

    // 2026-12-21 ist ein Montag: 19 Sa, 20 So, 21 Mo, 25 Fr, 26 Sa, 27 So
    private val workdays = listOf(ActivePeriod(WEEKDAYS, hm(7), hm(20)))
    private val nightFromFriday = listOf(ActivePeriod(setOf(DayOfWeek.FRIDAY), hm(22), hm(7)))

    private fun active(periods: List<ActivePeriod>, millis: Long) = e.isActive(periods, millis, UTC)

    @Test
    fun noPeriodsAlwaysApplies() {
        assertTrue(active(emptyList(), utc(19, 3)))
        assertNull(e.nextTransition(emptyList(), utc(19, 3), UTC))
    }

    @Test
    fun workdaysSevenToTwenty() {
        assertFalse("Samstag 10:00", active(workdays, utc(19, 10)))
        assertFalse("Montag 06:59", active(workdays, utc(21, 6, 59)))
        assertTrue("Montag 07:00", active(workdays, utc(21, 7)))
        assertTrue("Montag 19:59", active(workdays, utc(21, 19, 59)))
        assertFalse("Montag 20:00 (Ende exklusiv)", active(workdays, utc(21, 20)))
    }

    @Test
    fun overnightRangeBelongsToTheStartDay() {
        assertTrue("Fr 23:00", active(nightFromFriday, utc(25, 23)))
        assertTrue("Sa 02:00", active(nightFromFriday, utc(26, 2)))
        assertTrue("Sa 06:59", active(nightFromFriday, utc(26, 6, 59)))
        assertFalse("Sa 07:00", active(nightFromFriday, utc(26, 7)))
        assertFalse("So 02:00", active(nightFromFriday, utc(27, 2)))
        assertFalse("Fr 02:00 (Nacht beginnt erst Donnerstag)", active(nightFromFriday, utc(25, 2)))
        assertFalse("Fr 21:59", active(nightFromFriday, utc(25, 21, 59)))
    }

    @Test
    fun overnightRangeAcrossTheWeekWrapSundayToMonday() {
        val sun = listOf(ActivePeriod(setOf(DayOfWeek.SUNDAY), hm(22), hm(7)))
        assertTrue("Mo 03:00", active(sun, utc(21, 3)))
        assertFalse("Di 03:00", active(sun, utc(22, 3)))
    }

    @Test
    fun severalPeriodsAreUnitedNotCancelled() {
        val both = workdays + ActivePeriod(setOf(DayOfWeek.SATURDAY), hm(10), hm(22))
        assertTrue("Mo 08:00", active(both, utc(21, 8)))
        assertTrue("Sa 10:00", active(both, utc(19, 10)))
        assertFalse("Sa 09:00", active(both, utc(19, 9)))
        assertFalse("So 12:00", active(both, utc(20, 12)))
    }

    @Test
    fun equalStartAndEndMeansTwentyFourHoursFromStart() {
        val wholeDays = listOf(ActivePeriod(WEEKDAYS, 0, 0))
        assertTrue(active(wholeDays, utc(21, 0)))
        assertTrue(active(wholeDays, utc(25, 23, 59)))
        assertFalse(active(wholeDays, utc(26, 0)))
        val shifted = listOf(ActivePeriod(setOf(DayOfWeek.MONDAY), hm(22), hm(22)))
        assertTrue(active(shifted, utc(22, 21, 59)))
        assertFalse(active(shifted, utc(22, 22)))
    }

    @Test
    fun nextTransitionFindsStartAndEnd() {
        assertEquals(utc(21, 7), e.nextTransition(workdays, utc(19, 10), UTC)) // Sa -> Mo 07:00
        assertEquals(utc(21, 20), e.nextTransition(workdays, utc(21, 12), UTC))
        assertEquals(utc(28, 7), e.nextTransition(workdays, utc(25, 21), UTC)) // Fr Abend -> Mo
        assertEquals(utc(25, 22), e.nextTransition(nightFromFriday, utc(25, 12), UTC))
        assertEquals(utc(26, 7), e.nextTransition(nightFromFriday, utc(26, 2), UTC))
    }

    @Test
    fun adjacentPeriodsAreNoTransition() {
        val adjacent = listOf(ActivePeriod(WEEKDAYS, hm(7), hm(12)), ActivePeriod(WEEKDAYS, hm(12), hm(20)))
        assertEquals(utc(21, 20), e.nextTransition(adjacent, utc(21, 10), UTC))
    }

    @Test
    fun noTransitionWhenAlwaysOrNeverActive() {
        val always = listOf(ActivePeriod(DayOfWeek.values().toSet(), 0, 0))
        assertNull(e.nextTransition(always, utc(21, 10), UTC))
        val never = listOf(ActivePeriod(emptySet(), hm(7), hm(8)))
        assertNull(e.nextTransition(never, utc(21, 10), UTC))
        assertFalse(active(never, utc(21, 7, 30)))
    }

    @Test
    fun nextTransitionIsStrictlyAfterNow() {
        assertEquals(utc(21, 20), e.nextTransition(workdays, utc(21, 7), UTC))
    }

    @Test
    fun springForwardGapStartIsReportedWhenTheLocalClockSkipsIntoThePeriod() {
        // Berlin 2026-03-29: 02:00 -> 03:00. Geltungszeit täglich 02:30-04:00.
        val daily = listOf(ActivePeriod(DayOfWeek.values().toSet(), hm(2, 30), hm(4)))
        val midnight = wall(BERLIN, 2026, 3, 29, 0, 0)
        val flip = e.nextTransition(daily, midnight, BERLIN)!!
        assertTrue(e.isActive(daily, flip, BERLIN))
        assertFalse(e.isActive(daily, flip - 1, BERLIN))
        assertEquals(wall(UTC, 2026, 3, 29, 1, 0), flip) // 03:00 CEST
    }

    @Test
    fun fallBackRepeatedHourFlipsTwice() {
        // Berlin 2026-10-25: 03:00 -> 02:00. Geltungszeit täglich 02:00-02:30.
        val daily = listOf(ActivePeriod(DayOfWeek.values().toSet(), hm(2), hm(2, 30)))
        val at0040Z = wall(UTC, 2026, 10, 25, 0, 40) // 02:40 CEST, inaktiv
        val again = e.nextTransition(daily, at0040Z, BERLIN)!!
        assertEquals(wall(UTC, 2026, 10, 25, 1, 0), again) // 02:00 CET, wieder aktiv
        assertEquals(wall(UTC, 2026, 10, 25, 1, 30), e.nextTransition(daily, again, BERLIN))
    }
}
