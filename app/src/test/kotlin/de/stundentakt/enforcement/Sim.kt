package de.stundentakt.enforcement

import de.stundentakt.domain.ActivePeriod
import de.stundentakt.domain.FakeClock
import de.stundentakt.domain.PKG_A
import de.stundentakt.domain.PKG_B
import de.stundentakt.domain.PackageName
import de.stundentakt.domain.Plan
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.UsageSegment
import de.stundentakt.domain.WindowMode
import de.stundentakt.domain.durationMillis
import de.stundentakt.domain.hm
import de.stundentakt.domain.plan
import de.stundentakt.domain.utc
import java.time.DayOfWeek

/**
 * Testrahmen: spielt die Rolle von Plan 05. Er führt Aktionen aus, merkt sich geplante Ticks
 * (als Warteschlange, strenger als ein einzelner Slot) und lässt die [FakeClock] von Tick zu
 * Tick springen. Es wird nie echt gewartet.
 */
internal class Sim(
    plans: List<Plan>,
    segments: List<UsageSegment> = emptyList(),
    unlocked: Boolean = true,
    val clock: FakeClock = FakeClock(wall = utc(22, 10, 0), mono = 1_000_000L), // Di 22.12.2026 10:00
    warnings: () -> Boolean = { true },
) {
    class Logged(val atMillis: Long, val action: EnforcementAction)

    val engine = DefaultEnforcementEngine(clock, plans, segments, unlocked, warnings)
    val start = clock.mono
    val log = mutableListOf<Logged>()
    private val ticks = sortedSetOf<Long>()
    var scheduledTickCount = 0
        private set

    /** Millisekunden seit Testbeginn. */
    val elapsed: Long get() = clock.mono - start

    fun send(event: EnforcementEvent): List<EnforcementAction> {
        val actions = engine.onEvent(event)
        for (a in actions) {
            log += Logged(elapsed, a)
            if (a is EnforcementAction.ScheduleTick) {
                ticks += a.atMonotonicMillis
                scheduledTickCount++
            }
        }
        return actions
    }

    fun open(pkg: PackageName?) = send(EnforcementEvent.ForegroundChanged(pkg))

    /** Lässt Zeit vergehen und liefert dabei jeden geplanten Tick pünktlich aus. */
    fun runFor(millis: Long) {
        val target = clock.mono + millis
        while (true) {
            val next = ticks.firstOrNull { it <= target } ?: break
            ticks.remove(next)
            if (next > clock.mono) clock.advanceMillis(next - clock.mono)
            send(EnforcementEvent.Tick(clock.mono))
        }
        if (target > clock.mono) clock.advanceMillis(target - clock.mono)
    }

    fun runSeconds(seconds: Long) = runFor(seconds * 1000)

    inline fun <reified T : EnforcementAction> all(): List<Logged> = log.filter { it.action is T }

    val blocks get() = all<EnforcementAction.ShowBlock>()
    val warnings get() = all<EnforcementAction.ShowWarning>()
    val hides get() = all<EnforcementAction.HideBlock>()

    val persisted: List<UsageSegment>
        get() = log.mapNotNull { (it.action as? EnforcementAction.PersistSegment)?.segment }

    fun persistedMillis(planId: Long = 1): Long =
        persisted.filter { it.planId == PlanId(planId) }.sumOf { it.durationMillis }
}

internal val ALL_DAYS: Set<DayOfWeek> = DayOfWeek.values().toSet()

internal fun period(fromHour: Int, fromMinute: Int, toHour: Int, toMinute: Int) =
    ActivePeriod(ALL_DAYS, hm(fromHour, fromMinute), hm(toHour, toMinute))

internal fun slidingPlan(id: Long = 1, windowSeconds: Int = 3600, quotaSeconds: Int = 300, apps: Set<PackageName> = setOf(PKG_A)) =
    plan(id = id, mode = WindowMode.SLIDING, windowSeconds = windowSeconds, quotaSeconds = quotaSeconds, apps = apps)

internal val LAUNCHER = PackageName("com.example.launcher")
internal val OTHER = PKG_B
