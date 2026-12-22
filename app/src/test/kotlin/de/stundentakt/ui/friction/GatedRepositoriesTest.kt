package de.stundentakt.ui.friction

import de.stundentakt.data.Settings
import de.stundentakt.domain.FakeClock
import de.stundentakt.domain.PlanId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** FRI-01 bis FRI-05, PLAN-04: Schreibpfade laufen durch das Tor, im Repository und nicht in der Oberfläche. */
class GatedRepositoriesTest {
    private val clock = FakeClock()
    private val gate = TimedFrictionGate(clock) { 300 }
    private val plans = InMemoryPlanRepository(listOf(testPlan(1), testPlan(2)))
    private val gated = GatedPlanRepository(plans, gate)

    private suspend fun assertRequiresGate(planId: PlanId?, block: suspend () -> Unit) {
        try {
            block()
            fail("FrictionRequiredException erwartet")
        } catch (e: FrictionRequiredException) {
            assertEquals(planId, e.planId)
        }
    }

    @Test
    fun `Anlegen eines neuen Plans ist reibungsfrei (FRI-03)`() = runBlocking {
        val id = gated.upsert(testPlan(0, "neu"))
        assertEquals(PlanId(3), id)
        assertEquals("neu", plans.plan(id)?.name)
    }

    @Test
    fun `Aendern eines bestehenden Plans ohne Tor wird abgewiesen und schreibt nichts`() = runBlocking {
        assertRequiresGate(PlanId(1)) { gated.upsert(testPlan(1, "umbenannt")) }
        assertEquals("Plan 1", plans.plan(PlanId(1))?.name)
        assertEquals(0, plans.writes)
    }

    @Test
    fun `Loeschen ohne Tor wird abgewiesen`() = runBlocking {
        assertRequiresGate(PlanId(1)) { gated.delete(PlanId(1)) }
        assertEquals(0, plans.writes)
        assertTrue(plans.plan(PlanId(1)) != null)
    }

    @Test
    fun `zwei aufeinanderfolgende Aenderungen am selben Plan brauchen nur ein Tor`() = runBlocking {
        gate.grant(PlanId(1))
        gated.upsert(testPlan(1, "erste"))
        clock.advanceSeconds(120)
        gated.upsert(testPlan(1, "zweite"))
        assertEquals("zweite", plans.plan(PlanId(1))?.name)
    }

    @Test
    fun `Fenster gilt nicht fuer einen anderen Plan`() = runBlocking {
        gate.grant(PlanId(1))
        assertRequiresGate(PlanId(2)) { gated.upsert(testPlan(2, "x")) }
        assertRequiresGate(PlanId(2)) { gated.delete(PlanId(2)) }
    }

    @Test
    fun `nach Ablauf des Fensters ist wieder ein Tor noetig`() = runBlocking {
        gate.grant(PlanId(1))
        clock.advanceSeconds(300)
        assertRequiresGate(PlanId(1)) { gated.upsert(testPlan(1, "spät")) }
    }

    @Test
    fun `Hintergrund beendet das Fenster sofort`() = runBlocking {
        gate.grant(PlanId(1))
        gate.revokeAll()
        assertRequiresGate(PlanId(1)) { gated.upsert(testPlan(1, "x")) }
    }

    @Test
    fun `Loeschen mit offenem Fenster klappt`() = runBlocking {
        gate.grant(PlanId(2))
        gated.delete(PlanId(2))
        assertNull(plans.plan(PlanId(2)))
    }

    @Test
    fun `Lesen ist frei`() = runBlocking {
        assertEquals(2, gated.observePlans().let { flow -> plans.plans.value.size })
        assertEquals("Plan 1", gated.plan(PlanId(1))?.name)
    }

    // --- Einstellungen -----------------------------------------------------------------------

    private val settings = InMemorySettingsRepository(Settings(frictionWaitSeconds = 90))
    private val gatedSettings = GatedSettingsRepository(settings, gate)

    @Test
    fun `Wartezeit erhoehen ist ohne Tor moeglich (FRI-05)`() = runBlocking {
        gatedSettings.update { it.copy(frictionWaitSeconds = 120) }
        assertEquals(120, settings.state.value.frictionWaitSeconds)
    }

    @Test
    fun `Wartezeit verringern geht nur mit Tor (FRI-04)`() = runBlocking {
        assertRequiresGate(null) { gatedSettings.update { it.copy(frictionWaitSeconds = 30) } }
        assertEquals(90, settings.state.value.frictionWaitSeconds)
        gate.grant(null)
        gatedSettings.update { it.copy(frictionWaitSeconds = 30) }
        assertEquals(30, settings.state.value.frictionWaitSeconds)
    }

    @Test
    fun `Mindestlaenge und Freigabedauer sind ohne Tor nicht aenderbar`() = runBlocking {
        assertRequiresGate(null) { gatedSettings.update { it.copy(minJustificationChars = 60) } }
        assertRequiresGate(null) { gatedSettings.update { it.copy(minJustificationChars = 500) } }
        assertRequiresGate(null) { gatedSettings.update { it.copy(unlockWindowSeconds = 10) } }
        assertEquals(Settings(frictionWaitSeconds = 90), settings.state.value)
    }

    @Test
    fun `Freigabefenster eines Plans gilt nicht fuer Einstellungen`() = runBlocking {
        gate.grant(PlanId(1))
        assertRequiresGate(null) { gatedSettings.update { it.copy(frictionWaitSeconds = 30) } }
    }

    @Test
    fun `Erhoehen der Wartezeit zusammen mit Verringern eines anderen Feldes braucht das Tor`() = runBlocking {
        assertRequiresGate(null) {
            gatedSettings.update { it.copy(frictionWaitSeconds = 200, minJustificationChars = 60) }
        }
        assertEquals(90, settings.state.value.frictionWaitSeconds)
    }

    @Test
    fun `Vorwarnung ist keine Reibungs-Einstellung`() = runBlocking {
        gatedSettings.update { it.copy(warningsEnabled = false) }
        assertFalse(settings.state.value.warningsEnabled)
    }

    @Test
    fun `Richtlinie im Einzelnen`() {
        val base = Settings()
        assertFalse(SettingsChangePolicy.requiresFriction(base, base))
        assertFalse(SettingsChangePolicy.requiresFriction(base, base.copy(frictionWaitSeconds = 91)))
        assertTrue(SettingsChangePolicy.requiresFriction(base, base.copy(frictionWaitSeconds = 89)))
    }
}
