package de.stundentakt.domain

data class UsageSegment(
    val planId: PlanId,
    val startWallMillis: Long,
    val endWallMillis: Long,
    val startMonotonicMillis: Long,
    val endMonotonicMillis: Long,
    val bootId: String,
)

data class PlanStatus(
    val planId: PlanId,
    val applicable: Boolean, // enabled && innerhalb Geltungszeit
    val consumedSeconds: Int,
    val remainingSeconds: Int,
    val exhausted: Boolean,
    val resetAtWallMillis: Long?, // nur FIXED
    val nextFreeInSeconds: Int?, // nur SLIDING
)

/**
 * Dauer eines Segments: immer das monotone Delta (MEAS-10, MEAS-12), nie die Wanduhr.
 * Negative Deltas (kaputte Daten) zählen als 0.
 */
val UsageSegment.durationMillis: Long
    get() = (endMonotonicMillis - startMonotonicMillis).coerceAtLeast(0L)
