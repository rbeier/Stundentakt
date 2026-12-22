package de.stundentakt.ui.friction

import de.stundentakt.data.PlanRepository
import de.stundentakt.data.Settings
import de.stundentakt.data.SettingsRepository
import de.stundentakt.domain.Plan
import de.stundentakt.domain.PlanId
import kotlinx.coroutines.flow.Flow

/**
 * Ein Schreibzugriff brauchte das Reibungstor, das Freigabefenster war aber nicht offen.
 * Enthält bewusst nur die Plan-ID, nie Text.
 */
class FrictionRequiredException(val planId: PlanId?) : RuntimeException("Reibungstor nötig")

/**
 * Schreibpfade auf **bestehende** Pläne (FRI-01, FRI-02, PLAN-04): Aktualisieren und Löschen laufen
 * nur bei offenem Freigabefenster dieses Plans durch. Anlegen (`PlanId(0)`, FRI-03) ist frei.
 * Die Prüfung sitzt damit unterhalb der Oberfläche und lässt sich von keinem Bildschirm umgehen.
 */
class GatedPlanRepository(
    private val delegate: PlanRepository,
    private val gate: FrictionGate,
) : PlanRepository {
    override fun observePlans(): Flow<List<Plan>> = delegate.observePlans()

    override suspend fun plan(id: PlanId): Plan? = delegate.plan(id)

    override suspend fun upsert(plan: Plan): PlanId {
        if (plan.id != NEW_PLAN) requireUnlocked(plan.id)
        return delegate.upsert(plan)
    }

    override suspend fun delete(id: PlanId) {
        requireUnlocked(id)
        delegate.delete(id)
    }

    private fun requireUnlocked(id: PlanId) {
        if (!gate.isUnlocked(id)) throw FrictionRequiredException(id)
    }

    companion object {
        /** Vertrag von `PlanRepository.upsert`: ID 0 legt einen neuen Plan an. */
        val NEW_PLAN = PlanId(0)
    }
}

/** FRI-04/FRI-05: welche Änderung der Einstellungen durch das Tor muss. */
object SettingsChangePolicy {
    /**
     * Frei sind: Erhöhen der Wartezeit (FRI-05) und Felder außerhalb der Reibung (Vorwarnung).
     * Jede andere Änderung der Reibungs-Einstellungen braucht das Tor (FRI-04), auch das Erhöhen
     * der Mindestlänge (wörtliche Lesart von FRI-05, siehe Plan 07).
     */
    fun requiresFriction(old: Settings, new: Settings): Boolean =
        new.frictionWaitSeconds < old.frictionWaitSeconds ||
            new.minJustificationChars != old.minJustificationChars ||
            new.unlockWindowSeconds != old.unlockWindowSeconds
}

/** Einstellungen mit Reibungstor (planId == null, FRI-04). */
class GatedSettingsRepository(
    private val delegate: SettingsRepository,
    private val gate: FrictionGate,
) : SettingsRepository {
    override fun observe(): Flow<Settings> = delegate.observe()

    override suspend fun update(transform: (Settings) -> Settings) {
        delegate.update { current ->
            val next = transform(current)
            if (SettingsChangePolicy.requiresFriction(current, next) && !gate.isUnlocked(null)) {
                throw FrictionRequiredException(null)
            }
            next
        }
    }
}
