package de.stundentakt.data

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId

/** Robolectric-Schicht (ADR-0013): die echte Uhr, ohne Gerät. */
@RunWith(AndroidJUnit4::class)
class SystemClockTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = SystemClock(context)

    @Test
    fun bootIdFollowsTheSystemBootCount() {
        Settings.Global.putInt(context.contentResolver, Settings.Global.BOOT_COUNT, 41)
        assertEquals("41", clock.bootId())
        Settings.Global.putInt(context.contentResolver, Settings.Global.BOOT_COUNT, 42)
        assertEquals("42", clock.bootId())
    }

    @Test
    fun zoneIsTheSystemZone() {
        assertEquals(ZoneId.systemDefault(), clock.zone())
    }

    @Test
    fun monotonicNeverGoesBackwardsAndWallClockIsPlausible() {
        val m1 = clock.monotonicMillis()
        val m2 = clock.monotonicMillis()
        assertTrue(m2 >= m1)
        assertTrue(clock.wallClockMillis() > 1_700_000_000_000L)
    }

    @Test
    fun bootIdChangeIsVisibleAsDifferentValueAcrossASimulatedReboot() {
        Settings.Global.putInt(context.contentResolver, Settings.Global.BOOT_COUNT, 7)
        val before = clock.bootId()
        Settings.Global.putInt(context.contentResolver, Settings.Global.BOOT_COUNT, 8)
        assertTrue(before != clock.bootId())
    }

    @Test
    fun wallAndMonotonicClocksAreQueriedSeparately() {
        val monoBefore = clock.monotonicMillis()
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(5))
        assertTrue(clock.monotonicMillis() - monoBefore >= 5_000)
        assertTrue(clock.wallClockMillis() > 1_700_000_000_000L)
    }

    @Test
    fun withoutBootCountTheFallbackIsStableAndChangesAfterMonotonicReset() {
        // BOOT_COUNT nicht gesetzt: Robolectric liefert den Standardwert -1.
        val first = clock.bootId()
        assertTrue(first.startsWith("r-"))
        assertEquals(first, clock.bootId())

        // Neustart: monotone Uhr beginnt wieder bei null (kleiner als der zuletzt gesehene Wert).
        context.getSharedPreferences("boot_id_fallback", Context.MODE_PRIVATE).edit()
            .putLong("last_monotonic", clock.monotonicMillis() + 1_000_000).commit()
        val second = clock.bootId()
        assertTrue(second.startsWith("r-"))
        assertTrue(first != second)
        assertEquals(second, clock.bootId())
    }
}
