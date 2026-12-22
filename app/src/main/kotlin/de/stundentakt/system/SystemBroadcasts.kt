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
     * Registriert [receiver] für alle [ACTIONS]. Ab API 33 mit `RECEIVER_NOT_EXPORTED`. Auf API 31/32
     * bewusst die einfache Variante: `ContextCompat.registerReceiver` würde dort eine
     * selbstdeklarierte Berechtigung ins Manifest eintragen, die nicht auf der Positivliste steht.
     * System-Broadcasts erreichen auch einen nicht exportierten Empfänger.
     */
    fun register(context: Context, receiver: BroadcastReceiver) {
        val filter = IntentFilter().apply { ACTIONS.forEach(::addAction) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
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
