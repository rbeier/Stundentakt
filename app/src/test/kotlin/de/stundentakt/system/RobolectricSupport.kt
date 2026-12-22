package de.stundentakt.system

import android.content.Context
import de.stundentakt.AppContainer
import de.stundentakt.StundentaktApp
import de.stundentakt.data.RetentionCleaner
import de.stundentakt.data.UsageRepository
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.UsageSegment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout

/** Zählt Löschaufrufe; wartet ohne Schlafen auf den n-ten (Zustand statt Zeit). */
class CountingUsageRepository : UsageRepository {
    val cutoffs = mutableListOf<Long>()
    private val count = MutableStateFlow(0)
    override suspend fun segmentsBetween(planId: PlanId, fromWallMillis: Long, toWallMillis: Long) = emptyList<UsageSegment>()
    override suspend fun append(segment: UsageSegment) = Unit
    override suspend fun consumedTodaySeconds(planId: PlanId) = 0
    override suspend fun pruneOlderThan(wallMillis: Long): Int {
        synchronized(cutoffs) { cutoffs += wallMillis }
        count.value += 1
        return 0
    }
    suspend fun awaitPrunes(n: Int) = withTimeout(10_000) { count.first { it >= n } }
}

/** Container mit Fakes; `enforcement` läuft vollständig synchron (Unconfined). */
class SystemTestContainer(context: Context, scope: CoroutineScope) : AppContainer(context, scope) {
    val engine = RecordingEngine()
    val presenter = RecordingPresenter()
    val plansRepo = FakePlanRepository(listOf(de.stundentakt.domain.plan(id = 1)))
    val usage = CountingUsageRepository()
    var unlocked = true

    override val usageRepository: UsageRepository get() = usage
    override val retentionCleaner: RetentionCleaner by lazy { RetentionCleaner(usage, clock) }
    override fun screenUnlocked() = unlocked

    override val enforcement: EnforcementRuntime by lazy {
        EnforcementRuntime(
            scope = scope,
            engineFactory = { engine },
            plans = plansRepo,
            usage = FakeUsageRepository(),
            settings = FakeSettingsRepository(),
            clock = clock,
            presenter = presenter,
            screenUnlocked = ::screenUnlocked,
            engineDispatcher = Dispatchers.Unconfined,
            mainDispatcher = Dispatchers.Unconfined,
            ioDispatcher = Dispatchers.Unconfined,
        )
    }
}

class SystemTestApp : StundentaktApp() {
    lateinit var testContainer: SystemTestContainer
        private set

    override fun createContainer(scope: CoroutineScope): AppContainer =
        SystemTestContainer(this, scope).also { testContainer = it }
}
