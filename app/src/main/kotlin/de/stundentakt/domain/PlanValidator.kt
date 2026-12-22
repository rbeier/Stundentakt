package de.stundentakt.domain

enum class PlanViolation {
    NO_APPS, // PLAN-01
    WINDOW_LENGTH_NOT_ALLOWED, // PLAN-21
    QUOTA_NEGATIVE,
    QUOTA_EXCEEDS_WINDOW, // PLAN-23
    SLIDING_WINDOW_TOO_LONG, // PLAN-25
    PERIOD_MINUTE_OUT_OF_RANGE, // ActivePeriod: 0..1439
    PERIOD_WITHOUT_DAYS,
}

class PlanValidator {
    /** Leere Liste == gültig. Es werden alle Verstöße gemeldet, nicht nur der erste. */
    fun validate(plan: Plan): List<PlanViolation> = buildList {
        if (plan.apps.isEmpty()) add(PlanViolation.NO_APPS)
        if (plan.windowLengthSeconds !in ALLOWED_WINDOW_LENGTHS_SECONDS) {
            add(PlanViolation.WINDOW_LENGTH_NOT_ALLOWED)
        }
        if (plan.quotaSeconds < 0) add(PlanViolation.QUOTA_NEGATIVE)
        if (plan.quotaSeconds > plan.windowLengthSeconds) add(PlanViolation.QUOTA_EXCEEDS_WINDOW)
        if (plan.windowMode == WindowMode.SLIDING && plan.windowLengthSeconds > MAX_SLIDING_SECONDS) {
            add(PlanViolation.SLIDING_WINDOW_TOO_LONG)
        }
        if (plan.activePeriods.any { !it.minutesInRange() }) add(PlanViolation.PERIOD_MINUTE_OUT_OF_RANGE)
        if (plan.activePeriods.any { it.days.isEmpty() }) add(PlanViolation.PERIOD_WITHOUT_DAYS)
    }

    fun isValid(plan: Plan): Boolean = validate(plan).isEmpty()

    private fun ActivePeriod.minutesInRange() =
        startMinuteOfDay in 0..MAX_MINUTE_OF_DAY && endMinuteOfDay in 0..MAX_MINUTE_OF_DAY

    companion object {
        /** PLAN-21: 15 min, 30 min, 1 h, 2 h, 3 h, 4 h, 6 h, 12 h, 24 h. */
        val ALLOWED_WINDOW_LENGTHS_SECONDS: List<Int> =
            listOf(15 * 60, 30 * 60, 3600, 2 * 3600, 3 * 3600, 4 * 3600, 6 * 3600, 12 * 3600, 24 * 3600)

        const val MAX_SLIDING_SECONDS: Int = 24 * 3600
        private const val MAX_MINUTE_OF_DAY = 1439
    }
}
