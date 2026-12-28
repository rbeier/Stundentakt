package de.stundentakt.system

import de.stundentakt.data.Settings
import de.stundentakt.domain.FakeClock
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.PackageName
import de.stundentakt.domain.UsageSegment
import de.stundentakt.domain.plan
import de.stundentakt.enforcement.EnforcementAction
import de.stundentakt.enforcement.EnforcementEngine
import de.stundentakt.enforcement.EnforcementEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EnforcementRuntimeTest {
    private val clock = FakeClock(wall = 1_000_000_000L, mono = 5_000L)
    private val presenter = RecordingPresenter()
    private val plansRepo = FakePlanRepository()
    private val usage = FakeUsageRepository()
    private val settings = FakeSettingsRepository()
    private var unlocked = false

    private fun TestScope.runtime(engineFactory: suspend () -> EnforcementEngine): EnforcementRuntime {
        val d = StandardTestDispatcher(testScheduler)
        return EnforcementRuntime(
            scope = backgroundScope,
            engineFactory = engineFactory,
            plans = plansRepo,
            usage = usage,
            settings = settings,
            clock = clock,
            presenter = presenter,
            screenUnlocked = { unlocked },
            engineDispatcher = d,
            mainDispatcher = d,
            ioDispatcher = d,
        )
    }

    private fun TestScope.advance(millis: Long) {
        clock.advanceMillis(millis)
        advanceTimeBy(millis)
        runCurrent()
    }

    private fun segment() = UsageSegment(PlanId(1), 1, 2, 3, 4, "b")

    @Test
    fun startLoadsPlansAndReportsInitialScreenState() = runTest {
        plansRepo.plans.value = listOf(plan(id = 1))
        val engine = RecordingEngine()
        val rt = runtime { engine }
        assertNull(rt.restoredPlans.value)
        rt.start()
        runCurrent()
        assertEquals(listOf(plan(id = 1)), rt.restoredPlans.value)
        assertTrue(engine.events.contains(EnforcementEvent.PlansChanged(listOf(plan(id = 1)))))
        assertTrue(engine.events.contains(EnforcementEvent.ScreenOff))
    }

    @Test
    fun startIsIdempotent() = runTest {
        var built = 0
        val rt = runtime { built++; RecordingEngine() }
        rt.start(); rt.start()
        runCurrent()
        assertEquals(1, built)
    }

    @Test
    fun eventsReachTheEngineInPostedOrder() = runTest {
        val engine = RecordingEngine()
        val rt = runtime { engine }
        rt.start(); runCurrent()
        engine.events.clear()
        val a = EnforcementEvent.ForegroundChanged(PackageName("a"))
        val b = EnforcementEvent.ForegroundChanged(PackageName("b"))
        rt.post(a); rt.post(EnforcementEvent.ScreenOff); rt.post(b); rt.post(EnforcementEvent.TimeChanged)
        runCurrent()
        assertEquals(listOf(a, EnforcementEvent.ScreenOff, b, EnforcementEvent.TimeChanged), engine.events)
    }

    @Test
    fun planChangesAreForwardedAsPlansChanged() = runTest {
        val engine = RecordingEngine()
        val rt = runtime { engine }
        rt.start(); runCurrent()
        plansRepo.upsert(plan(id = 7))
        runCurrent()
        assertEquals(EnforcementEvent.PlansChanged(listOf(plan(id = 7))), engine.events.last())
    }

    @Test
    fun actionsAreExecuted() = runTest {
        val seg = segment()
        val engine = RecordingEngine { e ->
            if (e is EnforcementEvent.TimeChanged) listOf(
                EnforcementAction.ShowBlock(PlanId(3), "Social", 99L, null),
                EnforcementAction.ShowWarning(PlanId(3), 60),
                EnforcementAction.PersistSegment(seg),
                EnforcementAction.HideBlock,
            ) else emptyList()
        }
        val rt = runtime { engine }
        rt.start(); runCurrent()
        rt.post(EnforcementEvent.TimeChanged)
        runCurrent()
        assertEquals(listOf("show:3:Social:99:null", "warn:3:60", "hide"), presenter.calls)
        assertEquals(listOf(seg), usage.appended)
    }

    @Test
    fun warningsCanBeSwitchedOff() = runTest {
        settings.state.value = Settings(warningsEnabled = false)
        val engine = RecordingEngine { if (it is EnforcementEvent.TimeChanged) listOf(EnforcementAction.ShowWarning(PlanId(1), 60)) else emptyList() }
        val rt = runtime { engine }
        rt.start(); runCurrent()
        rt.post(EnforcementEvent.TimeChanged); runCurrent()
        assertTrue(presenter.calls.isEmpty())
    }

    @Test
    fun scheduledTickArrivesAtTheRequestedMonotonicTimeNotBefore() = runTest {
        val at = clock.mono + 15_000
        val engine = RecordingEngine { if (it is EnforcementEvent.TimeChanged) listOf(EnforcementAction.ScheduleTick(at)) else emptyList() }
        val rt = runtime { engine }
        rt.start(); runCurrent()
        rt.post(EnforcementEvent.TimeChanged); runCurrent()
        advance(14_999)
        assertTrue(engine.events.none { it is EnforcementEvent.Tick })
        advance(1)
        assertEquals(listOf(EnforcementEvent.Tick(at)), engine.events.filterIsInstance<EnforcementEvent.Tick>())
    }

    @Test
    fun tickInThePastFiresImmediately() = runTest {
        val engine = RecordingEngine { if (it is EnforcementEvent.TimeChanged) listOf(EnforcementAction.ScheduleTick(clock.mono - 10)) else emptyList() }
        val rt = runtime { engine }
        rt.start(); runCurrent()
        rt.post(EnforcementEvent.TimeChanged); runCurrent()
        assertEquals(1, engine.events.filterIsInstance<EnforcementEvent.Tick>().size)
    }

    @Test
    fun identicalTickRequestsAreMergedDifferentOnesAreKept() = runTest {
        val at = clock.mono + 1_000
        val engine = RecordingEngine {
            if (it is EnforcementEvent.TimeChanged) listOf(EnforcementAction.ScheduleTick(at), EnforcementAction.ScheduleTick(at), EnforcementAction.ScheduleTick(at + 500)) else emptyList()
        }
        val rt = runtime { engine }
        rt.start(); runCurrent()
        rt.post(EnforcementEvent.TimeChanged); runCurrent()
        advance(2_000)
        assertEquals(2, engine.events.filterIsInstance<EnforcementEvent.Tick>().size)
    }

    @Test
    fun aFailingEventDoesNotStopTheLoop() = runTest {
        var failed = false
        val engine = RecordingEngine { e ->
            if (e is EnforcementEvent.TimeChanged && !failed) { failed = true; error("boom") }
            emptyList()
        }
        val rt = runtime { engine }
        rt.start(); runCurrent()
        rt.post(EnforcementEvent.TimeChanged); rt.post(EnforcementEvent.ScreenOff); runCurrent()
        assertEquals(EnforcementEvent.ScreenOff, engine.events.last())
    }

    @Test
    fun resetRebuildsEngineReloadsPlansAndDropsPendingTicks() = runTest {
        plansRepo.plans.value = listOf(plan(id = 1))
        val engines = mutableListOf<RecordingEngine>()
        val at = clock.mono + 10_000
        val rt = runtime {
            RecordingEngine { if (it is EnforcementEvent.TimeChanged) listOf(EnforcementAction.ScheduleTick(at)) else emptyList() }
                .also(engines::add)
        }
        rt.start(); runCurrent()
        rt.post(EnforcementEvent.TimeChanged); runCurrent()

        // "Alle Daten löschen": Pläne weg, Engine neu.
        plansRepo.plans.value = emptyList()
        unlocked = true
        rt.reset(); runCurrent()

        assertEquals(2, engines.size)
        val fresh = engines[1].events
        assertEquals(EnforcementEvent.PlansChanged(emptyList()), fresh.first())
        assertTrue(fresh.contains(EnforcementEvent.ScreenUnlocked))
        assertEquals(emptyList<Any>(), rt.restoredPlans.value)
        advance(20_000)
        assertTrue("Tick der alten Engine darf nicht mehr ankommen", fresh.none { it is EnforcementEvent.Tick })
        assertTrue(engines[0].events.none { it is EnforcementEvent.Tick })
    }

    @Test
    fun syncScreenStateReflectsLockState() = runTest {
        val engine = RecordingEngine()
        val rt = runtime { engine }
        rt.start(); runCurrent()
        unlocked = true
        rt.syncScreenState(); runCurrent()
        assertEquals(EnforcementEvent.ScreenUnlocked, engine.events.last())
        unlocked = false
        rt.syncScreenState(); runCurrent()
        assertEquals(EnforcementEvent.ScreenOff, engine.events.last())
    }

    @Test
    fun resetBeforeStartDoesNothing() = runTest {
        var built = 0
        val rt = runtime { built++; RecordingEngine() }
        rt.reset(); runCurrent()
        assertEquals(0, built)
        assertTrue(!rt.isStarted)
    }

    @Test
    fun hideFromMinimizeToLauncherIsSuppressedUntilLeavingHome() = runTest {
        val blocked = PackageName("com.instagram.android")
        val launcher = PackageName("com.example.launcher")
        val other = PackageName("com.example.alarm")
        val engine = RecordingEngine { e ->
            when (e) {
                is EnforcementEvent.ForegroundChanged -> when (e.pkg) {
                    blocked -> listOf(EnforcementAction.ShowBlock(PlanId(1), "Social", 10_000L, null))
                    launcher -> listOf(EnforcementAction.HideBlock)
                    else -> emptyList()
                }
                else -> emptyList()
            }
        }
        val rt = runtime { engine }
        rt.start(); runCurrent()

        rt.post(EnforcementEvent.ForegroundChanged(blocked)); runCurrent()
        advance(200)
        // Durch unser eigenes goHome() gemeldeter Launcher blendet das Overlay nicht aus.
        rt.post(EnforcementEvent.ForegroundChanged(launcher)); runCurrent()
        assertEquals(listOf("show:1:Social:10000:null"), presenter.calls)

        // Öffnet der Nutzer danach eine andere App (z. B. Wecker), verschwindet das Overlay.
        rt.post(EnforcementEvent.ForegroundChanged(other)); runCurrent()
        assertEquals(listOf("show:1:Social:10000:null", "hide"), presenter.calls)
    }

    @Test
    fun repeatedLauncherEventsStayPinnedUntilScreenOff() = runTest {
        val blocked = PackageName("com.zhiliaoapp.musically")
        val launcher = PackageName("com.example.launcher")
        val engine = RecordingEngine { e ->
            when (e) {
                is EnforcementEvent.ForegroundChanged -> when (e.pkg) {
                    blocked -> listOf(EnforcementAction.ShowBlock(PlanId(1), "Video", 10_000L, null))
                    launcher -> listOf(EnforcementAction.HideBlock)
                    else -> emptyList()
                }
                else -> emptyList()
            }
        }
        val rt = runtime { engine }
        rt.start(); runCurrent()

        rt.post(EnforcementEvent.ForegroundChanged(blocked)); runCurrent()
        advance(100)
        rt.post(EnforcementEvent.ForegroundChanged(launcher)); runCurrent()
        advance(3_000)
        rt.post(EnforcementEvent.ForegroundChanged(launcher)); runCurrent()
        assertEquals(listOf("show:1:Video:10000:null"), presenter.calls)

        rt.post(EnforcementEvent.ScreenOff); runCurrent()
        assertEquals(listOf("show:1:Video:10000:null", "hide"), presenter.calls)
    }

    @Test
    fun hideAfterGraceWindowIsNotSuppressed() = runTest {
        val blocked = PackageName("com.instagram.android")
        val launcher = PackageName("com.example.launcher")
        val engine = RecordingEngine { e ->
            when (e) {
                is EnforcementEvent.ForegroundChanged -> when (e.pkg) {
                    blocked -> listOf(EnforcementAction.ShowBlock(PlanId(1), "Social", 10_000L, null))
                    launcher -> listOf(EnforcementAction.HideBlock)
                    else -> emptyList()
                }
                else -> emptyList()
            }
        }
        val rt = runtime { engine }
        rt.start(); runCurrent()

        rt.post(EnforcementEvent.ForegroundChanged(blocked)); runCurrent()
        advance(EnforcementRuntime.MINIMIZE_HIDE_GRACE_MILLIS + 1)
        rt.post(EnforcementEvent.ForegroundChanged(launcher)); runCurrent()
        assertEquals(listOf("show:1:Social:10000:null", "hide"), presenter.calls)
    }
}
