package de.stundentakt.ui.friction

import de.stundentakt.domain.PlanId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Art der geschützten Aktion für kontextbezogene Texte und Schaltflächen im Reibungstor (UI-41).
 */
enum class FrictionAction {
    PAUSE,
    RESUME,
    SAVE,
    DELETE,
    EDIT_OPEN,
    GENERIC,
}

/**
 * Was der Reibungsbildschirm anzeigt. [description] ist die geplante Änderung im Klartext
 * (UI-41), von der aufrufenden Stelle formuliert - ein Planname, nie ein Begründungstext.
 * [planName] und [action] ermöglichen die zweizeilige Darstellung mit aktionsspezifischer
 * Erklärung und Bestätigungs-Schaltfläche.
 */
data class FrictionRequest(
    val planId: PlanId?,
    val description: String,
    val planName: String? = null,
    val action: FrictionAction = FrictionAction.GENERIC,
)

/**
 * Für ViewModels (Plan 08/09): führt einen Schreibzugriff aus und holt bei Bedarf das Tor.
 *
 * ```
 * coordinator.guarded(FrictionRequest(plan.id, "Plan ‚X' wird pausiert")) { gatedPlans.upsert(paused) }
 * ```
 * Der Block läuft gegen die gesperrten Repositories ([GatedPlanRepository], [GatedSettingsRepository]).
 * Wirft er [FrictionRequiredException], erscheint der Bildschirm ([pending]); nach bestandener
 * Reibung wird der Block genau einmal wiederholt. Bei Abbruch liefert der Aufruf `null` und der
 * Aufrufer ändert nichts an seinem Entwurf (FRI-34). Es wird nicht gezählt, wie oft das passiert (PRIV-23).
 */
class FrictionCoordinator {
    private val mutex = Mutex()
    private val _pending = MutableStateFlow<FrictionRequest?>(null)
    private var outcome: CompletableDeferred<Boolean>? = null

    /** Gibt es etwas anzuzeigen, zeigt der Host den Bildschirm. */
    val pending: StateFlow<FrictionRequest?> get() = _pending

    suspend fun <T> guarded(request: FrictionRequest, block: suspend () -> T): T? = mutex.withLock {
        try {
            return@withLock block()
        } catch (_: FrictionRequiredException) {
            // weiter mit dem Tor
        }
        val result = CompletableDeferred<Boolean>()
        outcome = result
        _pending.value = request
        val passed = try {
            result.await()
        } finally {
            _pending.value = null
            outcome = null
        }
        if (passed) block() else null
    }

    /**
     * Stellt sicher, dass das Freigabefenster für [request] offen ist (z. B. beim direkten
     * Einsprung aus dem Blockier-Overlay, FRI-07). Gibt `true` zurück, wenn das Fenster offen ist
     * bzw. die Reibung bestanden wurde und [gate] die Freigabe hält.
     */
    suspend fun ensureUnlocked(request: FrictionRequest, gate: FrictionGate): Boolean = mutex.withLock {
        if (gate.isUnlocked(request.planId)) return@withLock true
        val result = CompletableDeferred<Boolean>()
        outcome = result
        _pending.value = request
        val passed = try {
            result.await()
        } finally {
            _pending.value = null
            outcome = null
        }
        passed && gate.isUnlocked(request.planId)
    }

    /** Vom Host aufzurufen, nachdem der Bildschirm `gate.grant` ausgeführt hat. */
    fun onPassed() {
        outcome?.complete(true)
    }

    fun onCancelled() {
        outcome?.complete(false)
    }
}
