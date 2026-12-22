package de.stundentakt.system

import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.data.RetentionCleaner
import de.stundentakt.enforcement.EnforcementEvent
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** ROB-01, PRIV-21: der Boot-Empfänger stellt den Zustand wieder her und stößt die Aufbewahrung an. */
@RunWith(AndroidJUnit4::class)
@Config(application = SystemTestApp::class)
class BootReceiverTest {
    private val app = ApplicationProvider.getApplicationContext<SystemTestApp>()
    private val c get() = app.testContainer

    private fun send(action: String) {
        app.sendBroadcast(Intent(action).setPackage(app.packageName))
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun bootCompletedStartsEngineAndRunsRetention() = runBlocking {
        c.usage.awaitPrunes(1) // Aufbewahrung beim App-Start (StundentaktApp.onCreate)
        val before = synchronized(c.usage.cutoffs) { c.usage.cutoffs.size }

        send(Intent.ACTION_BOOT_COMPLETED)

        c.usage.awaitPrunes(before + 1)
        val cutoff = synchronized(c.usage.cutoffs) { c.usage.cutoffs.last() }
        assertTrue("Schwelle = jetzt - 24 h", cutoff <= c.clock.wallClockMillis() - RetentionCleaner.RETENTION_MILLIS)
        assertEquals(listOf(de.stundentakt.domain.plan(id = 1)), c.enforcement.restoredPlans.value)
        assertTrue(c.engine.events.any { it is EnforcementEvent.PlansChanged })
    }

    @Test
    fun otherActionsDoNothing() = runBlocking {
        c.usage.awaitPrunes(1)
        send(Intent.ACTION_TIME_CHANGED)
        assertEquals(null, c.enforcement.restoredPlans.value)
    }
}
