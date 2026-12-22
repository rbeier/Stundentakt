package de.stundentakt.ui.friction

import de.stundentakt.domain.Clock
import de.stundentakt.domain.PlanId

/**
 * Schnittstellenvertrag "Reibung" aus docs/plans/README.md - unverändert übernommen.
 * Plan 08 und 09 rufen ihn im ViewModel auf, bevor sie schreiben.
 */
interface FrictionGate {
    /** true, solange das Freigabefenster für diesen Plan offen ist. */
    fun isUnlocked(planId: PlanId?): Boolean

    /** Nach bestandener Reibung aufzurufen. planId == null für Einstellungen. */
    fun grant(planId: PlanId?)

    /** Bei Hintergrund oder Bildschirm aus aufzurufen. */
    fun revokeAll()
}

/**
 * Freigabefenster je Plan (FRI-30, FRI-31). Der Ablaufzeitpunkt steht als **monotoner** Zeitpunkt
 * im Speicher (nicht als Wanduhrzeit): Umstellen der Systemuhr verlängert oder verkürzt das Fenster
 * nicht (ADR-0008). Es gibt keine Persistenz - ein Prozessende beendet das Fenster (FRI-32).
 *
 * [windowSeconds] liefert die aktuelle `Settings.unlockWindowSeconds` zum Zeitpunkt des [grant].
 */
class TimedFrictionGate(
    private val clock: Clock,
    private val windowSeconds: () -> Int,
) : FrictionGate {
    private val lock = Any()
    private val expiresAtMonotonic = HashMap<PlanId?, Long>()

    override fun isUnlocked(planId: PlanId?): Boolean = remainingMillis(planId) > 0

    override fun grant(planId: PlanId?) {
        val millis = windowSeconds().coerceAtLeast(0) * 1000L
        synchronized(lock) { expiresAtMonotonic[planId] = clock.monotonicMillis() + millis }
    }

    override fun revokeAll() {
        synchronized(lock) { expiresAtMonotonic.clear() }
    }

    /** Verbleibende Dauer des Fensters (FRI-33); 0, wenn keines offen ist. */
    fun remainingMillis(planId: PlanId?): Long = synchronized(lock) {
        val expiry = expiresAtMonotonic[planId] ?: return 0L
        val left = expiry - clock.monotonicMillis()
        if (left <= 0) {
            expiresAtMonotonic.remove(planId)
            0L
        } else {
            left
        }
    }
}
