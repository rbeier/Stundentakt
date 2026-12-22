package de.stundentakt.ui.friction

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.domain.FakeClock
import de.stundentakt.domain.PlanId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** FRI-32: Freigabefenster enden bei Hintergrund und Bildschirm aus. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class GateRevocationTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val clock = FakeClock()
    private val gate = TimedFrictionGate(clock) { 300 }
    private val revocation = GateRevocation(gate).also { it.attach(app) }
    private val plan = PlanId(1)

    @Test
    fun `App in den Hintergrund beendet das Fenster sofort`() {
        val activity = Robolectric.buildActivity(Activity::class.java).create().start().resume()
        gate.grant(plan)
        assertTrue(gate.isUnlocked(plan))

        activity.pause().stop()

        assertFalse(gate.isUnlocked(plan))
    }

    @Test
    fun `Fenster bleibt waehrend die App im Vordergrund ist`() {
        val activity = Robolectric.buildActivity(Activity::class.java).create().start().resume()
        gate.grant(plan)
        clock.advanceSeconds(200)
        activity.pause()
        assertTrue(gate.isUnlocked(plan)) // nur pausiert (Dialog, Mehrfenster), nicht im Hintergrund
    }

    @Test
    fun `Bildschirm aus beendet das Fenster sofort`() {
        Robolectric.buildActivity(Activity::class.java).create().start().resume()
        gate.grant(plan)
        gate.grant(null)

        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        shadowOf(Looper.getMainLooper()).idle()

        assertFalse(gate.isUnlocked(plan))
        assertFalse(gate.isUnlocked(null))
    }

    @Test
    fun `Drehen des Geraets beendet das Fenster nicht`() {
        val first = Robolectric.buildActivity(Activity::class.java).create().start().resume()
        gate.grant(plan)
        // Konfigurationswechsel: die alte Activity wird gestoppt, während isChangingConfigurations gilt.
        first.configurationChange()
        assertTrue(gate.isUnlocked(plan))
    }

    @Test
    fun `Wechsel zwischen zwei Activities der App beendet das Fenster nicht`() {
        val a = Robolectric.buildActivity(Activity::class.java).create().start().resume()
        gate.grant(plan)
        val b = Robolectric.buildActivity(Activity::class.java).create().start()
        a.pause().stop()
        assertTrue(gate.isUnlocked(plan))
        b.resume().pause().stop()
        assertFalse(gate.isUnlocked(plan))
    }
}
