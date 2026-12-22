package de.stundentakt.domain

/** Der Plan, der eine App gerade sperrt, samt seinem Status (PLAN-42). */
data class Blocking(val plan: Plan, val status: PlanStatus)

/**
 * Ergebnis für eine App.
 * @property statuses Status aller Pläne, die die App enthalten und jetzt gelten (Eingabereihenfolge).
 * @property accrualPlanIds Pläne, denen Nutzung dieser App jetzt anzurechnen ist (PLAN-41).
 * @property blocking Sperrender Plan oder null, wenn die App frei ist.
 */
data class AppEvaluation(
    val statuses: List<PlanStatus>,
    val accrualPlanIds: List<PlanId>,
    val blocking: Blocking?,
)

/** Mehrere Pläne pro App: strengste Regel gewinnt (PLAN-40), Anrechnung auf alle (PLAN-41). */
class ConflictResolver(private val calculator: QuotaCalculator) {

    fun evaluate(app: PackageName, plans: List<Plan>, segmentsByPlan: Map<PlanId, List<UsageSegment>>): AppEvaluation {
        val applicable = plans
            .filter { app in it.apps && calculator.isApplicableNow(it) }
            .map { it to calculator.status(it, segmentsByPlan[it.id].orEmpty()) }

        // PLAN-42: bei mehreren der Plan mit der längsten verbleibenden Sperrdauer.
        // Endet die Sperre nie von selbst (null), zählt das als unendlich. Bei Gleichstand der erste.
        val longest = applicable
            .filter { it.second.exhausted }
            .maxByOrNull { (plan, _) ->
                calculator.nextStatusChangeMonotonic(plan, segmentsByPlan[plan.id].orEmpty()) ?: Long.MAX_VALUE
            }

        return AppEvaluation(
            statuses = applicable.map { it.second },
            accrualPlanIds = applicable.map { it.first.id },
            blocking = longest?.let { Blocking(it.first, it.second) },
        )
    }
}
