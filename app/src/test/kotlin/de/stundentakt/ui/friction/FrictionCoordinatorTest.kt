package de.stundentakt.ui.friction

import de.stundentakt.domain.FakeClock
import de.stundentakt.domain.PlanId
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ViewModel-Ablauf: speichern -> Tor -> wiederholen; Abbruch ändert nichts. */
@OptIn(ExperimentalCoroutinesApi::class)
class FrictionCoordinatorTest {
    private val clock = FakeClock()
    private val gate = TimedFrictionGate(clock) { 300 }
    private val plans = InMemoryPlanRepository(listOf(testPlan(1)))
    private val gated = GatedPlanRepository(plans, gate)
    private val coordinator = FrictionCoordinator()
    private val request = FrictionRequest(PlanId(1), "Plan ‚Plan 1' wird umbenannt")

    @Test
    fun `neuer Plan loest kein Tor aus`() = runTest {
        val id = coordinator.guarded(FrictionRequest(null, "neu")) { gated.upsert(testPlan(0, "neu")) }
        assertEquals(PlanId(2), id)
        assertNull(coordinator.pending.value)
    }

    @Test
    fun `bestehender Plan loest das Tor aus, danach wird gespeichert`() = runTest(StandardTestDispatcher()) {
        var result: PlanId? = null
        launch { result = coordinator.guarded(request) { gated.upsert(testPlan(1, "neu")) } }
        advanceUntilIdle()
        assertEquals(request, coordinator.pending.value)
        assertEquals("Plan 1", plans.plan(PlanId(1))?.name)

        gate.grant(PlanId(1)) // wie es der Bildschirm tut
        coordinator.onPassed()
        advanceUntilIdle()

        assertEquals(PlanId(1), result)
        assertEquals("neu", plans.plan(PlanId(1))?.name)
        assertNull(coordinator.pending.value)
    }

    @Test
    fun `Abbrechen liefert null und schreibt nichts`() = runTest(StandardTestDispatcher()) {
        var finished = false
        var result: PlanId? = PlanId(99)
        launch {
            result = coordinator.guarded(request) { gated.upsert(testPlan(1, "neu")) }
            finished = true
        }
        advanceUntilIdle()
        coordinator.onCancelled()
        advanceUntilIdle()
        assertTrue(finished)
        assertNull(result)
        assertEquals(0, plans.writes)
        assertNull(coordinator.pending.value)
    }

    @Test
    fun `Bestaetigen ohne gewaehrte Freigabe schreibt trotzdem nichts`() = runTest(StandardTestDispatcher()) {
        val job = launch { runCatching { coordinator.guarded(request) { gated.upsert(testPlan(1, "x")) } } }
        advanceUntilIdle()
        coordinator.onPassed() // Oberfläche behauptet Erfolg, ohne grant
        advanceUntilIdle()
        assertEquals("Plan 1", plans.plan(PlanId(1))?.name)
        assertTrue(job.isCompleted)
    }

    @Test
    fun `bei offenem Fenster kein Tor`() = runTest {
        gate.grant(PlanId(1))
        coordinator.guarded(request) { gated.upsert(testPlan(1, "direkt")) }
        assertEquals("direkt", plans.plan(PlanId(1))?.name)
        assertNull(coordinator.pending.value)
    }

    @Test
    fun `Abbruch der Coroutine raeumt den Bildschirm weg`() = runTest(StandardTestDispatcher()) {
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            coordinator.guarded(request) { gated.delete(PlanId(1)) }
        }
        advanceUntilIdle()
        assertEquals(request, coordinator.pending.value)
        job.cancel()
        advanceUntilIdle()
        assertNull(coordinator.pending.value)
    }

    @Test
    fun `ensureUnlocked liefert sofort true bei offenem Fenster`() = runTest {
        gate.grant(PlanId(1))
        val unlocked = coordinator.ensureUnlocked(request, gate)
        assertTrue(unlocked)
        assertNull(coordinator.pending.value)
    }

    @Test
    fun `ensureUnlocked oeffnet das Tor und liefert true nach grant`() = runTest(StandardTestDispatcher()) {
        var unlocked: Boolean? = null
        launch { unlocked = coordinator.ensureUnlocked(request, gate) }
        advanceUntilIdle()
        assertEquals(request, coordinator.pending.value)

        gate.grant(PlanId(1))
        coordinator.onPassed()
        advanceUntilIdle()

        assertEquals(true, unlocked)
        assertNull(coordinator.pending.value)
    }

    @Test
    fun `ensureUnlocked liefert false bei Abbruch`() = runTest(StandardTestDispatcher()) {
        var unlocked: Boolean? = null
        launch { unlocked = coordinator.ensureUnlocked(request, gate) }
        advanceUntilIdle()
        coordinator.onCancelled()
        advanceUntilIdle()

        assertEquals(false, unlocked)
        assertNull(coordinator.pending.value)
    }

    @Test
    fun `ensureUnlocked liefert false bei Bestaetigen ohne grant`() = runTest(StandardTestDispatcher()) {
        var unlocked: Boolean? = null
        launch { unlocked = coordinator.ensureUnlocked(request, gate) }
        advanceUntilIdle()
        coordinator.onPassed()
        advanceUntilIdle()

        assertEquals(false, unlocked)
        assertNull(coordinator.pending.value)
    }
}
