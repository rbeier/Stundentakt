package de.stundentakt.system

import de.stundentakt.domain.PlanId

/**
 * Schmale Schnittstelle zwischen Systemanbindung (Plan 05) und Overlay (Plan 06).
 * Plan 06 implementiert sie; Plan 05 reicht nur die Aktionen der Engine weiter.
 *
 * Alle Methoden werden auf dem Hauptthread aufgerufen (WindowManager verlangt das) und
 * sind idempotent zu behandeln: `hideBlock()` ohne sichtbares Overlay ist kein Fehler,
 * ein zweites `showBlock(...)` aktualisiert das vorhandene Overlay.
 */
interface BlockPresenter {
    fun showBlock(planId: PlanId, planName: String, resetAtWallMillis: Long?, nextFreeInSeconds: Int?)
    fun hideBlock()
    fun showWarning(planId: PlanId, secondsLeft: Int)
}

/** Platzhalter bis Plan 06: zeigt nichts an. */
object NoopBlockPresenter : BlockPresenter {
    override fun showBlock(planId: PlanId, planName: String, resetAtWallMillis: Long?, nextFreeInSeconds: Int?) = Unit
    override fun hideBlock() = Unit
    override fun showWarning(planId: PlanId, secondsLeft: Int) = Unit
}
