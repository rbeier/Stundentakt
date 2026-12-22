package de.stundentakt.system

import android.content.ComponentName
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Quelle für die Anzeige in der Übersicht (ENF-06, ONB-10, Plan 09).
 *
 * @property serviceEnabled Der Bedienungshilfen-Dienst ist in den Systemeinstellungen eingeschaltet.
 * @property serviceConnected Der Dienst ist verbunden, Ereignisse fließen. Nach einem Prozessabbruch
 *   kurz `false`, obwohl er eingeschaltet ist.
 * @property overlayPermissionGranted Anzeige über anderen Apps erlaubt (`SYSTEM_ALERT_WINDOW`).
 */
data class EnforcementStatus(
    val serviceEnabled: Boolean,
    val serviceConnected: Boolean,
    val overlayPermissionGranted: Boolean,
) {
    /** Es findet Durchsetzung statt (ENF-06). Ohne Overlay-Berechtigung nur mit Rückfallebene (ENF-18). */
    val enforcing: Boolean get() = serviceEnabled && serviceConnected
}

class EnforcementStatusMonitor(
    private val serviceEnabledProbe: () -> Boolean,
    private val overlayGrantedProbe: () -> Boolean,
) {
    private val connected = MutableStateFlow(false)
    private val _status = MutableStateFlow(read())

    /** Immer aktueller Status. `StateFlow` ist ein `Flow` und hat stets einen Startwert. */
    val status: StateFlow<EnforcementStatus> = _status

    /** Neu einlesen. Die Overlay-Berechtigung meldet das System nicht von selbst: Plan 09 ruft dies bei `onResume`. */
    fun refresh() {
        _status.value = read()
    }

    internal fun onServiceConnected(isConnected: Boolean) {
        connected.value = isConnected
        refresh()
    }

    private fun read() = EnforcementStatus(
        serviceEnabled = serviceEnabledProbe(),
        serviceConnected = connected.value,
        overlayPermissionGranted = overlayGrantedProbe(),
    )

    private val observing = AtomicBoolean(false)

    /** Hört auf das Ein-/Ausschalten des Dienstes in den Systemeinstellungen (Entzug soll sofort sichtbar sein). */
    fun observeSystemSettings(context: Context) {
        if (!observing.compareAndSet(false, true)) return
        val uri: Uri = Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        context.contentResolver.registerContentObserver(
            uri,
            false,
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) = refresh()
            },
        )
    }

    companion object {
        fun forContext(context: Context): EnforcementStatusMonitor {
            val app = context.applicationContext
            return EnforcementStatusMonitor(
                serviceEnabledProbe = { isServiceEnabled(app) },
                overlayGrantedProbe = { Settings.canDrawOverlays(app) },
            )
        }

        internal fun isServiceEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                ?: return false
            val ours = ComponentName(context, StundentaktAccessibilityService::class.java)
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == ours }
        }
    }
}
