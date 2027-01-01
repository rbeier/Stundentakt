package de.stundentakt.system

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import de.stundentakt.StundentaktApp
import de.stundentakt.enforcement.EnforcementEvent

/**
 * Der einzige Draht zum System (ENF-01). Er erhält ausschließlich `typeWindowStateChanged`
 * (siehe `res/xml/accessibility_service_config.xml`), liest nie Fensterinhalte und trifft keine
 * Entscheidung: Ereignisse werden gefiltert und an die Engine weitergereicht ([EnforcementRuntime]).
 *
 * Bildschirm- und Zeitereignisse registriert der Dienst zur Laufzeit selbst, solange er verbunden
 * ist. Er läuft ohnehin durchgehend, und Manifest-Empfänger gibt es für SCREEN_ON/OFF nicht.
 */
class StundentaktAccessibilityService : AccessibilityService() {
    private val container get() = (application as StundentaktApp).container
    private var receiver: SystemEventReceiver? = null
    private var filter: ForegroundEventFilter? = null
    private var imeCache: Set<String> = emptySet()
    private var imeCacheAtMillis = Long.MIN_VALUE
    @Volatile
    private var lastScreenUnlocked: Boolean? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        attach()
    }

    /** Eigentliche Anbindung; `internal`, damit Robolectric-Tests sie ohne System-Bindung aufrufen können. */
    internal fun attach() {
        val c = container
        filter = ForegroundEventFilter(packageName, ::inputMethodPackages)
        c.enforcement.start()
        if (receiver == null) {
            receiver = SystemEventReceiver(::screenOnUnlocked) { event ->
                when (event) {
                    EnforcementEvent.ScreenOff -> lastScreenUnlocked = false
                    EnforcementEvent.ScreenUnlocked -> lastScreenUnlocked = true
                    else -> Unit
                }
                c.enforcement.post(event)
            }.also {
                SystemBroadcasts.register(this, it)
            }
        }
        c.systemActions.attach { navigateHome() }
        c.statusMonitor.onServiceConnected(true)
        // Prozess war evtl. schon da (Dienst neu gebunden): aktuellen Bildschirmzustand nachreichen.
        lastScreenUnlocked = screenOnUnlocked()
        c.enforcement.syncScreenState()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val decision = filter?.evaluate(event.packageName, event.className) ?: return
        if (decision is ForegroundDecision.Forward) {
            // Absicherung, falls USER_PRESENT verspätet ankommt oder vom System ausgelassen wird:
            // ein echtes App-Fenster bei entsperrtem Bildschirm heilt den Sperrzustand sofort.
            if (lastScreenUnlocked != true && screenOnUnlocked()) {
                lastScreenUnlocked = true
                container.enforcement.post(EnforcementEvent.ScreenUnlocked)
            }
            container.enforcement.post(EnforcementEvent.ForegroundChanged(decision.pkg))
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        detach()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        detach()
        super.onDestroy()
    }

    internal fun detach() {
        receiver?.let { runCatching { unregisterReceiver(it) } }
        receiver = null
        lastScreenUnlocked = null
        container.systemActions.detach()
        container.statusMonitor.onServiceConnected(false)
    }

    /**
     * Wechselt zum Startbildschirm ohne Nutzer-Verlassenssignal (`FLAG_ACTIVITY_NO_USER_ACTION`).
     * `GLOBAL_ACTION_HOME` simuliert die Home-Taste und löst bei Medien-Apps wie YouTube (Shorts)
     * Bild-in-Bild (PiP) statt `onStop()` aus; `FLAG_ACTIVITY_NO_USER_ACTION` unterdrückt sowohl
     * `onUserLeaveHint()` als auch Auto-PiP ab Android 12 (ADR-0015). Schlägt der Intent-Start
     * fehl, bleibt `GLOBAL_ACTION_HOME` die Rückfallebene.
     */
    internal fun navigateHome(launch: (Intent) -> Unit = ::startActivity): Boolean =
        try {
            launch(homeIntent())
            true
        } catch (_: RuntimeException) {
            performGlobalAction(GLOBAL_ACTION_HOME)
        }

    private fun screenOnUnlocked(): Boolean = isScreenUnlocked(this)

    /** Eingabemethoden ändern sich selten; ein Binder-Aufruf je Ereignis wäre Verschwendung. */
    private fun inputMethodPackages(): Set<String> {
        val now = container.clock.monotonicMillis()
        if (now - imeCacheAtMillis > IME_CACHE_MILLIS || imeCacheAtMillis > now) {
            val imm = getSystemService(InputMethodManager::class.java)
            imeCache = imm?.enabledInputMethodList?.map { it.packageName }?.toSet().orEmpty()
            imeCacheAtMillis = now
        }
        return imeCache
    }

    companion object {
        private const val IME_CACHE_MILLIS = 60_000L

        internal fun homeIntent(): Intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
        }

        /** Bildschirm interaktiv und keine Sperre aktiv (auch für Geräte ganz ohne Sperrbildschirm). */
        fun isScreenUnlocked(context: Context): Boolean {
            val power = context.getSystemService(PowerManager::class.java)
            val keyguard = context.getSystemService(KeyguardManager::class.java)
            return power?.isInteractive == true && keyguard?.isKeyguardLocked == false
        }
    }
}
