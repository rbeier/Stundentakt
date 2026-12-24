package de.stundentakt.enforcement

import de.stundentakt.domain.PKG_A
import de.stundentakt.domain.PKG_B
import de.stundentakt.domain.PackageName
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.UsageSegment
import de.stundentakt.domain.durationMillis
import de.stundentakt.domain.plan
import de.stundentakt.domain.utc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Szenarien der Engine aus Plan 04. Die Auflösung ist 1 s (MEAS-04): erschöpft ist ein Plan,
 * sobald keine volle Sekunde mehr frei ist. Bei 300 s Kontingent kippt der Status daher
 * 1 ms nach 299 s Nutzung, also in der 300. Sekunde.
 */
class EnforcementEngineTest {
    private val quota300Block = 299_001L

    // --- Sitzung und Blockade ----------------------------------------------------------

    @Test
    fun blocksInTheThreeHundredthSecondNotEarlierNotLater() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(400)

        val block = sim.blocks.single()
        assertEquals(quota300Block, block.atMillis)
        val action = block.action as EnforcementAction.ShowBlock
        assertEquals(PlanId(1), action.planId)
        assertEquals("Plan 1", action.planName)
        assertEquals(utc(22, 11, 0), action.resetAtWallMillis) // feste Stunde: "wieder ab 11:00"
        assertEquals(null, action.nextFreeInSeconds)
    }

    @Test
    fun noBlockBeforeTheLastFullSecond() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runFor(quota300Block - 1)
        assertTrue(sim.blocks.isEmpty())
    }

    @Test
    fun overlayTimeDoesNotCountAsUsage() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(600) // 10 min vor dem Overlay verbracht
        assertEquals(quota300Block, sim.persistedMillis())
        assertEquals(1, sim.blocks.size)
    }

    @Test
    fun screenOffEndsSegmentAndUnlockStartsNewSession() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(100)
        sim.send(EnforcementEvent.ScreenOff)
        assertEquals(100_000L, sim.persistedMillis())
        sim.runSeconds(600) // Bildschirm aus: nichts läuft
        assertEquals(100_000L, sim.persistedMillis())

        sim.send(EnforcementEvent.ScreenUnlocked) // Vordergrund-App ist noch A
        sim.runSeconds(400)
        assertEquals(quota300Block, sim.persistedMillis())
        assertEquals(1, sim.blocks.size)
        assertEquals(100_000 + 600_000 + (quota300Block - 100_000), sim.blocks.single().atMillis)
    }

    @Test
    fun screenOnButNotUnlockedCountsNothing() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)), unlocked = false)
        sim.open(PKG_A) // Ereignis eines Sperrbildschirm-Fensters o. Ä.
        sim.runSeconds(3600)
        assertTrue(sim.persisted.isEmpty())
        assertEquals(0, sim.scheduledTickCount)
        assertTrue(sim.blocks.isEmpty())
    }

    @Test
    fun switchToUnmonitoredAppEndsSessionImmediately() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(42) // zuletzt bei 30 s gesichert
        val actions = sim.open(LAUNCHER)
        val persist = actions.filterIsInstance<EnforcementAction.PersistSegment>().single()
        assertEquals(12_000L, persist.segment.durationMillis)
        sim.runSeconds(3600)
        assertEquals(42_000L, sim.persistedMillis())
    }

    @Test
    fun nullForegroundEndsSession() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(10)
        sim.open(null)
        sim.runSeconds(600)
        assertEquals(10_000L, sim.persistedMillis())
    }

    @Test
    fun switchBetweenTwoAppsOfTheSamePlanHasNoGapAndNoDoubleCount() {
        val sim = Sim(listOf(plan(quotaSeconds = 300, apps = setOf(PKG_A, PKG_B))))
        sim.open(PKG_A)
        sim.runSeconds(100)
        val actions = sim.open(PKG_B)
        assertTrue("Wechsel im selben Plan darf nichts auslösen", actions.isEmpty())
        sim.runSeconds(400)
        assertEquals(quota300Block, sim.blocks.single().atMillis)
        assertEquals(quota300Block, sim.persistedMillis())
        // Abschnitte schließen lückenlos aneinander.
        val sorted = sim.persisted.sortedBy { it.startMonotonicMillis }
        sorted.zipWithNext().forEach { (a, b) -> assertEquals(a.endMonotonicMillis, b.startMonotonicMillis) }
    }

    @Test
    fun repeatedEventForTheSameAppChangesNothing() {
        // Systemfenster werden in Plan 05 gefiltert; kommt trotzdem dasselbe Paket erneut, läuft die Sitzung durch.
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(50)
        assertTrue(sim.open(PKG_A).isEmpty())
        sim.runSeconds(400)
        assertEquals(quota300Block, sim.persistedMillis())
        assertEquals(quota300Block, sim.blocks.single().atMillis)
    }

    @Test
    fun exhaustionWhileScreenIsOffShowsNothingUntilNextOpen() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(100)
        sim.send(EnforcementEvent.ScreenOff)
        // Plan wird bei ausgeschaltetem Bildschirm auf "gesperrt" gestellt.
        sim.send(EnforcementEvent.PlansChanged(listOf(plan(quotaSeconds = 0))))
        sim.runSeconds(3600)
        assertTrue(sim.blocks.isEmpty())

        sim.send(EnforcementEvent.ScreenUnlocked)
        assertEquals(1, sim.blocks.size)
    }

    @Test
    fun blockIsRemovedWhenScreenGoesOffAndShownAgainOnUnlock() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(400)
        assertEquals(1, sim.blocks.size)
        sim.send(EnforcementEvent.ScreenOff)
        assertEquals(1, sim.hides.size)
        sim.send(EnforcementEvent.ScreenUnlocked)
        assertEquals(2, sim.blocks.size)
    }

    @Test
    fun openingExhaustedAppBlocksAtOnceWithoutAnySession() {
        val clockSim = Sim(listOf(plan(quotaSeconds = 300)))
        clockSim.open(PKG_A)
        clockSim.runSeconds(400)
        clockSim.open(LAUNCHER)

        val actions = clockSim.open(PKG_A)
        assertTrue(actions.single() is EnforcementAction.ShowBlock)
        assertEquals(quota300Block, clockSim.persistedMillis())
    }

    @Test
    fun repeatedForegroundEventForBlockedAppReemitsShowBlock() {
        // Wenn das Overlay per "Zum Startbildschirm" geschlossen wurde, der Launcher aber kein
        // TYPE_WINDOW_STATE_CHANGED meldet, muss das erneute Öffnen derselben App wieder sperren.
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(400)
        assertEquals(1, sim.blocks.size)

        val actions = sim.open(PKG_A)
        assertTrue(actions.any { it is EnforcementAction.ShowBlock })
        assertEquals(2, sim.blocks.size)
    }

    @Test
    fun windowChangeWhileOverlayVisibleHidesItAndStartsNewSession() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(3601) // bis 11:00:01
        val hide = sim.hides.single()
        assertEquals(3_600_000L, hide.atMillis) // Punkt 11:00:00.000, ohne Nutzerinteraktion
        assertEquals(1, sim.blocks.size)

        // Die App ist weiter vorn: es läuft sofort eine neue Sitzung, das neue Fenster hat Kontingent.
        sim.runSeconds(120)
        val newSegments = sim.persisted.filter { it.startWallMillis >= utc(22, 11, 0) }
        assertTrue(newSegments.isNotEmpty())
        assertEquals(1, sim.blocks.size)
        assertEquals(1, sim.hides.size)
    }

    @Test
    fun slidingPlanFreesExactlyWhenOldestSecondLeavesTheWindow() {
        val sim = Sim(listOf(slidingPlan(windowSeconds = 3600, quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(400)
        val block = sim.blocks.single()
        assertEquals(quota300Block, block.atMillis)
        val action = block.action as EnforcementAction.ShowBlock
        assertEquals(null, action.resetAtWallMillis)
        assertNotNull(action.nextFreeInSeconds)

        sim.runSeconds(3700)
        // Sitzung begann bei 0; die erste volle Sekunde fällt bei 3600 s heraus, dann läuft wieder Nutzung.
        val hide = sim.hides.single()
        assertEquals(3_600_000L + 1L, hide.atMillis) // 1 s frei: erschöpft endet 1 ms nach der Wendemarke
        assertTrue(sim.persisted.size > 20)
    }

    // --- Mehrere Pläne -----------------------------------------------------------------

    @Test
    fun usageIsChargedToAllApplicablePlansAndTheLongestBlockIsNamed() {
        val hourly = plan(id = 1, windowSeconds = 3600, quotaSeconds = 300)
        val daily = plan(id = 2, windowSeconds = 86_400, quotaSeconds = 300)
        val sim = Sim(listOf(hourly, daily))
        sim.open(PKG_A)
        sim.runSeconds(400)

        assertEquals(quota300Block, sim.persistedMillis(1))
        assertEquals(quota300Block, sim.persistedMillis(2))
        val block = sim.blocks.single().action as EnforcementAction.ShowBlock
        assertEquals(PlanId(2), block.planId) // Sperre bis Mitternacht dauert länger als bis 11:00
        assertEquals(utc(23, 0, 0), block.resetAtWallMillis)
    }

    @Test
    fun appOutsideAnyPlanIsNeverMeasured() {
        val sim = Sim(listOf(plan(apps = setOf(PKG_A))))
        sim.open(PackageName("com.example.unknown"))
        sim.runSeconds(7200)
        assertTrue(sim.log.isEmpty())
    }

    // --- Geltungszeit (PLAN-35, PLAN-37) -----------------------------------------------

    @Test
    fun segmentsEndAndRestartAtTheEdgesOfAnActivePeriod() {
        // Gilt 10:05-10:06 und 10:08-10:09; Start der Sitzung um 10:00 (außerhalb).
        val p = plan(quotaSeconds = 3000, periods = listOf(period(10, 5, 10, 6), period(10, 8, 10, 9)))
        val sim = Sim(listOf(p))
        sim.open(PKG_A)
        assertTrue(sim.persisted.isEmpty())
        sim.runSeconds(600)

        val wallStarts = sim.persisted.map { it.startWallMillis }
        val first = sim.persisted.first()
        assertEquals(utc(22, 10, 5), first.startWallMillis)
        assertEquals(utc(22, 10, 5) + 60_000, sim.persisted.filter { it.startWallMillis < utc(22, 10, 6) }.maxOf { it.endWallMillis })
        assertEquals(60_000L, sim.persisted.filter { it.startWallMillis < utc(22, 10, 7) }.sumOf { it.durationMillis })
        assertEquals(60_000L, sim.persisted.filter { it.startWallMillis >= utc(22, 10, 8) }.sumOf { it.durationMillis })
        assertEquals(120_000L, sim.persistedMillis())
        assertTrue(wallStarts.none { it in utc(22, 10, 6) until utc(22, 10, 8) })
    }

    @Test
    fun noBlockOutsideActivePeriodEvenWithConsumedQuota() {
        val p = plan(quotaSeconds = 60, periods = listOf(period(10, 0, 10, 30)))
        val sim = Sim(listOf(p))
        sim.open(PKG_A)
        sim.runSeconds(1800) // 10:30, Sitzung hat das Minutenkontingent verbraucht, Block bei 10:00:59
        assertEquals(1, sim.blocks.size)
        // Block verschwindet um 10:30 (Plan nicht mehr gültig) und es entsteht keine Nutzung mehr.
        assertEquals(1800_000L, sim.hides.single().atMillis)
        sim.runSeconds(3600)
        assertEquals(59_001L, sim.persistedMillis())
    }

    // --- Vorwarnung --------------------------------------------------------------------

    @Test
    fun warnsOncePerWindowEvenWhenAppIsLeftAndReopened() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(250)
        val warning = sim.warnings.single()
        assertEquals(239_001L, warning.atMillis)
        assertEquals(60, (warning.action as EnforcementAction.ShowWarning).secondsLeft)

        sim.open(LAUNCHER)
        sim.runSeconds(10)
        sim.open(PKG_A)
        sim.runSeconds(20)
        assertEquals(1, sim.warnings.size)
    }

    @Test
    fun warnsAgainInTheNextWindow() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(3600 + 280) // Block, Fensterwechsel um 11:00, neue Nutzung bis 11:04:40
        assertEquals(2, sim.warnings.size)
        assertTrue(sim.warnings[1].atMillis > 3_600_000L)
    }

    @Test
    fun quotaBelowTwoMinutesWarnsAtHalf() {
        val sim = Sim(listOf(plan(quotaSeconds = 100)))
        sim.open(PKG_A)
        sim.runSeconds(120)
        val warning = sim.warnings.single()
        assertEquals(49_001L, warning.atMillis)
        assertEquals(50, (warning.action as EnforcementAction.ShowWarning).secondsLeft)
        assertEquals(99_001L, sim.blocks.single().atMillis)
    }

    @Test
    fun noWarningWhenDisabled() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)), warnings = { false })
        sim.open(PKG_A)
        sim.runSeconds(400)
        assertTrue(sim.warnings.isEmpty())
        assertEquals(1, sim.blocks.size)
    }

    @Test
    fun openingWithLittleQuotaLeftWarnsImmediatelyOnce() {
        val used = UsageSegment(PlanId(1), utc(22, 10, 20), utc(22, 10, 20) + 250_000, 1_500_000L, 1_750_000L, "boot-1")
        val clock = de.stundentakt.domain.FakeClock(wall = utc(22, 10, 30), mono = 2_000_000L)
        val sim = Sim(listOf(plan(quotaSeconds = 300)), segments = listOf(used), clock = clock)
        val actions = sim.open(PKG_A)
        val warn = actions.filterIsInstance<EnforcementAction.ShowWarning>().single()
        assertEquals(50, warn.secondsLeft)
    }

    // --- Sichern und Wiederherstellen --------------------------------------------------

    @Test
    fun persistsEveryFifteenSeconds() {
        val sim = Sim(listOf(plan(quotaSeconds = 3000)))
        sim.open(PKG_A)
        sim.runSeconds(60)
        val times = sim.all<EnforcementAction.PersistSegment>().map { it.atMillis }
        assertEquals(listOf(15_000L, 30_000L, 45_000L, 60_000L), times)
        assertTrue(sim.persisted.all { it.durationMillis == 15_000L })
    }

    @Test
    fun processDeathLosesAtMostFifteenSecondsAndRestartRestoresConsumption() {
        val first = Sim(listOf(plan(quotaSeconds = 300)))
        first.open(PKG_A)
        first.runFor(100_000 + 14_000) // "Abbruch" 14 s nach dem letzten Sichern
        val lost = first.elapsed - first.persistedMillis()
        assertTrue("verloren: $lost", lost in 0..15_000)

        // Neustart des Prozesses: neue Engine, Verbrauch aus der Datenbank, gleiche Uhr.
        val second = Sim(listOf(plan(quotaSeconds = 300)), segments = first.persisted, clock = first.clock)
        val restoredAt = second.elapsed
        second.open(PKG_A)
        second.runSeconds(400)
        val blockAt = second.blocks.single().atMillis - restoredAt
        // Der Block kommt, wenn insgesamt 299 s gesichert sind, nicht erst nach weiteren 300 s.
        assertEquals(quota300Block - first.persistedMillis(), blockAt)
    }

    @Test
    fun restoreReadsPlansAndSegmentsFromRepositories() {
        val plans = listOf(plan(quotaSeconds = 300))
        val clock = de.stundentakt.domain.FakeClock(wall = utc(22, 10, 30), mono = 2_000_000L)
        val used = UsageSegment(PlanId(1), utc(22, 10, 20), utc(22, 10, 20) + 280_000, 1_500_000L, 1_780_000L, "boot-1")
        val engine = kotlinx.coroutines.runBlocking {
            DefaultEnforcementEngine.restore(clock, FakePlanRepository(plans), FakeUsageRepository(listOf(used)))
        }
        val actions = engine.onEvent(EnforcementEvent.ForegroundChanged(PKG_A))
        assertTrue(actions.any { it is EnforcementAction.ShowWarning })
        val tick = actions.filterIsInstance<EnforcementAction.ScheduleTick>().single()
        assertTrue(tick.atMonotonicMillis <= clock.mono + 15_000)
    }

    @Test
    fun restartInANewBootCycleKeepsConsumptionViaWallClock() {
        val first = Sim(listOf(plan(quotaSeconds = 300)))
        first.open(PKG_A)
        first.runSeconds(200)
        first.send(EnforcementEvent.ScreenOff)

        val clock = first.clock
        clock.reboot("boot-2", wallDowntimeMillis = 60_000)
        val second = Sim(listOf(plan(quotaSeconds = 300)), segments = first.persisted, clock = clock)
        second.open(PKG_A)
        second.runSeconds(300)
        assertEquals(99_001L, second.blocks.single().atMillis) // 200 s Altverbrauch + 99,001 s
    }

    // --- Planänderungen ----------------------------------------------------------------

    @Test
    fun tightenedPlanBlocksAtOnceAndClosesSession() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(157)
        val actions = sim.send(EnforcementEvent.PlansChanged(listOf(plan(quotaSeconds = 120))))
        assertTrue(actions.any { it is EnforcementAction.PersistSegment })
        assertTrue(actions.any { it is EnforcementAction.ShowBlock })
        sim.runSeconds(600)
        assertEquals(157_000L, sim.persistedMillis())
    }

    @Test
    fun pausedPlanEndsSessionWithoutBlock() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(67)
        val actions = sim.send(EnforcementEvent.PlansChanged(listOf(plan(quotaSeconds = 300, enabled = false))))
        assertEquals(7_000L, (actions.single() as EnforcementAction.PersistSegment).segment.durationMillis)
        sim.runSeconds(3600)
        assertEquals(67_000L, sim.persistedMillis())
        assertTrue(sim.blocks.isEmpty())
    }

    @Test
    fun pausedPlanHidesVisibleBlock() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(400)
        val actions = sim.send(EnforcementEvent.PlansChanged(listOf(plan(quotaSeconds = 300, enabled = false))))
        assertEquals(listOf(EnforcementAction.HideBlock), actions)
    }

    @Test
    fun deletedPlanDropsSessionQuietly() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(67)
        val before = sim.persisted.size
        val actions = sim.send(EnforcementEvent.PlansChanged(emptyList()))
        assertTrue(actions.isEmpty()) // das Repository würde ein Segment des gelöschten Plans verwerfen
        sim.runSeconds(3600)
        assertEquals(before, sim.persisted.size)
        assertTrue(sim.blocks.isEmpty())
    }

    @Test
    fun appRemovedFromPlanEndsItsSegment() {
        val sim = Sim(listOf(plan(quotaSeconds = 300, apps = setOf(PKG_A, PKG_B))))
        sim.open(PKG_A)
        sim.runSeconds(67)
        val actions = sim.send(EnforcementEvent.PlansChanged(listOf(plan(quotaSeconds = 300, apps = setOf(PKG_B)))))
        assertEquals(7_000L, (actions.single() as EnforcementAction.PersistSegment).segment.durationMillis)
        sim.runSeconds(3600)
        assertEquals(67_000L, sim.persistedMillis())
    }

    @Test
    fun planCreatedWhileAppIsOpenStartsMeasuringAtOnce() {
        val sim = Sim(emptyList())
        sim.open(PKG_A)
        sim.runSeconds(120)
        assertTrue(sim.log.isEmpty())
        sim.send(EnforcementEvent.PlansChanged(listOf(plan(quotaSeconds = 300))))
        sim.runSeconds(400)
        assertEquals(quota300Block + 120_000, sim.blocks.single().atMillis)
    }

    @Test
    fun wipedDataReloadsViaPlansChangedAndForgetsConsumption() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(400)
        assertEquals(1, sim.blocks.size)
        // "Alle Daten löschen": keine Pläne mehr, dann neuer Plan mit gleicher ID.
        sim.send(EnforcementEvent.PlansChanged(emptyList()))
        sim.send(EnforcementEvent.PlansChanged(listOf(plan(quotaSeconds = 300))))
        sim.runSeconds(400)
        assertEquals(2, sim.blocks.size)
        assertEquals(quota300Block, sim.blocks[1].atMillis - 400_000)
    }

    // --- Zeitmanipulation --------------------------------------------------------------

    @Test
    fun wallClockTwoHoursBackDuringSessionDoesNotMoveTheBlockFixed() {
        val sim = Sim(listOf(plan(windowSeconds = 86_400, quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(100)
        sim.clock.jumpWall(-2 * 3_600_000L)
        sim.send(EnforcementEvent.TimeChanged)
        sim.runSeconds(400)
        assertEquals(quota300Block, sim.blocks.single().atMillis)
        assertEquals(quota300Block, sim.persistedMillis())
        assertTrue(sim.hides.isEmpty()) // kein vorzeitiges Freiwerden
    }

    @Test
    fun wallClockTwoHoursBackDuringSessionDoesNotMoveTheBlockSliding() {
        val sim = Sim(listOf(slidingPlan(windowSeconds = 3600, quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(100)
        sim.clock.jumpWall(-2 * 3_600_000L)
        sim.send(EnforcementEvent.TimeChanged)
        sim.runSeconds(400)
        assertEquals(quota300Block, sim.blocks.single().atMillis)
        assertEquals(quota300Block, sim.persistedMillis())
    }

    @Test
    fun wallClockJumpWithoutNotificationIsHandledAtTheNextCheckpoint() {
        val sim = Sim(listOf(slidingPlan(windowSeconds = 3600, quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(100)
        sim.clock.jumpWall(2 * 3_600_000L) // Broadcast kommt verspätet oder gar nicht
        sim.runSeconds(400)
        assertEquals(quota300Block, sim.blocks.single().atMillis)
        // Das Segment, das den Sprung überspannt, trägt als Dauer das monotone Delta.
        assertEquals(quota300Block, sim.persistedMillis())
    }

    @Test
    fun wallClockJumpWhileBlockedKeepsBlockUntilMonotonicEnd() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(400)
        sim.clock.jumpWall(-3_600_000L) // Uhr eine Stunde zurück
        val actions = sim.send(EnforcementEvent.TimeChanged)
        // Anzeige "wieder ab" wird auf die neue Wanduhr umgerechnet; die Sperre bleibt.
        val show = actions.filterIsInstance<EnforcementAction.ShowBlock>().single()
        assertEquals(utc(22, 10, 0), show.resetAtWallMillis)
        assertTrue(actions.none { it is EnforcementAction.HideBlock })
    }

    // --- Tick-Planung ------------------------------------------------------------------

    @Test
    fun noTickInTwentyFourHoursWithoutUsage() {
        val sim = Sim(listOf(plan(quotaSeconds = 300), slidingPlan(id = 2, apps = setOf(PKG_B))))
        sim.open(LAUNCHER)
        for (hour in 0 until 24) {
            sim.runFor(3_600_000L)
            sim.send(EnforcementEvent.ScreenOff)
            sim.runFor(1)
            sim.send(EnforcementEvent.ScreenUnlocked)
        }
        assertEquals(0, sim.scheduledTickCount)
        assertTrue(sim.log.isEmpty())
    }

    @Test
    fun noTickAfterLeavingTheBlockedAppForTwentyFourHours() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(400)
        sim.open(LAUNCHER)
        val before = sim.scheduledTickCount
        sim.runFor(24 * 3_600_000L)
        assertEquals(before, sim.scheduledTickCount)
    }

    @Test
    fun ticksDuringSessionAreOnlyCheckpointsAndStateChanges() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        sim.runSeconds(400)
        // Sicherungen alle 15 s (15..225 s = 15 Ticks), Vorwarnung (239,001 s), Sicherungen bei 240/255/270/285 s,
        // Erschöpfung (299,001 s) und das Ende des Fensters (3600 s) - und sonst nichts.
        val ticks = sim.all<EnforcementAction.ScheduleTick>().map { (it.action as EnforcementAction.ScheduleTick).atMonotonicMillis - sim.start }
        val expected = (1L..15L).map { it * 15_000 } + listOf(239_001L, 240_000L, 255_000L, 270_000L, 285_000L, 299_001L, 3_600_000L)
        assertEquals(expected, ticks)
    }

    @Test
    fun noPollingForAnIdleMonitoredAppOutsideItsActivePeriod() {
        val p = plan(quotaSeconds = 300, periods = listOf(period(20, 0, 21, 0)))
        val sim = Sim(listOf(p))
        sim.open(PKG_A) // 10:00, Plan gilt erst abends
        sim.runFor(10 * 3_600_000L - 1)
        // Genau ein Tick: der Beginn der Geltungszeit.
        assertEquals(1, sim.scheduledTickCount)
        assertTrue(sim.persisted.isEmpty())
    }

    @Test
    fun scheduleTickIsNotRepeatedForTheSameMoment() {
        val sim = Sim(listOf(plan(quotaSeconds = 300)))
        sim.open(PKG_A)
        val before = sim.scheduledTickCount
        sim.open(PKG_A)
        sim.open(PKG_A)
        assertEquals(before, sim.scheduledTickCount)
    }

    @Test
    fun noAndroidDependencyInTheEnginePackage() {
        val dir = java.io.File("src/main/kotlin/de/stundentakt/enforcement")
        val offenders = dir.walkTopDown().filter { it.extension == "kt" && it.name.contains("Engine") }
            .filter { f -> f.readLines().any { it.startsWith("import android.") || it.startsWith("import androidx.") || it.contains("System.currentTimeMillis") } }
            .map { it.name }.toList()
        assertFalse("Android-Import in $offenders", offenders.isNotEmpty())
    }
}
