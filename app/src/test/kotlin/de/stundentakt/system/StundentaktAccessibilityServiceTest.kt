package de.stundentakt.system

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.domain.PackageName
import de.stundentakt.enforcement.EnforcementEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Ereignisfolgen auf dem Dienst erzeugen die erwarteten Engine-Ereignisse (Plan 05, Tests). */
@RunWith(AndroidJUnit4::class)
@Config(application = SystemTestApp::class)
class StundentaktAccessibilityServiceTest {
    private val app = ApplicationProvider.getApplicationContext<SystemTestApp>()
    private val c get() = app.testContainer
    private lateinit var service: StundentaktAccessibilityService

    @Before
    fun setUp() {
        service = Robolectric.buildService(StundentaktAccessibilityService::class.java).create().get()
        service.attach()
        c.engine.events.clear()
    }

    @Suppress("DEPRECATION")
    private fun windowEvent(pkg: String?, cls: String?, type: Int = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
        val e = AccessibilityEvent.obtain(type)
        e.packageName = pkg
        e.className = cls
        service.onAccessibilityEvent(e)
    }

    private fun broadcast(action: String) {
        app.sendBroadcast(Intent(action))
        shadowOf(Looper.getMainLooper()).idle()
    }

    private val events get() = c.engine.events

    @Test
    fun attachStartsEngineWithPlansAndScreenState() {
        // Neuer Container-Zustand: attach() wurde in setUp() aufgerufen, danach geleert; also erneut.
        c.engine.events.clear()
        service.attach()
        assertTrue(events.any { it is EnforcementEvent.PlansChanged } || c.enforcement.restoredPlans.value != null)
        assertTrue(events.contains(EnforcementEvent.ScreenUnlocked))
    }

    @Test
    fun windowStateChangesBecomeForegroundChanged() {
        windowEvent("com.instagram.android", "com.instagram.MainActivity")
        windowEvent("com.example.b", "B")
        assertEquals(
            listOf(
                EnforcementEvent.ForegroundChanged(PackageName("com.instagram.android")),
                EnforcementEvent.ForegroundChanged(PackageName("com.example.b")),
            ),
            events,
        )
    }

    @Test
    fun systemWindowsProduceNoForegroundChanged() {
        windowEvent("com.android.systemui", "android.widget.FrameLayout")
        windowEvent("com.google.android.permissioncontroller", "GrantPermissionsActivity")
        windowEvent("org.some.keyboard", "android.inputmethodservice.SoftInputWindow")
        windowEvent("android", "android.app.AlertDialog")
        windowEvent(null, null)
        assertEquals(emptyList<EnforcementEvent>(), events)
    }

    @Test
    fun otherEventTypesAreIgnored() {
        windowEvent("com.example.a", "A", type = AccessibilityEvent.TYPE_VIEW_CLICKED)
        windowEvent("com.example.a", "A", type = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        assertEquals(emptyList<EnforcementEvent>(), events)
    }

    @Test
    fun ownActivityIsReportedAsNoMonitoredApp() {
        windowEvent(app.packageName, "de.stundentakt.ui.MainActivity")
        assertEquals(listOf(EnforcementEvent.ForegroundChanged(null)), events)
    }

    @Test
    fun screenAndTimeBroadcastsArrive() {
        broadcast(Intent.ACTION_SCREEN_OFF)
        broadcast(Intent.ACTION_USER_PRESENT)
        broadcast(Intent.ACTION_TIME_CHANGED)
        broadcast(Intent.ACTION_TIMEZONE_CHANGED)
        assertEquals(
            listOf(
                EnforcementEvent.ScreenOff,
                EnforcementEvent.ScreenUnlocked,
                EnforcementEvent.TimeChanged,
                EnforcementEvent.TimeChanged,
            ),
            events,
        )
    }

    @Test
    fun screenOnCountsOnlyWithoutKeyguard() {
        val keyguard = app.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        shadowOf(keyguard).setKeyguardLocked(true)
        broadcast(Intent.ACTION_SCREEN_ON)
        assertEquals("gesperrt: kein Verbrauch (MEAS-01)", emptyList<EnforcementEvent>(), events)

        shadowOf(keyguard).setKeyguardLocked(false)
        broadcast(Intent.ACTION_SCREEN_ON)
        assertEquals(listOf(EnforcementEvent.ScreenUnlocked), events)
    }

    @Test
    fun detachUnregistersReceiversAndReportsDisconnected() {
        assertTrue(c.statusMonitor.status.value.serviceConnected)
        service.detach()
        assertFalse(c.statusMonitor.status.value.serviceConnected)
        broadcast(Intent.ACTION_SCREEN_OFF)
        assertEquals(emptyList<EnforcementEvent>(), events)
    }

    @Test
    fun attachRegistersHomeIntentWithoutUserActionToPreventPip() {
        assertTrue(c.systemActions.goHome())
        val started = shadowOf(service).nextStartedActivity
        assertNotNull("Home-Wechsel muss per Intent erfolgen, nicht direkt per GLOBAL_ACTION_HOME", started)
        assertEquals(Intent.ACTION_MAIN, started.action)
        assertTrue(started.hasCategory(Intent.CATEGORY_HOME))
        assertTrue(started.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertTrue(
            "FLAG_ACTIVITY_NO_USER_ACTION verhindert Bild-in-Bild (PiP) z. B. bei YouTube Shorts",
            started.flags and Intent.FLAG_ACTIVITY_NO_USER_ACTION != 0,
        )
        assertEquals(
            0,
            shadowOf(service).globalActionsPerformed.count { it == AccessibilityService.GLOBAL_ACTION_HOME },
        )
        service.detach()
        assertFalse(c.systemActions.goHome())
    }

    @Test
    fun homeActionFallsBackToGlobalHomeWhenStartActivityFails() {
        var capturedIntent: Intent? = null
        val ok = service.navigateHome { intent ->
            capturedIntent = intent
            throw ActivityNotFoundException("kein Launcher")
        }
        assertTrue(ok)
        assertNotNull(capturedIntent)
        assertEquals(
            1,
            shadowOf(service).globalActionsPerformed.count { it == AccessibilityService.GLOBAL_ACTION_HOME },
        )
    }

    @Test
    @Config(sdk = [34])
    fun systemBroadcastsRegisterAsExportedSoSystemUiUserPresentIsDelivered() {
        var capturedFlags: Int? = null
        val spyContext = object : android.content.ContextWrapper(app) {
            override fun registerReceiver(
                receiver: android.content.BroadcastReceiver?,
                filter: android.content.IntentFilter?,
                flags: Int,
            ): Intent? {
                capturedFlags = flags
                return null
            }
        }
        val dummy = SystemEventReceiver({ true }, {})
        SystemBroadcasts.register(spyContext, dummy)
        assertEquals(Context.RECEIVER_EXPORTED, capturedFlags)
    }

    @Test
    fun foregroundEventRecoversUnlockedStateWhenUserPresentWasMissed() {
        val keyguard = app.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        shadowOf(keyguard).setKeyguardLocked(true)
        broadcast(Intent.ACTION_SCREEN_OFF)
        events.clear()

        // Nutzer entsperrt, aber USER_PRESENT bleibt aus oder kommt verspätet.
        shadowOf(keyguard).setKeyguardLocked(false)
        windowEvent("com.instagram.android", "com.instagram.mainactivity.InstagramMainActivity")

        assertEquals(
            listOf(
                EnforcementEvent.ScreenUnlocked,
                EnforcementEvent.ForegroundChanged(PackageName("com.instagram.android")),
            ),
            events,
        )
    }

    @Test
    fun foregroundEventDoesNotUnlockWhileKeyguardIsStillLocked() {
        val keyguard = app.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        shadowOf(keyguard).setKeyguardLocked(true)
        broadcast(Intent.ACTION_SCREEN_OFF)
        events.clear()

        windowEvent("com.instagram.android", "com.instagram.mainactivity.InstagramMainActivity")

        assertEquals(
            listOf(EnforcementEvent.ForegroundChanged(PackageName("com.instagram.android"))),
            events,
        )
    }
}
