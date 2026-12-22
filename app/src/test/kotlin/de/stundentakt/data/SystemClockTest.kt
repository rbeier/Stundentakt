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
}
