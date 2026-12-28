package de.stundentakt.enforcement.overlay

import org.junit.Assert.assertEquals
import org.junit.Test

class AvailabilityTextTest {
    private val baseWall = 1_766_400_000_000L
    private val baseMono = 1_000_000L

    private fun fixed(seconds: Long) =
        AvailabilityText.describe(Availability.FixedAt(baseWall + seconds * 1000), baseWall, 0)

    private fun sliding(seconds: Long) =
        AvailabilityText.describe(Availability.SlidingAt(baseMono + seconds * 1000), 0, baseMono)

    @Test
    fun fixedWindowShowsRelativeDuration() {
        assertEquals(AvailabilityText.InLessThanMinute, fixed(59))
        assertEquals(AvailabilityText.InLessThanMinute, fixed(0))
        assertEquals(AvailabilityText.InLessThanMinute, fixed(-30))
        assertEquals(AvailabilityText.InMinutes(1), fixed(60))
        assertEquals(AvailabilityText.InMinutes(2), fixed(61))
        assertEquals(AvailabilityText.InMinutes(5), fixed(5 * 60))
        assertEquals(AvailabilityText.InHours(1), fixed(3600))
        assertEquals(AvailabilityText.InHoursMinutes(1, 5), fixed(3600 + 5 * 60))
    }

    @Test
    fun slidingUnderOneMinute() {
        assertEquals(AvailabilityText.InLessThanMinute, sliding(59))
        assertEquals(AvailabilityText.InLessThanMinute, sliding(0))
        assertEquals(AvailabilityText.InLessThanMinute, sliding(-30))
    }

    @Test
    fun slidingRoundsMinutesUp() {
        assertEquals(AvailabilityText.InMinutes(1), sliding(60))
        assertEquals(AvailabilityText.InMinutes(2), sliding(61))
        assertEquals(AvailabilityText.InMinutes(59), sliding(59 * 60))
    }

    @Test
    fun slidingHours() {
        assertEquals(AvailabilityText.InHours(1), sliding(3600))
        assertEquals(AvailabilityText.InHoursMinutes(1, 5), sliding(3600 + 5 * 60))
        assertEquals(AvailabilityText.InHoursMinutes(2, 30), sliding(2 * 3600 + 30 * 60))
    }

    @Test
    fun noTimeFromEngineMeansUnknown() {
        assertEquals(AvailabilityText.Unknown, AvailabilityText.describe(Availability.Unknown, 0, 0))
    }

    @Test
    fun availabilityFromEngineValues() {
        assertEquals(Availability.FixedAt(5), Availability.of(5, null, 0))
        assertEquals(Availability.SlidingAt(10_000), Availability.of(null, 10, 0))
        assertEquals(Availability.Unknown, Availability.of(null, null, 0))
    }
}
