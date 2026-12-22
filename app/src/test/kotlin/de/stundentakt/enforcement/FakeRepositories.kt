package de.stundentakt.enforcement

import de.stundentakt.data.PlanRepository
import de.stundentakt.data.UsageRepository
import de.stundentakt.domain.Plan
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.UsageSegment
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

internal class FakePlanRepository(private val plans: List<Plan>) : PlanRepository {
    override fun observePlans(): Flow<List<Plan>> = flowOf(plans)
    override suspend fun plan(id: PlanId): Plan? = plans.firstOrNull { it.id == id }
    override suspend fun upsert(plan: Plan): PlanId = plan.id
    override suspend fun delete(id: PlanId) = Unit
}

internal class FakeUsageRepository(private val segments: List<UsageSegment>) : UsageRepository {
    override suspend fun segmentsBetween(planId: PlanId, fromWallMillis: Long, toWallMillis: Long): List<UsageSegment> =
        segments.filter { it.planId == planId && it.endWallMillis >= fromWallMillis && it.startWallMillis < toWallMillis }

    override suspend fun append(segment: UsageSegment) = Unit
    override suspend fun pruneOlderThan(wallMillis: Long): Int = 0
    override suspend fun consumedTodaySeconds(planId: PlanId): Int = 0
}
