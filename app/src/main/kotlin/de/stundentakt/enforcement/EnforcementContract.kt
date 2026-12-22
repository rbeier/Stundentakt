package de.stundentakt.enforcement

import de.stundentakt.domain.PackageName
import de.stundentakt.domain.Plan
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.UsageSegment

sealed interface EnforcementEvent {
    data class ForegroundChanged(val pkg: PackageName?) : EnforcementEvent
    data object ScreenOff : EnforcementEvent
    data object ScreenUnlocked : EnforcementEvent
    data class PlansChanged(val plans: List<Plan>) : EnforcementEvent
    data class Tick(val monotonicMillis: Long) : EnforcementEvent
    data object TimeChanged : EnforcementEvent
}

sealed interface EnforcementAction {
    data class ShowBlock(
        val planId: PlanId,
        val planName: String,
        val resetAtWallMillis: Long?,
        val nextFreeInSeconds: Int?,
    ) : EnforcementAction
    data object HideBlock : EnforcementAction
    data class ShowWarning(val planId: PlanId, val secondsLeft: Int) : EnforcementAction
    data class PersistSegment(val segment: UsageSegment) : EnforcementAction
    data class ScheduleTick(val atMonotonicMillis: Long) : EnforcementAction
}

/** Rein funktional gedacht: Ereignis rein, Aktionen raus. Kein Android, keine Nebenwirkung. */
interface EnforcementEngine {
    fun onEvent(event: EnforcementEvent): List<EnforcementAction>
}
