package de.stundentakt.ui.overview

import android.content.res.Resources
import de.stundentakt.R
import de.stundentakt.data.PlanRepository
import de.stundentakt.data.UsageRepository
import de.stundentakt.domain.ActivePeriodEvaluator
import de.stundentakt.domain.Clock
import de.stundentakt.domain.Plan
import de.stundentakt.domain.PlanStatus
import de.stundentakt.domain.QuotaCalculator
import de.stundentakt.ui.apps.AppCatalog
import de.stundentakt.ui.apps.InstalledAppInfo
import de.stundentakt.ui.friction.FrictionAction
import de.stundentakt.ui.friction.FrictionCoordinator
import de.stundentakt.ui.friction.FrictionRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class PlanOverviewItem(
    val plan: Plan,
    val status: PlanStatus,
    val apps: List<InstalledAppInfo>,
    val nextApplicableAtWallMillis: Long?,
)

data class OverviewUiState(
    val items: List<PlanOverviewItem> = emptyList(),
    val loaded: Boolean = false,
)

/**
 * ViewModel der Übersicht (UI-10 bis UI-18).
 *
 * **Schreibzugriffe** (Pausieren, Fortsetzen, Löschen) laufen ausschließlich über
 * [gatedPlanRepository] und [frictionCoordinator] (FRI-01, FRI-02, PLAN-04).
 * [planRepository] wird nur lesend verwendet.
 */
class OverviewViewModel(
    private val planRepository: PlanRepository,
    private val gatedPlanRepository: PlanRepository,
    private val usageRepository: UsageRepository,
    private val quotaCalculator: QuotaCalculator,
    private val clock: Clock,
    private val appCatalog: AppCatalog,
    private val frictionCoordinator: FrictionCoordinator,
    private val resources: Resources,
    private val scope: CoroutineScope,
    private val periodEvaluator: ActivePeriodEvaluator = ActivePeriodEvaluator(),
) {
    private val _uiState = MutableStateFlow(OverviewUiState())
    val uiState: StateFlow<OverviewUiState> = _uiState.asStateFlow()

    private val refreshMutex = Mutex()
    private var latestPlans: List<Plan> = emptyList()
    private var appInfoCache: Map<de.stundentakt.domain.PackageName, InstalledAppInfo> = emptyMap()

    init {
        scope.launch {
            planRepository.observePlans().collectLatest { plans ->
                latestPlans = plans
                val allPackages = plans.flatMapTo(LinkedHashSet()) { it.apps }
                val missing = allPackages - appInfoCache.keys
                if (missing.isNotEmpty()) {
                    appInfoCache = appInfoCache + appCatalog.resolveApps(missing)
                }
                refresh()
            }
        }
    }

    /** Aktualisiert Status und Restzeit (wird live aufgerufen, UI-17). */
    suspend fun refresh() = refreshMutex.withLock {
        val nowWall = clock.wallClockMillis()
        val fromWall = nowWall - LOOKBACK_MILLIS
        val toWall = nowWall + LOOKAHEAD_MILLIS
        val zone = clock.zone()
        val items = latestPlans.map { plan ->
            val segments = usageRepository.segmentsBetween(plan.id, fromWall, toWall)
            val status = quotaCalculator.status(plan, segments)
            val apps = plan.apps.map { pkg ->
                appInfoCache[pkg] ?: InstalledAppInfo(pkg, pkg.value, null, isInstalled = false)
            }
            val nextApplicable = if (plan.enabled && !status.applicable) {
                periodEvaluator.nextTransition(plan.activePeriods, nowWall, zone)
            } else {
                null
            }
            PlanOverviewItem(
                plan = plan,
                status = status,
                apps = apps,
                nextApplicableAtWallMillis = nextApplicable,
            )
        }
        _uiState.value = OverviewUiState(items = items, loaded = true)
    }

    fun refreshAsync() {
        scope.launch { refresh() }
    }

    /** FRI-01/02: Pausieren/Fortsetzen durchläuft immer das Reibungstor. */
    fun toggleEnabled(plan: Plan) {
        val action = if (plan.enabled) FrictionAction.PAUSE else FrictionAction.RESUME
        val description = if (plan.enabled) {
            resources.getString(R.string.friction_desc_pause, plan.name)
        } else {
            resources.getString(R.string.friction_desc_resume, plan.name)
        }
        val updated = plan.copy(enabled = !plan.enabled)
        scope.launch {
            frictionCoordinator.guarded(
                FrictionRequest(
                    planId = plan.id,
                    description = description,
                    planName = plan.name,
                    action = action,
                ),
            ) {
                gatedPlanRepository.upsert(updated)
            }
        }
    }

    /** FRI-01/02: Löschen durchläuft immer das Reibungstor. */
    fun deletePlan(plan: Plan) {
        val description = resources.getString(R.string.friction_desc_delete, plan.name)
        scope.launch {
            frictionCoordinator.guarded(
                FrictionRequest(
                    planId = plan.id,
                    description = description,
                    planName = plan.name,
                    action = FrictionAction.DELETE,
                ),
            ) {
                gatedPlanRepository.delete(plan.id)
            }
        }
    }

    companion object {
        // 25 Stunden decken die 24-h-Aufbewahrung (PRIV-21) auch bei Sommerzeitumstellung ab.
        private const val LOOKBACK_MILLIS = 25L * 3600L * 1000L
        private const val LOOKAHEAD_MILLIS = 60L * 1000L
    }
}
