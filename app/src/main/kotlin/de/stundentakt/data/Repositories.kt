package de.stundentakt.data

import de.stundentakt.domain.Plan
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.UsageSegment
import kotlinx.coroutines.flow.Flow

// Schnittstellenvertrag "Persistenz" aus docs/plans/README.md - unverändert übernommen.

interface PlanRepository {
    fun observePlans(): Flow<List<Plan>>
    suspend fun plan(id: PlanId): Plan?
    suspend fun upsert(plan: Plan): PlanId
    suspend fun delete(id: PlanId)
}

interface UsageRepository {
    /** Segmente, die das Intervall schneiden. Nur für die Abrechnung, nie für Statistik. */
    suspend fun segmentsBetween(planId: PlanId, fromWallMillis: Long, toWallMillis: Long): List<UsageSegment>
    suspend fun append(segment: UsageSegment)
    suspend fun pruneOlderThan(wallMillis: Long): Int
    suspend fun consumedTodaySeconds(planId: PlanId): Int
}

data class Settings(
    val frictionWaitSeconds: Int = 90,
    val minJustificationChars: Int = 120,
    val unlockWindowSeconds: Int = 300,
    val warningsEnabled: Boolean = true,
)

interface SettingsRepository {
    fun observe(): Flow<Settings>
    suspend fun update(transform: (Settings) -> Settings)
}
