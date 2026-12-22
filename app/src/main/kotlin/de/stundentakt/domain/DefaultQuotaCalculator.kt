package de.stundentakt.domain

/**
 * Standardimplementierung des [QuotaCalculator]-Vertrags. Zustandslos: liest nur die
 * [Clock] und die übergebenen Segmente, speichert und beobachtet nichts.
 *
 * Festlegungen der Umsetzung (siehe Plan 02, "Entscheidungen (Umsetzung)"):
 *  - Verbrauch wird intern in Millisekunden summiert; `consumedSeconds` rundet auf,
 *    `remainingSeconds` ab. Erschöpft ist ein Plan, sobald keine volle Sekunde mehr frei ist
 *    (MEAS-04: Auflösung 1 s).
 *  - `exhausted` ist nur wahr, wenn der Plan jetzt gilt (PLAN-35). Verbrauch wird auch
 *    außerhalb der Geltungszeit ausgewiesen, er läuft dort nicht zurück (PLAN-36).
 *  - Segmente werden so gezählt, wie sie aufgezeichnet wurden; sie an Grenzen der
 *    Geltungszeit zu beenden ist Aufgabe der Durchsetzung (PLAN-37).
 */
class DefaultQuotaCalculator(
    private val clock: Clock,
    private val periods: ActivePeriodEvaluator = ActivePeriodEvaluator(),
    private val fixed: FixedWindowCalculator = FixedWindowCalculator(),
    private val sliding: SlidingWindowCalculator = SlidingWindowCalculator(),
) : QuotaCalculator {

    override fun isApplicableNow(plan: Plan): Boolean =
        plan.enabled && periods.isActive(plan.activePeriods, clock.wallClockMillis(), clock.zone())

    override fun status(plan: Plan, segments: List<UsageSegment>): PlanStatus {
        val now = clock.sample()
        val own = segments.filter { it.planId == plan.id }
        val applicable = applicable(plan, now)
        return when (plan.windowMode) {
            WindowMode.FIXED -> fixedStatus(plan, own, now, applicable)
            WindowMode.SLIDING -> slidingStatus(plan, own, now, applicable)
        }
    }

    override fun nextStatusChangeMonotonic(plan: Plan, segments: List<UsageSegment>): Long? {
        if (!plan.enabled) return null
        val now = clock.sample()
        val own = segments.filter { it.planId == plan.id }
        val applicability = periods.nextTransition(plan.activePeriods, now.wallMillis, clock.zone())
            ?.let { now.monotonicMillis + (it - now.wallMillis) }
        val usage = when (plan.windowMode) {
            WindowMode.FIXED -> fixedChange(plan, own, now)
            WindowMode.SLIDING -> slidingChange(plan, own, now)
        }
        return listOfNotNull(applicability, usage).minOrNull()
    }

    private fun applicable(plan: Plan, now: TimeSample) =
        plan.enabled && periods.isActive(plan.activePeriods, now.wallMillis, clock.zone())

    // --- FIXED -------------------------------------------------------------------------

    private class Fixed(val binding: AnchoredWindow, val remainingMs: Long)

    private fun evaluateFixed(plan: Plan, segments: List<UsageSegment>, now: TimeSample): Fixed {
        val quotaMs = plan.quotaSeconds * 1000L
        val alive = fixed.aliveWindows(plan.windowLengthSeconds, segments, now, clock.zone())
            .map { it to (quotaMs - it.consumedMillis).coerceAtLeast(0L) }
        // Strengste Lesart: ist irgendein lebendes Fenster erschöpft, sperrt das, bis das
        // späteste dieser Fenster endet. Sonst zählt das mit dem kleinsten Rest.
        val exhausted = alive.filter { it.second < MS_PER_SECOND }
        val (window, remaining) = if (exhausted.isNotEmpty()) {
            exhausted.maxBy { it.first.endMonotonicMillis }
        } else {
            alive.sortedWith(compareBy({ it.second }, { -it.first.endMonotonicMillis })).first()
        }
        return Fixed(window, remaining)
    }

    private fun fixedStatus(plan: Plan, segments: List<UsageSegment>, now: TimeSample, applicable: Boolean): PlanStatus {
        val evaluation = evaluateFixed(plan, segments, now)
        val window = evaluation.binding
        val remainingMs = evaluation.remainingMs
        val remainingSeconds = (remainingMs / MS_PER_SECOND).toInt()
        return PlanStatus(
            planId = plan.id,
            applicable = applicable,
            consumedSeconds = ceilDiv(window.consumedMillis, MS_PER_SECOND).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            remainingSeconds = remainingSeconds,
            exhausted = applicable && remainingSeconds == 0,
            // Ende im Bezugssystem der aktuellen Wanduhr, auf Basis der monotonen Endzeit.
            resetAtWallMillis = now.wallMillis + (window.endMonotonicMillis - now.monotonicMillis),
            nextFreeInSeconds = null,
        )
    }

    private fun fixedChange(plan: Plan, segments: List<UsageSegment>, now: TimeSample): Long? {
        val binding = evaluateFixed(plan, segments, now).binding
        // Nur ein Fenster mit Verbrauch ändert beim Enden den Status; ein leeres nicht.
        return if (binding.consumedMillis > 0) binding.endMonotonicMillis else null
    }

    // --- SLIDING -----------------------------------------------------------------------

    private fun slidingStatus(plan: Plan, segments: List<UsageSegment>, now: TimeSample, applicable: Boolean): PlanStatus {
        val quotaMs = plan.quotaSeconds * 1000L
        val consumedMs = sliding.consumedMillis(plan.windowLengthSeconds, segments, now)
        val remainingSeconds = ((quotaMs - consumedMs).coerceAtLeast(0L) / MS_PER_SECOND).toInt()
        val exhausted = applicable && remainingSeconds == 0
        val nextFree = if (exhausted) {
            sliding.freeAtMonotonic(plan.windowLengthSeconds, quotaMs, MS_PER_SECOND, segments, now)
                ?.let { ceilDiv(it - now.monotonicMillis, MS_PER_SECOND).toInt() }
        } else {
            null
        }
        return PlanStatus(
            planId = plan.id,
            applicable = applicable,
            consumedSeconds = ceilDiv(consumedMs, MS_PER_SECOND).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            remainingSeconds = remainingSeconds,
            exhausted = exhausted,
            resetAtWallMillis = null,
            nextFreeInSeconds = nextFree,
        )
    }

    private fun slidingChange(plan: Plan, segments: List<UsageSegment>, now: TimeSample): Long? {
        if (!status(plan, segments).exhausted) return null
        return sliding.freeAtMonotonic(plan.windowLengthSeconds, plan.quotaSeconds * 1000L, MS_PER_SECOND, segments, now)
    }

    private companion object {
        const val MS_PER_SECOND = 1000L
    }
}
