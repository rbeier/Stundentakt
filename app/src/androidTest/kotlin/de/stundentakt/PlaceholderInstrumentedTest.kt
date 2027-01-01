package de.stundentakt

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Platzhalter der Geräteschicht (ADR-0013): läuft auf dem Managed Device. */
@RunWith(AndroidJUnit4::class)
class PlaceholderInstrumentedTest {
    @Test
    fun instrumentedLayerRuns() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("de.stundentakt.debug", context.packageName)
    }
}
