package de.stundentakt.system

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.cash.turbine.test
import de.stundentakt.StundentaktApp
import de.stundentakt.data.DataWiper
import de.stundentakt.data.RoomPlanRepository
import de.stundentakt.data.SystemClock
import de.stundentakt.data.inMemoryDatabase
import de.stundentakt.data.newPlan
import de.stundentakt.data.segment
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Gerätenahe Prüfung der Systemanbindung (ADR-0013, Schicht "Integration"). Wo das System
 * asynchron antwortet (Broadcast-Zustellung, Dienstbindung), wird auf Zustand gewartet
 * (kurze Abfrage mit Obergrenze), nicht auf eine feste Zeit.
 */
@RunWith(AndroidJUnit4::class)
class SystemBindingDeviceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val container get() = (context.applicationContext as StundentaktApp).container

    private fun shell(command: String): String {
        // Ohne dieses Flag unterdrückt UiAutomation alle anderen Bedienungshilfen-Dienste (auch unseren).
        val automation = InstrumentationRegistry.getInstrumentation()
            .getUiAutomation(android.app.UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        val fd = automation.executeShellCommand(command)
        return android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).use { it.readBytes().decodeToString() }
    }

    private suspend fun waitUntil(what: String, diagnose: () -> String = { "" }, condition: suspend () -> Boolean) {
        try {
            withTimeout(20_000) { while (!condition()) delay(50) }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            throw AssertionError("Zeitüberschreitung: $what\n${diagnose()}")
        }
    }

    // --- Boot-Kennung (OPEN-03) ---------------------------------------------------------

    @Test
    fun bootCountIsAvailableOnTheDeviceSoNoFallbackIsNeeded() {
        val raw = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        assertTrue("Settings.Global.BOOT_COUNT liefert $raw", raw >= 0)
        val clock = SystemClock(context)
        assertEquals(raw.toString(), clock.bootId())
        assertEquals("stabil innerhalb eines Boots", clock.bootId(), clock.bootId())
        assertTrue(clock.monotonicMillis() > 0)
    }

    // --- "Alle Daten löschen" erreicht die Engine als PlansChanged ----------------------

    @Test
    fun planFlowEmitsEmptyListAfterWipeSoEngineReloads() = runBlocking {
        val db = inMemoryDatabase(context)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val file = File(context.cacheDir, "wipe-${UUID.randomUUID()}.preferences_pb")
        try {
            val store = PreferenceDataStoreFactory.create(scope = scope) { file }
            val plans = RoomPlanRepository(db.planDao())
            plans.upsert(newPlan())
            plans.observePlans().test {
                assertEquals(1, awaitItem().size)
                DataWiper(db, store).wipeAll()
                assertEquals(emptyList<Any>(), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        } finally {
            scope.cancel()
            file.delete()
            db.close()
        }
    }

    @Test
    fun wipeAllDataRebuildsRunningEngineWithEmptyPlans() = runBlocking {
        val c = container
        val planId = c.planRepository.upsert(newPlan(name = "Wipe-Test"))
        c.enforcement.start()
        withTimeout(20_000) { c.enforcement.restoredPlans.first { p -> p?.any { it.id == planId } == true } }

        c.wipeAllData()

        val after = withTimeout(20_000) { c.enforcement.restoredPlans.first { it != null && it.isEmpty() } }
        assertTrue(after!!.isEmpty())
        assertTrue(c.planRepository.observePlans().first().isEmpty())
    }

    // --- BOOT_COMPLETED ---------------------------------------------------------------------

    @Test
    fun bootReceiverIsRegisteredForBootCompletedButNotExported() {
        val resolved = context.packageManager.queryBroadcastReceivers(
            Intent(Intent.ACTION_BOOT_COMPLETED).setPackage(context.packageName),
            0,
        )
        val info = resolved.map { it.activityInfo }.single { it.name == BootReceiver::class.java.name }
        assertFalse("PRIV-16: nicht exportiert", info.exported)
    }

    /**
     * Ein Shell-Broadcast kann BOOT_COMPLETED nicht auslösen (geschützt, `uid=2000` wird abgelehnt);
     * deshalb ruft der Test den Empfänger direkt auf der Geräte-Laufzeit auf. Die Zustellung
     * durch das System wurde einmalig am Emulator mit `adb root` geprüft (siehe Plan 05).
     */
    @Test
    fun bootCompletedRestoresStateAndRunsRetention() = runBlocking {
        val c = container
        val planId = c.planRepository.upsert(newPlan(name = "Boot-Test"))
        try {
            val now = c.clock.wallClockMillis()
            val old = segment(planId, startWall = now - 48 * 3_600_000L, durationMillis = 60_000)
            c.usageRepository.append(old)
            assertEquals(1, c.usageRepository.segmentsBetween(planId, old.startWallMillis - 1, old.endWallMillis + 1).size)

            BootReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))

            waitUntil("Aufbewahrungslöschung") {
                c.usageRepository.segmentsBetween(planId, old.startWallMillis - 1, old.endWallMillis + 1).isEmpty()
            }
            assertTrue(c.enforcement.isStarted)
            val restored = withTimeout(20_000) { c.enforcement.restoredPlans.first { p -> p?.any { it.id == planId } == true } }
            assertTrue(restored!!.any { it.name == "Boot-Test" })
        } finally {
            c.planRepository.delete(planId)
        }
    }

    // --- Dienst bindet sich und meldet sich ab --------------------------------------------

    @Test
    fun serviceBindsWhenEnabledAndReportsStatusUntilDisabled() = runBlocking {
        val resolver = context.contentResolver
        val previous = Settings.Secure.getString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        val component = "${context.packageName}/${StundentaktAccessibilityService::class.java.name}"
        val monitor = container.statusMonitor
        try {
            shell("settings put secure enabled_accessibility_services $component")
            shell("settings put secure accessibility_enabled 1")
            waitUntil("Dienst gebunden", { shell("dumpsys accessibility").take(3000) + "\nstatus=" + monitor.status.value }) { monitor.status.value.serviceConnected }
            assertTrue(monitor.status.value.serviceEnabled)
            assertTrue(monitor.status.value.enforcing)
            assertTrue("Laufzeit durch den Dienst gestartet", container.enforcement.isStarted)
        } finally {
            if (previous.isNullOrEmpty()) {
                shell("settings delete secure enabled_accessibility_services")
            } else {
                shell("settings put secure enabled_accessibility_services $previous")
            }
        }
        waitUntil("Dienst getrennt") { !monitor.status.value.serviceConnected }
        assertFalse(monitor.status.value.serviceEnabled)
    }
}
