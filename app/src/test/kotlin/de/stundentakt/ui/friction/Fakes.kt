package de.stundentakt.ui.friction

import de.stundentakt.data.PlanRepository
import de.stundentakt.data.Settings
import de.stundentakt.data.SettingsRepository
import de.stundentakt.domain.Plan
import de.stundentakt.domain.PackageName
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.WindowMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

internal class InMemoryPlanRepository(initial: List<Plan> = emptyList()) : PlanRepository {
    val plans = MutableStateFlow(initial.associateBy { it.id })
    var writes = 0
        private set
    private var nextId = (initial.maxOfOrNull { it.id.value } ?: 0) + 1

    override fun observePlans(): Flow<List<Plan>> = plans.map { it.values.toList() }
    override suspend fun plan(id: PlanId): Plan? = plans.value[id]
    override suspend fun upsert(plan: Plan): PlanId {
        writes++
        val id = if (plan.id.value == 0L) PlanId(nextId++) else plan.id
        plans.value = plans.value + (id to plan.copy(id = id))
        return id
    }

    override suspend fun delete(id: PlanId) {
        writes++
        plans.value = plans.value - id
    }
}

internal class InMemorySettingsRepository(initial: Settings = Settings()) : SettingsRepository {
    val state = MutableStateFlow(initial)
    override fun observe(): Flow<Settings> = state
    override suspend fun update(transform: (Settings) -> Settings) {
        state.value = transform(state.value)
    }
}

internal fun testPlan(id: Long, name: String = "Plan $id") = Plan(
    id = PlanId(id),
    name = name,
    enabled = true,
    apps = setOf(PackageName("com.example.a")),
    windowMode = WindowMode.FIXED,
    windowLengthSeconds = 3600,
    quotaSeconds = 300,
    activePeriods = emptyList(),
)
