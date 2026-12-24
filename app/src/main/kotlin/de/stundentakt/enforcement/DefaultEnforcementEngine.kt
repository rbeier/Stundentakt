package de.stundentakt.enforcement

import de.stundentakt.data.PlanRepository
import de.stundentakt.data.UsageRepository
import de.stundentakt.domain.Clock
import de.stundentakt.domain.ConflictResolver
import de.stundentakt.domain.DefaultQuotaCalculator
import de.stundentakt.domain.PackageName
import de.stundentakt.domain.Plan
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.PlanStatus
import de.stundentakt.domain.QuotaCalculator
import de.stundentakt.domain.TimeJumpDetector
import de.stundentakt.domain.TimeSample
import de.stundentakt.domain.UsageSegment
import de.stundentakt.domain.sample
import kotlinx.coroutines.flow.first
import java.time.ZoneId

/**
 * Zustandsmaschine der Durchsetzung (ARC-23): Ereignis rein, Aktionen raus.
 *
 * Kein Android, keine Ein-/Ausgabe: Die Klasse ruft weder Datenbank noch Overlay noch Alarme
 * auf, sie gibt nur [EnforcementAction]s zurück. Der Verbrauch liegt im Speicher und wird nur
 * geschrieben (per [EnforcementAction.PersistSegment]), nie im Entscheidungspfad gelesen
 * (ROB-22).
 *
 * Zustand (alles privat):
 *  - Pläne und bisherige Segmente (im Speicher, höchstens 24 h alt),
 *  - zuletzt gemeldete Vordergrund-App und Entsperrt-Zustand,
 *  - die laufende Sitzung: pro angerechnetem Plan ein offener Abschnitt ("Slice"),
 *  - der gerade angezeigte Block und die bereits ausgesprochenen Vorwarnungen,
 *  - der zuletzt angeforderte Tick.
 *
 * **Threading (Festlegung, Plan 05 verlässt sich darauf):** [onEvent] ist `@Synchronized`.
 * Die Engine ist damit von beliebigen Threads aufrufbar und verändert ihren Zustand nie
 * nebenläufig. Die *Reihenfolge* der Ereignisse und die Ausführung der zurückgegebenen
 * Aktionen in genau der zurückgegebenen Reihenfolge bleiben Sache des Aufrufers.
 */
class DefaultEnforcementEngine(
    private val clock: Clock,
    initialPlans: List<Plan> = emptyList(),
    initialSegments: List<UsageSegment> = emptyList(),
    screenUnlocked: Boolean = true,
    private val warningsEnabled: () -> Boolean = { true },
    private val calculatorFactory: (Clock) -> QuotaCalculator = { DefaultQuotaCalculator(it) },
) : EnforcementEngine {

    private class OpenSlice(val planId: PlanId, val startWall: Long, val startMono: Long, val bootId: String)

    private class ShownBlock(
        val planId: PlanId,
        val planName: String,
        val resetAtWall: Long?,
        val freeAtMono: Long?,
    )

    private val calculator = calculatorFactory(clock)
    private val resolver = ConflictResolver(calculator)
    private val jumpDetector = TimeJumpDetector()

    private var plans: List<Plan> = initialPlans
    private val stored = HashMap<PlanId, MutableList<UsageSegment>>()
    private val open = LinkedHashMap<PlanId, OpenSlice>()
    private val warned = HashSet<PlanId>()

    private var foreground: PackageName? = null
    private var unlocked: Boolean = screenUnlocked
    private var checkpointMono: Long = 0L
    private var shown: ShownBlock? = null
    private var scheduledTickMono: Long? = null

    init {
        val known = initialPlans.map { it.id }.toSet()
        initialSegments.filter { it.planId in known }.forEach { stored.getOrPut(it.planId) { mutableListOf() } += it }
    }

    @Synchronized
    override fun onEvent(event: EnforcementEvent): List<EnforcementAction> {
        val out = mutableListOf<EnforcementAction>()
        val now = clock.sample()
        if (scheduledTickMono?.let { it <= now.monotonicMillis } == true) scheduledTickMono = null

        when (event) {
            is EnforcementEvent.ForegroundChanged -> foreground = event.pkg
            EnforcementEvent.ScreenOff -> unlocked = false
            EnforcementEvent.ScreenUnlocked -> unlocked = true
            is EnforcementEvent.PlansChanged -> applyPlans(event.plans)
            is EnforcementEvent.Tick -> Unit
            EnforcementEvent.TimeChanged -> {
                // Abschnitte an der Sprungstelle trennen; der alte Tick passt nicht mehr (Wanduhr
                // und monotone Achse sind gegeneinander verschoben).
                cutAll(now, out)
                scheduledTickMono = null
            }
        }
        reconcile(now, out, forceShowBlock = event is EnforcementEvent.ForegroundChanged)
        return out
    }

    // --- Pläne -------------------------------------------------------------------------

    private fun applyPlans(newPlans: List<Plan>) {
        plans = newPlans
        val ids = newPlans.map { it.id }.toSet()
        stored.keys.retainAll(ids)
        warned.retainAll(ids)
        // Abschnitte gelöschter Pläne verwerfen: das Repository würde sie ohnehin ablehnen.
        open.keys.retainAll(ids)
    }

    // --- Kern --------------------------------------------------------------------------

    private fun reconcile(now: TimeSample, out: MutableList<EnforcementAction>, forceShowBlock: Boolean = false) {
        if (open.isNotEmpty() && now.monotonicMillis - checkpointMono >= PERSIST_INTERVAL_MILLIS) {
            cutAll(now, out)
        }

        val app = foreground
        val eligible = unlocked && app != null
        val evaluation = if (eligible) resolver.evaluate(app!!, plans, segmentsByPlan(now)) else null
        val blocking = evaluation?.blocking
        val accrual = if (evaluation != null && blocking == null) evaluation.accrualPlanIds.toSet() else emptySet()

        // Sitzung angleichen: Abschnitte beenden, die nicht mehr anzurechnen sind, neue beginnen.
        for ((id, slice) in open.toList()) {
            if (id !in accrual) {
                closeSlice(now, slice, out)
                open.remove(id)
            }
        }
        if (open.isEmpty() && accrual.isNotEmpty()) checkpointMono = now.monotonicMillis
        for (id in accrual) {
            if (id !in open) open[id] = OpenSlice(id, now.wallMillis, now.monotonicMillis, now.bootId)
        }

        syncBlock(now, blocking, forceShowBlock, out)
        if (evaluation != null && blocking == null) warn(evaluation.statuses, out)
        scheduleTick(now, app.takeIf { eligible }, accrual, evaluation?.statuses.orEmpty(), out)
        prune(now)
    }

    private fun segmentsByPlan(now: TimeSample): Map<PlanId, List<UsageSegment>> =
        plans.associate { it.id to segmentsOf(it.id, now, extraMillis = 0L) }

    /** Gespeicherte Segmente eines Plans plus der laufende Abschnitt bis [now] (+ [extraMillis]). */
    private fun segmentsOf(id: PlanId, now: TimeSample, extraMillis: Long): List<UsageSegment> {
        val base = stored[id].orEmpty()
        val slice = open[id] ?: return base
        val end = sliceSegment(slice, now.monotonicMillis + extraMillis, now.wallMillis + extraMillis)
        return if (end == null) base else base + end
    }

    private fun sliceSegment(slice: OpenSlice, endMono: Long, endWall: Long): UsageSegment? {
        val monoDelta = endMono - slice.startMono
        if (monoDelta <= 0L) return null
        val jump = jumpDetector.detect(endWall - slice.startWall, monoDelta)
        // MEAS-12: bei Zeitsprung gilt die monotone Dauer; die Wanduhr bleibt auf der alten Achse.
        val wallEnd = if (jump != null) slice.startWall + monoDelta else endWall
        return UsageSegment(slice.planId, slice.startWall, wallEnd, slice.startMono, endMono, slice.bootId)
    }

    // --- Abschnitte --------------------------------------------------------------------

    private fun closeSlice(now: TimeSample, slice: OpenSlice, out: MutableList<EnforcementAction>) {
        if (slice.bootId != now.bootId) return
        val segment = sliceSegment(slice, now.monotonicMillis, now.wallMillis) ?: return
        stored.getOrPut(slice.planId) { mutableListOf() } += segment
        if (plans.any { it.id == slice.planId }) out += EnforcementAction.PersistSegment(segment)
    }

    /** Sichert alle offenen Abschnitte und setzt sie ab jetzt fort (MEAS-05, Zeitsprung). */
    private fun cutAll(now: TimeSample, out: MutableList<EnforcementAction>) {
        for ((id, slice) in open.toList()) {
            closeSlice(now, slice, out)
            open[id] = OpenSlice(id, now.wallMillis, now.monotonicMillis, now.bootId)
        }
        checkpointMono = now.monotonicMillis
    }

    // --- Blockade ----------------------------------------------------------------------

    private fun syncBlock(
        now: TimeSample,
        blocking: de.stundentakt.domain.Blocking?,
        forceShow: Boolean,
        out: MutableList<EnforcementAction>,
    ) {
        val current = shown
        if (blocking == null) {
            if (current != null) {
                out += EnforcementAction.HideBlock
                shown = null
            }
            return
        }
        val status = blocking.status
        val next = ShownBlock(
            planId = blocking.plan.id,
            planName = blocking.plan.name,
            resetAtWall = status.resetAtWallMillis,
            freeAtMono = status.nextFreeInSeconds?.let { now.monotonicMillis + it * 1000L },
        )
        if (!forceShow && current != null && sameBlock(current, next)) return
        shown = next
        out += EnforcementAction.ShowBlock(
            planId = next.planId,
            planName = next.planName,
            resetAtWallMillis = status.resetAtWallMillis,
            nextFreeInSeconds = status.nextFreeInSeconds,
        )
    }

    /** Gleiche Anzeige, solange sich nur die Rundung der Restsekunden bewegt hat. */
    private fun sameBlock(a: ShownBlock, b: ShownBlock): Boolean =
        a.planId == b.planId && a.planName == b.planName &&
            near(a.resetAtWall, b.resetAtWall) && near(a.freeAtMono, b.freeAtMono)

    private fun near(a: Long?, b: Long?): Boolean =
        if (a == null || b == null) a == b else kotlin.math.abs(a - b) <= BLOCK_TOLERANCE_MILLIS

    // --- Vorwarnung (MEAS-42, MEAS-43) -------------------------------------------------

    private fun warn(statuses: List<PlanStatus>, out: MutableList<EnforcementAction>) {
        if (!warningsEnabled()) return
        for (status in statuses) {
            val plan = plans.firstOrNull { it.id == status.planId } ?: continue
            val threshold = warnThreshold(plan)
            if (status.remainingSeconds > threshold) {
                warned -= plan.id // neues Fenster bzw. wieder Luft: Vorwarnung ist wieder scharf
            } else if (!status.exhausted && threshold > 0 && warned.add(plan.id)) {
                out += EnforcementAction.ShowWarning(plan.id, status.remainingSeconds)
            }
        }
    }

    private fun warnThreshold(plan: Plan): Int =
        if (plan.quotaSeconds < SHORT_QUOTA_SECONDS) plan.quotaSeconds / 2 else WARN_SECONDS

    // --- Tick-Planung ------------------------------------------------------------------

    /**
     * Der früheste Zeitpunkt, zu dem sich ohne weitere Ereignisse etwas ändert. Kein Polling:
     * ohne überwachte Vordergrund-App, bei gesperrtem Bildschirm oder ohne Pläne ist keiner
     * nötig.
     */
    private fun scheduleTick(
        now: TimeSample,
        app: PackageName?,
        accrual: Set<PlanId>,
        statuses: List<PlanStatus>,
        out: MutableList<EnforcementAction>,
    ) {
        if (app == null) return
        val candidates = mutableListOf<Long>()
        for (plan in plans) {
            if (app !in plan.apps || !plan.enabled) continue
            val segments = segmentsOf(plan.id, now, 0L)
            val change = calculator.nextStatusChangeMonotonic(plan, segments)
            change?.let { candidates += it }
            if (plan.id in accrual) {
                val status = statuses.firstOrNull { it.planId == plan.id } ?: continue
                predict(plan, status, now, change, candidates)
            }
        }
        if (open.isNotEmpty()) candidates += checkpointMono + PERSIST_INTERVAL_MILLIS

        val desired = candidates.filter { it > now.monotonicMillis }.minOrNull() ?: return
        val pending = scheduledTickMono
        if (pending == null || desired < pending) {
            scheduledTickMono = desired
            out += EnforcementAction.ScheduleTick(desired)
        }
    }

    /**
     * Sagt für einen laufenden Plan voraus, wann bei durchgehender Nutzung die Vorwarnung und
     * die Erschöpfung eintreten. Die Berechnung läuft über denselben [QuotaCalculator] mit einer
     * um den Versatz verschobenen Uhr, damit der Tick auf die Millisekunde mit dem späteren
     * Status übereinstimmt und die Engine keine eigene Kontingentlogik enthält.
     */
    private fun predict(plan: Plan, status: PlanStatus, now: TimeSample, change: Long?, into: MutableList<Long>) {
        val bound = status.remainingSeconds * 1000L + 1000L
        val untilChange = change?.minus(now.monotonicMillis)
        val limit = if (untilChange != null && untilChange < bound) untilChange else bound
        if (limit <= 0L) return

        fun statusAt(offset: Long): PlanStatus {
            val probe = calculatorFactory(ShiftedClock(clock, offset))
            return probe.status(plan, segmentsOf(plan.id, now, offset))
        }

        firstOffset(limit) { statusAt(it).exhausted }?.let { into += now.monotonicMillis + it }
        val threshold = warnThreshold(plan)
        if (threshold > 0 && warningsEnabled() && plan.id !in warned && status.remainingSeconds > threshold) {
            firstOffset(limit) { statusAt(it).remainingSeconds <= threshold }?.let { into += now.monotonicMillis + it }
        }
        // Gleitend kann die Erschöpfung später liegen als die Schranke (Segmente fallen heraus):
        // dann neu bewerten, sobald die Schranke erreicht ist.
        if (limit == bound) into += now.monotonicMillis + limit
    }

    /** Kleinster Versatz in (0, [limit]], für den [predicate] gilt; Annahme: monoton. */
    private fun firstOffset(limit: Long, predicate: (Long) -> Boolean): Long? {
        if (!predicate(limit)) return null
        var lo = 0L
        var hi = limit
        while (hi - lo > 1) {
            val mid = lo + (hi - lo) / 2
            if (predicate(mid)) hi = mid else lo = mid
        }
        return hi
    }

    // --- Aufbewahrung im Speicher ------------------------------------------------------

    /** Segmente, die älter als 24 h sind, tragen zu keinem Fenster mehr bei (MEAS-32). */
    private fun prune(now: TimeSample) {
        for (list in stored.values) {
            list.removeAll { segment ->
                if (segment.bootId == now.bootId) {
                    segment.endMonotonicMillis < now.monotonicMillis - RETENTION_MILLIS
                } else {
                    maxOf(segment.endWallMillis, segment.startWallMillis + (segment.endMonotonicMillis - segment.startMonotonicMillis)) <
                        now.wallMillis - RETENTION_MILLIS
                }
            }
        }
    }

    companion object {
        const val PERSIST_INTERVAL_MILLIS: Long = 15_000L
        private const val RETENTION_MILLIS: Long = 24 * 3_600_000L
        private const val WARN_SECONDS = 60
        private const val SHORT_QUOTA_SECONDS = 120
        private const val BLOCK_TOLERANCE_MILLIS = 1_000L

        /**
         * Baut die Engine aus der Datenbank: Pläne und die Segmente der letzten 24 h (ROB-20).
         * Verbrauch bleibt so über einen Prozessneustart erhalten; eine zuvor laufende Sitzung
         * gilt mit ihrem letzten gesicherten Stand als beendet (ROB-03).
         */
        suspend fun restore(
            clock: Clock,
            planRepository: PlanRepository,
            usageRepository: UsageRepository,
            screenUnlocked: Boolean = true,
            warningsEnabled: () -> Boolean = { true },
        ): DefaultEnforcementEngine {
            val plans = planRepository.observePlans().first()
            val now = clock.wallClockMillis()
            // Obergrenze großzügig: eine zurückgestellte Uhr hat Segmente "in der Zukunft" hinterlassen.
            val segments = plans.flatMap {
                usageRepository.segmentsBetween(it.id, now - RETENTION_MILLIS, now + RETENTION_MILLIS * 2)
            }
            return DefaultEnforcementEngine(clock, plans, segments, screenUnlocked, warningsEnabled)
        }
    }
}

/** Uhr, die gegenüber [base] um [offsetMillis] vorgeht; nur für Vorausberechnungen. */
private class ShiftedClock(private val base: Clock, private val offsetMillis: Long) : Clock {
    override fun wallClockMillis() = base.wallClockMillis() + offsetMillis
    override fun monotonicMillis() = base.monotonicMillis() + offsetMillis
    override fun zone(): ZoneId = base.zone()
    override fun bootId() = base.bootId()
}
