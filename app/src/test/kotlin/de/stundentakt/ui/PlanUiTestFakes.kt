package de.stundentakt.ui

import de.stundentakt.data.AppFlags
import de.stundentakt.data.AppFlagsRepository
import de.stundentakt.data.PlanRepository
import de.stundentakt.data.Settings
import de.stundentakt.data.SettingsRepository
import de.stundentakt.data.UsageRepository
import de.stundentakt.domain.PackageName
import de.stundentakt.domain.Plan
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.UsageSegment
import de.stundentakt.ui.apps.AppCatalog
import de.stundentakt.ui.apps.InstalledAppInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

internal class FakePlanRepository(initial: List<Plan> = emptyList()) : PlanRepository {
    val state = MutableStateFlow(initial.associateBy { it.id })
    var writes = 0
        private set
    private var nextId = (initial.maxOfOrNull { it.id.value } ?: 0L) + 1L

    override fun observePlans(): Flow<List<Plan>> = state.map { it.values.toList() }
    override suspend fun plan(id: PlanId): Plan? = state.value[id]
    override suspend fun upsert(plan: Plan): PlanId {
        writes++
        val id = if (plan.id.value == 0L) PlanId(nextId++) else plan.id
        state.value = state.value + (id to plan.copy(id = id))
        return id
    }

    override suspend fun delete(id: PlanId) {
        writes++
        state.value = state.value - id
    }
}

internal class FakeUsageRepository(
    private val segments: MutableList<UsageSegment> = mutableListOf(),
    private val consumedTodayByPlan: MutableMap<PlanId, Int> = mutableMapOf(),
) : UsageRepository {
    override suspend fun segmentsBetween(planId: PlanId, fromWallMillis: Long, toWallMillis: Long): List<UsageSegment> =
        segments.filter { it.planId == planId && it.endWallMillis >= fromWallMillis && it.startWallMillis <= toWallMillis }

    override suspend fun append(segment: UsageSegment) {
        segments.add(segment)
    }

    override suspend fun pruneOlderThan(wallMillis: Long): Int {
        val before = segments.size
        segments.removeAll { it.endWallMillis < wallMillis }
        return before - segments.size
    }

    override suspend fun consumedTodaySeconds(planId: PlanId): Int = consumedTodayByPlan[planId] ?: 0
}

internal class FakeSettingsRepository(initial: Settings = Settings()) : SettingsRepository {
    val state = MutableStateFlow(initial)
    override fun observe(): Flow<Settings> = state
    override suspend fun update(transform: (Settings) -> Settings) {
        state.value = transform(state.value)
    }
}

internal class FakeAppFlagsRepository(initial: AppFlags = AppFlags()) : AppFlagsRepository {
    val state = MutableStateFlow(initial)
    override fun observe(): Flow<AppFlags> = state
    override suspend fun setOnboardingCompleted(completed: Boolean) {
        state.value = state.value.copy(onboardingCompleted = completed)
    }
    override suspend fun setBatteryHintDismissed(dismissed: Boolean) {
        state.value = state.value.copy(batteryHintDismissed = dismissed)
    }
    fun reset() {
        state.value = AppFlags()
    }
}

internal class FakeAppCatalog(
    private val installed: List<InstalledAppInfo> = emptyList(),
) : AppCatalog {
    private val byPackage = installed.associateBy { it.packageName }

    override fun loadSelectableApps(): List<InstalledAppInfo> =
        installed.filter { it.isInstalled }.sortedBy { it.label.lowercase() }

    override fun resolveApps(packages: Set<PackageName>): Map<PackageName, InstalledAppInfo> =
        packages.associateWith { pkg ->
            byPackage[pkg] ?: InstalledAppInfo(pkg, pkg.value, null, isInstalled = false)
        }
}
