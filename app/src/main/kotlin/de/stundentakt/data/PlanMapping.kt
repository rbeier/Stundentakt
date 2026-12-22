package de.stundentakt.data

import de.stundentakt.data.db.ActivePeriodEntity
import de.stundentakt.data.db.PlanAppEntity
import de.stundentakt.data.db.PlanEntity
import de.stundentakt.data.db.PlanWithDetails
import de.stundentakt.data.db.UsageSegmentEntity
import de.stundentakt.domain.ActivePeriod
import de.stundentakt.domain.PackageName
import de.stundentakt.domain.Plan
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.UsageSegment
import de.stundentakt.domain.WindowMode
import java.time.DayOfWeek

/** Abbildung Room-Entität <-> Domänenmodell. Reine Funktionen, ohne Android. */

/** Ein neuer Plan hat `PlanId(0)`; die Datenbank vergibt die ID. */
internal const val NEW_PLAN_ID = 0L

internal fun PlanWithDetails.toDomain(): Plan = Plan(
    id = PlanId(plan.id),
    name = plan.name,
    enabled = plan.enabled,
    apps = apps.mapTo(LinkedHashSet()) { PackageName(it.packageName) },
    windowMode = WindowMode.valueOf(plan.windowMode),
    windowLengthSeconds = plan.windowLengthSeconds,
    quotaSeconds = plan.quotaSeconds,
    activePeriods = periods.sortedBy { it.position }.map { it.toDomain() },
)

internal fun Plan.toEntity(): PlanEntity = PlanEntity(
    id = id.value,
    name = name,
    enabled = enabled,
    windowMode = windowMode.name,
    windowLengthSeconds = windowLengthSeconds,
    quotaSeconds = quotaSeconds,
)

internal fun Plan.appEntities(planId: Long): List<PlanAppEntity> =
    apps.map { PlanAppEntity(planId, it.value) }

internal fun Plan.periodEntities(planId: Long): List<ActivePeriodEntity> =
    activePeriods.mapIndexed { index, period ->
        ActivePeriodEntity(
            id = 0,
            planId = planId,
            position = index,
            daysMask = period.days.toMask(),
            startMinuteOfDay = period.startMinuteOfDay,
            endMinuteOfDay = period.endMinuteOfDay,
        )
    }

private fun ActivePeriodEntity.toDomain() = ActivePeriod(
    days = daysMask.toDays(),
    startMinuteOfDay = startMinuteOfDay,
    endMinuteOfDay = endMinuteOfDay,
)

internal fun Set<DayOfWeek>.toMask(): Int = fold(0) { mask, day -> mask or (1 shl (day.value - 1)) }

internal fun Int.toDays(): Set<DayOfWeek> =
    DayOfWeek.entries.filterTo(LinkedHashSet()) { this and (1 shl (it.value - 1)) != 0 }

internal fun UsageSegmentEntity.toDomain() = UsageSegment(
    planId = PlanId(planId),
    startWallMillis = startWallMillis,
    endWallMillis = endWallMillis,
    startMonotonicMillis = startMonotonicMillis,
    endMonotonicMillis = endMonotonicMillis,
    bootId = bootId,
)

internal fun UsageSegment.toEntity() = UsageSegmentEntity(
    id = 0,
    planId = planId.value,
    startWallMillis = startWallMillis,
    endWallMillis = endWallMillis,
    startMonotonicMillis = startMonotonicMillis,
    endMonotonicMillis = endMonotonicMillis,
    bootId = bootId,
)
