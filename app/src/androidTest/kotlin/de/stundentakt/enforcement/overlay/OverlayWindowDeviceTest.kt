package de.stundentakt.enforcement.overlay

import android.content.Context
import android.media.AudioManager
import android.os.ParcelFileDescriptor
import android.provider.Settings
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.domain.Clock
import de.stundentakt.domain.PlanId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.FileInputStream
import java.time.ZoneId

/**
 * Overlay gegen den echten `WindowManager` des Emulators. Die Overlay-Berechtigung wird per
 * `appops` erteilt bzw. entzogen (Shell-Identität der Instrumentierung, keine Manifest-Änderung).
 * Kein `Thread.sleep`: gewartet wird auf Zustand (Anhängen, Zeichnen) mit Frist.
 */
@RunWith(AndroidJUnit4::class)
class OverlayWindowDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext

    private class CountingHost(private val inner: WindowHost) : WindowHost {
        var adds = 0
        var removes = 0
        var last: View? = null
        override fun add(view: View, params: WindowManager.LayoutParams) {
            inner.add(view, params)
            adds++
            last = view
        }
        override fun remove(view: View) {
            inner.remove(view)
            removes++
        }
    }

    private object DeviceClock : Clock {
        override fun wallClockMillis() = System.currentTimeMillis()
        override fun monotonicMillis() = android.os.SystemClock.elapsedRealtime()
        override fun zone(): ZoneId = ZoneId.systemDefault()
        override fun bootId() = "device-test"
    }

    private val host = CountingHost(AndroidWindowHost(context.getSystemService(WindowManager::class.java)))
    private var homeCalls = 0
    private lateinit var presenter: OverlayBlockPresenter

    private fun shell(cmd: String): String {
        val fd: ParcelFileDescriptor = instrumentation.uiAutomation.executeShellCommand(cmd)
        return FileInputStream(fd.fileDescriptor).bufferedReader().use { it.readText() }
    }

    private fun setOverlayPermission(allowed: Boolean) {
        shell("appops set ${context.packageName} SYSTEM_ALERT_WINDOW ${if (allowed) "allow" else "deny"}")
        waitUntil("Berechtigung $allowed") { Settings.canDrawOverlays(context) == allowed }
    }

    private fun waitUntil(what: String, timeoutMillis: Long = 5_000, condition: () -> Boolean) {
        val deadline = android.os.SystemClock.elapsedRealtime() + timeoutMillis
        while (!condition()) {
            check(android.os.SystemClock.elapsedRealtime() < deadline) { "Zeitüberschreitung: $what" }
            instrumentation.waitForIdleSync()
        }
    }

    private fun onMain(block: () -> Unit) = instrumentation.runOnMainSync(block)

    private fun windowsWithOurTitle() = shell("dumpsys window windows").lines()
        .count { it.contains(OverlayWindowParams.BLOCK_TITLE) && it.contains("Window{") }

    @Before
    fun setUp() {
        setOverlayPermission(true)
        onMain {
            presenter = OverlayBlockPresenter(
                context = context,
                clock = DeviceClock,
                windows = host,
                canDrawOverlays = { Settings.canDrawOverlays(context) },
                goHome = { homeCalls++; true },
                callState = AudioModeCallState(context.getSystemService(AudioManager::class.java), context.mainExecutor),
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
            )
        }
    }

    @After
    fun tearDown() {
        onMain { presenter.hideBlock() }
        setOverlayPermission(true)
    }

    private fun show() = onMain { presenter.showBlock(PlanId(1), "Abends", null, 600) }

    @Test
    fun overlayIsAttachedComposedAndLeavesStatusBarFree() {
        val started = android.os.SystemClock.elapsedRealtime()
        show()
        val root = host.last!!
        waitUntil("Overlay gezeichnet") {
            root.isAttachedToWindow && root.width > 0 && (root as ViewGroup).getChildAt(0).let { it is ViewGroup && it.childCount > 0 }
        }
        val shownAfter = android.os.SystemClock.elapsedRealtime() - started
        val loc = IntArray(2)
        root.getLocationOnScreen(loc)
        // Das ATD-Emulator-Image hat keine Statusleiste (SystemUI-Inset 0): die Positionsprüfung gilt nur,
        // wenn das Fenster überhaupt eine Statusleiste meldet. Auf einem echten Gerät manuell prüfen (Plan 10).
        val statusBar = root.rootWindowInsets?.getInsets(android.view.WindowInsets.Type.statusBars())?.top ?: 0
        println("OVERLAY-MESSUNG: Statusleiste=$statusBar, y=${loc[1]}")
        if (statusBar > 0) assertTrue("Overlay beginnt bei y=${loc[1]}, Statusleiste ist $statusBar hoch", loc[1] >= statusBar)
        assertTrue("Overlay ist leer", root.width > 0 && root.height > 0)
        println("OVERLAY-LATENZ: sichtbar nach ${shownAfter} ms; Position y=${loc[1]}, ${root.width}x${root.height}, Statusleiste=$statusBar")
        assertTrue("sichtbar nach ${shownAfter} ms (ENF-05: < 1000)", shownAfter < 1000)
        assertEquals(1, windowsWithOurTitle())
    }

    @Test
    fun backKeyGoesHomeOnceAndRemovesWindow() {
        show()
        val root = host.last!!
        waitUntil("angehängt") { root.isAttachedToWindow }
        onMain {
            root.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK))
            root.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK))
        }
        assertEquals(1, homeCalls)
        waitUntil("Fenster entfernt") { windowsWithOurTitle() == 0 }
        assertFalse(root.isAttachedToWindow)
    }

    @Test
    fun manyOpenCloseCyclesLeaveNoWindowAtTheWindowManager() {
        repeat(30) {
            show()
            show()
            onMain { presenter.hideBlock() }
        }
        assertEquals(30, host.adds)
        assertEquals(30, host.removes)
        waitUntil("keine Fenster übrig") { windowsWithOurTitle() == 0 }
    }

    @Test
    fun withoutOverlayPermissionNoWindowAndFallbackGoesHome() {
        setOverlayPermission(false)
        show()
        assertEquals(0, host.adds)
        assertEquals(1, homeCalls)
        assertEquals(0, windowsWithOurTitle())
    }

    @Test
    fun warningBannerVanishesByItself() {
        onMain { presenter.showWarning(PlanId(1), 60) }
        val root = host.last!!
        waitUntil("Banner angehängt") { root.isAttachedToWindow }
        waitUntil("Banner nach 4 s weg", timeoutMillis = 8_000) { host.removes == 1 }
        assertTrue(host.adds == 1)
    }
}
