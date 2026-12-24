package de.stundentakt.enforcement.overlay

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class AvailabilityTextTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private fun wall(y: Int, m: Int, d: Int, h: Int, min: Int) =
        ZonedDateTime.of(y, m, d, h, min, 0, 0, berlin).toInstant().toEpochMilli()

    private fun fixed(resetAt: Long, now: Long) =
        AvailabilityText.describe(Availability.FixedAt(resetAt), now, 0, berlin, Locale.GERMANY)

    private fun sliding(seconds: Long) =
        AvailabilityText.describe(Availability.SlidingAt(1_000_000 + seconds * 1000), 0, 1_000_000, berlin)

    @Test
    fun fixedWindowSameDayShowsClockTime() {
        assertEquals(AvailabilityText.Today("18:05"), fixed(wall(2026, 12, 22, 18, 5), wall(2026, 12, 22, 9, 0)))
    }

    @Test
    fun fixedWindowNextDayAndLaterSay() {
        val now = wall(2026, 12, 22, 23, 0)
        assertEquals(AvailabilityText.Tomorrow("00:00"), fixed(wall(2026, 12, 23, 0, 0), now))
        assertEquals(AvailabilityText.OnDate("25.12.2026", "06:30"), fixed(wall(2026, 12, 25, 6, 30), now))
    }

    @Test
    fun fixedDateAndTimeFollowLocale() {
        val now = wall(2026, 12, 22, 9, 0)
        val result = AvailabilityText.describe(
            Availability.FixedAt(wall(2026, 12, 25, 18, 30)), now, 0, berlin, Locale.US,
        )
        val date = result as AvailabilityText.OnDate
        assertEquals("Dec 25, 2026", date.date)
        assertEquals("6:30 PM", date.time.replace('\u202f', ' ').replace('\u00a0', ' '))
    }

    @Test
    fun fixedWindowUsesClockZoneNotUtc() {
        // 23:30 UTC am 22.12. ist 00:30 am 23.12. in Berlin
        val at = java.time.Instant.parse("2026-12-22T23:30:00Z").toEpochMilli()
        assertEquals(AvailabilityText.Tomorrow("00:30"), fixed(at, wall(2026, 12, 22, 12, 0)))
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
        assertEquals(AvailabilityText.Unknown, AvailabilityText.describe(Availability.Unknown, 0, 0, berlin))
    }

    @Test
    fun availabilityFromEngineValues() {
        assertEquals(Availability.FixedAt(5), Availability.of(5, null, 0))
        assertEquals(Availability.SlidingAt(10_000), Availability.of(null, 10, 0))
        assertEquals(Availability.Unknown, Availability.of(null, null, 0))
    }
}
