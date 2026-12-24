package de.stundentakt.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import de.stundentakt.enforcement.EnforcementEvent

/**
 * Systemereignisse zur Laufzeit (ENF-04, ROB-11). Diese Intents lassen sich zum Teil gar nicht
 * im Manifest abonnieren (SCREEN_ON/OFF, USER_PRESENT); zur Laufzeit registriert entstehen
 * ausserdem keine exportierten Komponenten (PRIV-16).
 */
object SystemBroadcasts {
    val ACTIONS = listOf(
        Intent.ACTION_SCREEN_OFF,
        Intent.ACTION_SCREEN_ON,
        Intent.ACTION_USER_PRESENT,
        Intent.ACTION_TIME_CHANGED,
        Intent.ACTION_TIMEZONE_CHANGED,
    )

    /**
     * Übersetzt eine Aktion in ein Engine-Ereignis. `SCREEN_ON` hat keines: der Vertrag kennt nur
     * "entsperrt"; Bildschirm an mit Sperre darf nicht zählen (MEAS-01). Bei Geräten ohne Sperre
     * entscheidet [screenOnUnlocked].
     */
    fun toEvent(action: String?, screenOnUnlocked: () -> Boolean): EnforcementEvent? = when (action) {
        Intent.ACTION_SCREEN_OFF -> EnforcementEvent.ScreenOff
        Intent.ACTION_USER_PRESENT -> EnforcementEvent.ScreenUnlocked
        Intent.ACTION_SCREEN_ON -> if (screenOnUnlocked()) EnforcementEvent.ScreenUnlocked else null
        Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> EnforcementEvent.TimeChanged
        else -> null
    }

    /**
     * Registriert [receiver] für alle [ACTIONS]. Ab API 33 mit `RECEIVER_EXPORTED`:
     * `ACTION_USER_PRESENT` wird von `com.android.systemui` (eigene UID, nicht `system`/UID 1000)
     * gesendet und wird bei `RECEIVER_NOT_EXPORTED` ab Android 14+ still verworfen, sodass die
     * Engine nach dem Sperren dauerhaft im Zustand `ScreenOff` hängen bliebe. Alle fünf Aktionen
     * sind geschützte System-Broadcasts (`<protected-broadcast>`), Fremd-Apps können sie nicht
     * auslösen. Auf API 31/32 bewusst die einfache Variante ohne `ContextCompat` (vermeidet die
     * nicht gelistete Berechtigung `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`).
     */
    fun register(context: Context, receiver: BroadcastReceiver) {
        val filter = IntentFilter().apply { ACTIONS.forEach(::addAction) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
    }
}

/** Dynamischer Empfänger; die Übersetzung steckt in [SystemBroadcasts.toEvent]. */
class SystemEventReceiver(
    private val screenOnUnlocked: () -> Boolean,
    private val post: (EnforcementEvent) -> Unit,
) : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        SystemBroadcasts.toEvent(intent.action, screenOnUnlocked)?.let(post)
    }
}
