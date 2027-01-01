package de.stundentakt

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Platzhalter der Robolectric-Schicht (ADR-0013): Android-Typen ohne Gerät. */
@RunWith(AndroidJUnit4::class)
class PlaceholderRobolectricTest {
    @Test
    fun robolectricLayerRuns() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("de.stundentakt.debug", context.packageName)
    }
}
