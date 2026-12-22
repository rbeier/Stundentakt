package de.stundentakt.domain

import kotlin.math.abs

/**
 * Abweichung zwischen Wanduhr- und monotonem Delta. [deviationMillis] > 0: Wanduhr lief
 * vor, < 0: Wanduhr lief zurück.
 */
data class TimeJump(val deviationMillis: Long) {
    val isForward: Boolean get() = deviationMillis > 0

    /** ROB-14: erst ab mehr als 5 Minuten lohnt der Hinweis in der Oberfläche. */
    val exceedsNoticeThreshold: Boolean get() = abs(deviationMillis) > NOTICE_THRESHOLD_MILLIS

    companion object {
        const val NOTICE_THRESHOLD_MILLIS: Long = 5 * 60_000L
    }
}

/** MEAS-12: Abweichung von mehr als 5 Sekunden gilt als Zeitsprung. */
class TimeJumpDetector(private val thresholdMillis: Long = DEFAULT_THRESHOLD_MILLIS) {
    fun detect(wallDeltaMillis: Long, monotonicDeltaMillis: Long): TimeJump? {
        val deviation = wallDeltaMillis - monotonicDeltaMillis
        return if (abs(deviation) > thresholdMillis) TimeJump(deviation) else null
    }

    /** Über einen Neustart hinweg sind monotone Werte nicht vergleichbar (ROB-04): kein Urteil. */
    fun detect(from: TimeSample, to: TimeSample): TimeJump? {
        if (from.bootId != to.bootId) return null
        return detect(to.wallMillis - from.wallMillis, to.monotonicMillis - from.monotonicMillis)
    }

    fun detect(segment: UsageSegment): TimeJump? =
        detect(
            segment.endWallMillis - segment.startWallMillis,
            segment.endMonotonicMillis - segment.startMonotonicMillis,
        )

    companion object {
        const val DEFAULT_THRESHOLD_MILLIS: Long = 5_000L
    }
}
