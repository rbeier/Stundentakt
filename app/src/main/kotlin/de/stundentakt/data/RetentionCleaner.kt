package de.stundentakt.data

import de.stundentakt.domain.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * PRIV-21: löscht Segmente älter als 24 h. Es läuft kein Hintergrunddienst; stattdessen
 * wird [run] an drei Stellen angestoßen:
 *  - App-Start und stündlich im Betrieb: [runPeriodically], gestartet von `StundentaktApp`;
 *  - Systemstart: der Boot-Empfänger (Plan 05) ruft [run] auf.
 */
class RetentionCleaner(
    private val usage: UsageRepository,
    private val clock: Clock,
) {
    /** Löscht und liefert die Zahl gelöschter Segmente. */
    suspend fun run(): Int = usage.pruneOlderThan(clock.wallClockMillis() - RETENTION_MILLIS)

    /** Sofort, dann stündlich, bis der Aufrufer abbricht. Ein Fehlschlag beendet die Schleife nicht. */
    suspend fun runPeriodically(): Nothing {
        while (true) {
            try {
                run()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Nächster Versuch in einer Stunde; Log-Ausgaben vermeiden wir (PRIV-14).
            }
            delay(INTERVAL_MILLIS)
        }
    }

    companion object {
        const val RETENTION_MILLIS = 24L * 60 * 60 * 1000
        const val INTERVAL_MILLIS = 60L * 60 * 1000
    }
}
