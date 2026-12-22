package de.stundentakt.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import de.stundentakt.StundentaktApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * `BOOT_COMPLETED` (ROB-01, PRIV-21): Android startet aktivierte Bedienungshilfen-Dienste selbst;
 * dieser Empfänger ergänzt das, statt sich allein darauf zu verlassen. Er startet den Prozess
 * (damit `StundentaktApp` läuft), lädt Engine und Pläne aus der Datenbank und stößt die
 * Aufbewahrungslöschung an.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val container = (context.applicationContext as StundentaktApp).container
        container.enforcement.start()
        // Der Prozess lebt nach onReceive nicht unbedingt weiter: goAsync hält ihn bis zum Ende der Löschung.
        val pending: PendingResult? = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                container.retentionCleaner.run()
            } catch (_: Exception) {
                // Die stündliche Löschung holt es nach; keine Log-Ausgabe (PRIV-14).
            } finally {
                pending?.finish()
            }
        }
    }
}
