package de.stundentakt.system

import de.stundentakt.data.PlanRepository
import de.stundentakt.data.SettingsRepository
import de.stundentakt.data.UsageRepository
import de.stundentakt.domain.Clock
import de.stundentakt.domain.PackageName
import de.stundentakt.domain.Plan
import de.stundentakt.domain.UsageSegment
import de.stundentakt.enforcement.EnforcementAction
import de.stundentakt.enforcement.EnforcementEngine
import de.stundentakt.enforcement.EnforcementEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Verbindet die Engine (Plan 04) mit dem Android-System. Keine Entscheidung steckt hier drin:
 * Ereignisse gehen in die Engine, die Aktionen werden ausgeführt (Plan 05, "Ausführung der
 * Engine-Aktionen").
 *
 * Threading: [post] darf von jedem Thread aufgerufen werden und blockiert nie. Alle Ereignisse
 * laufen durch eine Warteschlange und werden von **einer** Coroutine nacheinander in
 * `onEvent` gegeben. Die Engine darf also von einer Ein-Thread-Annahme ausgehen.
 *
 * Tick-Planung (Plan 05, offener Punkt): Coroutine-Verzögerung im Prozess des
 * Bedienungshilfen-Dienstes, **kein** `AlarmManager`. Sitzungen laufen nur bei eingeschaltetem
 * Bildschirm, das Gerät ist dann wach; die Verzögerung ist dort genau genug. Bei ausgeschaltetem
 * Bildschirm gibt es keine Sitzung, und die Engine rechnet beim Entsperren ohnehin neu. Das
 * vermeidet `SCHEDULE_EXACT_ALARM` (nicht erlaubt) und die Ungenauigkeit von Doze-Alarmen. Ein
 * Tick, der nach Tiefschlaf verspätet eintrifft, trägt die tatsächliche aktuelle Zeit.
 * Mehrere offene Ticks sind erlaubt (gleiche Zeitpunkte werden zusammengelegt).
 */
class EnforcementRuntime(
    private val scope: CoroutineScope,
    private val engineFactory: suspend () -> EnforcementEngine,
    private val plans: PlanRepository,
    private val usage: UsageRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
    private val presenter: BlockPresenter,
    /** Bildschirm interaktiv und Gerät entsperrt. */
    private val screenUnlocked: () -> Boolean,
    private val engineDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private sealed interface Command {
        data class Deliver(val event: EnforcementEvent) : Command
        data object Reset : Command
    }

    private val commands = Channel<Command>(Channel.UNLIMITED)
    private val persistQueue = Channel<UsageSegment>(Channel.UNLIMITED)
    private val started = AtomicBoolean(false)
    private val pendingTicks = ConcurrentHashMap<Long, Job>()

    @Volatile
    private var warningsEnabled = true

    private val _restoredPlans = MutableStateFlow<List<Plan>?>(null)

    /** Zustand für das automatische Minimieren einer blockierten App (Option A). */
    private var lastForeground: PackageName? = null
    private var blockedForeground: PackageName? = null
    private var minimizePendingUntilMono: Long? = null
    private var pinnedHomePackage: PackageName? = null

    /** `null`, bis die Pläne nach Start oder Neustart aus der Datenbank in der Engine angekommen sind (ROB-20). */
    val restoredPlans: StateFlow<List<Plan>?> = _restoredPlans

    val isStarted: Boolean get() = started.get()

    /** Idempotent. Baut die Engine, lädt die Pläne aus der Datenbank und beginnt, Ereignisse abzuarbeiten. */
    fun start() {
        if (!started.compareAndSet(false, true)) return
        scope.launch(engineDispatcher) { run() }
    }

    /** Ein Engine-Ereignis einreihen. Thread-sicher, nicht blockierend. */
    fun post(event: EnforcementEvent) {
        commands.trySend(Command.Deliver(event))
    }

    /** Meldet den aktuellen Bildschirmzustand an die Engine (beim Verbinden des Dienstes, nach Reset). */
    fun syncScreenState() {
        post(if (screenUnlocked()) EnforcementEvent.ScreenUnlocked else EnforcementEvent.ScreenOff)
    }

    /**
     * Neue Engine aus der Datenbank aufbauen und die Pläne neu laden. Nach "Alle Daten löschen"
     * aufzurufen (PRIV-24): im Speicher gehaltener Verbrauch und offene Ticks stammen sonst aus
     * den gelöschten Daten. Ohne vorheriges [start] wirkungslos.
     */
    fun reset() {
        if (!started.get()) return // nichts zu erneuern; der nächste start() lädt ohnehin frisch
        commands.trySend(Command.Reset)
    }

    private suspend fun run() = coroutineScope {
        var engine = engineFactory()

        launch { settings.observe().collect { warningsEnabled = it.warningsEnabled } }
        launch { plans.observePlans().collect { post(EnforcementEvent.PlansChanged(it)) } }
        launch(ioDispatcher) {
            for (segment in persistQueue) {
                try {
                    usage.append(segment)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Ein verlorenes Segment darf die Warteschlange nicht beenden; keine Log-Ausgabe (PRIV-14).
                }
            }
        }
        syncScreenState()

        for (command in commands) {
            try {
                when (command) {
                    is Command.Deliver -> deliver(engine, command.event)
                    Command.Reset -> {
                        pendingTicks.values.forEach { it.cancel() }
                        pendingTicks.clear()
                        clearMinimizeState()
                        lastForeground = null
                        _restoredPlans.value = null
                        engine = engineFactory()
                        deliver(engine, EnforcementEvent.PlansChanged(plans.observePlans().first()))
                        syncScreenState()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Ein fehlerhaftes Ereignis darf die Durchsetzung nicht beenden; keine Log-Ausgabe (PRIV-14).
            }
        }
    }

    private suspend fun CoroutineScope.deliver(engine: EnforcementEngine, event: EnforcementEvent) {
        if (event is EnforcementEvent.ForegroundChanged) lastForeground = event.pkg
        val actions = engine.onEvent(event)
        if (event is EnforcementEvent.PlansChanged) _restoredPlans.value = event.plans

        val hasShowBlock = actions.any { it is EnforcementAction.ShowBlock }
        val hasHideBlock = actions.any { it is EnforcementAction.HideBlock }
        val suppressHide = shouldSuppressHide(event, hasShowBlock, hasHideBlock)
        val hideAfterLeavingHome = shouldHideAfterLeavingHome(event, hasShowBlock, hasHideBlock)

        for (action in actions) {
            if (suppressHide && action is EnforcementAction.HideBlock) continue
            execute(action)
        }
        if (hideAfterLeavingHome) withContext(mainDispatcher) { presenter.hideBlock() }

        if (hasShowBlock) {
            blockedForeground = lastForeground
            pinnedHomePackage = null
            minimizePendingUntilMono = clock.monotonicMillis() + MINIMIZE_HIDE_GRACE_MILLIS
        } else if (event is EnforcementEvent.ScreenOff || (hasHideBlock && !suppressHide)) {
            clearMinimizeState()
        }
    }

    /**
     * Nach `ShowBlock` schickt das Overlay die blockierte App direkt in den Hintergrund (`goHome`).
     * Der dadurch ausgelöste Wechsel zum Launcher darf das Overlay nicht sofort wieder schließen.
     */
    private fun shouldSuppressHide(
        event: EnforcementEvent,
        hasShowBlock: Boolean,
        hasHideBlock: Boolean,
    ): Boolean {
        if (event !is EnforcementEvent.ForegroundChanged || hasShowBlock || !hasHideBlock) return false
        val pkg = event.pkg ?: return false
        val pinned = pinnedHomePackage
        if (pinned != null && pkg == pinned) return true
        val pendingUntil = minimizePendingUntilMono ?: return false
        if (clock.monotonicMillis() <= pendingUntil && pkg != blockedForeground) {
            pinnedHomePackage = pkg
            minimizePendingUntilMono = null
            return true
        }
        return false
    }

    /**
     * Weil die Engine beim Wechsel zum Launcher ihren Zustand bereits auf "kein Block" gesetzt hat,
     * schickt sie beim späteren Öffnen einer erlaubten App oder bei Bildschirm-aus kein zweites
     * `HideBlock`. Das räumen wir hier nach.
     */
    private fun shouldHideAfterLeavingHome(
        event: EnforcementEvent,
        hasShowBlock: Boolean,
        hasHideBlock: Boolean,
    ): Boolean {
        val pinned = pinnedHomePackage ?: return false
        val leftHome = when (event) {
            EnforcementEvent.ScreenOff -> true
            is EnforcementEvent.ForegroundChanged -> event.pkg != pinned
            else -> false
        }
        if (!leftHome) return false
        clearMinimizeState()
        return !hasShowBlock && !hasHideBlock
    }

    private fun clearMinimizeState() {
        blockedForeground = null
        minimizePendingUntilMono = null
        pinnedHomePackage = null
    }

    companion object {
        internal const val MINIMIZE_HIDE_GRACE_MILLIS: Long = 1_500L
    }

    private suspend fun CoroutineScope.execute(action: EnforcementAction) {
        when (action) {
            is EnforcementAction.ShowBlock -> withContext(mainDispatcher) {
                presenter.showBlock(action.planId, action.planName, action.resetAtWallMillis, action.nextFreeInSeconds)
            }
            EnforcementAction.HideBlock -> withContext(mainDispatcher) { presenter.hideBlock() }
            is EnforcementAction.ShowWarning -> if (warningsEnabled) {
                withContext(mainDispatcher) { presenter.showWarning(action.planId, action.secondsLeft) }
            }
            is EnforcementAction.PersistSegment -> persistQueue.trySend(action.segment)
            is EnforcementAction.ScheduleTick -> scheduleTick(action.atMonotonicMillis)
        }
    }

    private fun CoroutineScope.scheduleTick(atMonotonicMillis: Long) {
        // Nur aus der Ereignisschleife aufgerufen, daher genügt prüfen-dann-eintragen.
        if (pendingTicks.containsKey(atMonotonicMillis)) return
        val job = launch(start = CoroutineStart.LAZY) {
            var remaining = atMonotonicMillis - clock.monotonicMillis()
            while (remaining > 0) {
                delay(remaining)
                remaining = atMonotonicMillis - clock.monotonicMillis()
            }
            pendingTicks.remove(atMonotonicMillis)
            post(EnforcementEvent.Tick(clock.monotonicMillis()))
        }
        pendingTicks[atMonotonicMillis] = job
        job.start()
    }
}
