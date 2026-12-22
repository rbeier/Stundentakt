package de.stundentakt.domain

interface QuotaCalculator {
    fun status(plan: Plan, segments: List<UsageSegment>): PlanStatus

    fun isApplicableNow(plan: Plan): Boolean

    /** Nächster Zeitpunkt (monoton), zu dem sich der Status ohne weitere Nutzung ändert. */
    fun nextStatusChangeMonotonic(plan: Plan, segments: List<UsageSegment>): Long?
}
