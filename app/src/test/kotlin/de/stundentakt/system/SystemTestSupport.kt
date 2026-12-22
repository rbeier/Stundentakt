package de.stundentakt.system

import de.stundentakt.data.PlanRepository
import de.stundentakt.data.Settings
import de.stundentakt.data.SettingsRepository
import de.stundentakt.data.UsageRepository
import de.stundentakt.domain.Plan
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.UsageSegment
import de.stundentakt.enforcement.EnforcementAction
import de.stundentakt.enforcement.EnforcementEngine
import de.stundentakt.enforcement.EnforcementEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Engine-Fake: protokolliert Ereignisse, Antworten sind pro Ereignis skriptbar. */
class RecordingEngine(
    private val respond: (EnforcementEvent) -> List<EnforcementAction> = { emptyList() },
) : EnforcementEngine {
    val events = mutableListOf<EnforcementEvent>()
    override fun onEvent(event: EnforcementEvent): List<EnforcementAction> {
        events += event
        return respond(event)
    }
}

class FakePlanRepository(initial: List<Plan> = emptyList()) : PlanRepository {
    val plans = MutableStateFlow(initial)
    override fun observePlans(): Flow<List<Plan>> = plans
    override suspend fun plan(id: PlanId): Plan? = plans.value.firstOrNull { it.id == id }
    override suspend fun upsert(plan: Plan): PlanId = plan.id.also { plans.value = plans.value.filter { p -> p.id != it } + plan }
    override suspend fun delete(id: PlanId) {
        plans.value = plans.value.filter { it.id != id }
    }
}

class FakeUsageRepository : UsageRepository {
    val appended = mutableListOf<UsageSegment>()
    override suspend fun segmentsBetween(planId: PlanId, fromWallMillis: Long, toWallMillis: Long) = emptyList<UsageSegment>()
    override suspend fun append(segment: UsageSegment) {
        appended += segment
    }
    override suspend fun pruneOlderThan(wallMillis: Long) = 0
    override suspend fun consumedTodaySeconds(planId: PlanId) = 0
}

class FakeSettingsRepository(initial: Settings = Settings()) : SettingsRepository {
    val state = MutableStateFlow(initial)
    override fun observe(): Flow<Settings> = state
    override suspend fun update(transform: (Settings) -> Settings) {
        state.value = transform(state.value)
    }
}

class RecordingPresenter : BlockPresenter {
    val calls = mutableListOf<String>()
    override fun showBlock(planId: PlanId, planName: String, resetAtWallMillis: Long?, nextFreeInSeconds: Int?) {
        calls += "show:${planId.value}:$planName:$resetAtWallMillis:$nextFreeInSeconds"
    }
    override fun hideBlock() {
        calls += "hide"
    }
    override fun showWarning(planId: PlanId, secondsLeft: Int) {
        calls += "warn:${planId.value}:$secondsLeft"
    }
}
