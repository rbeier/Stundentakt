package de.stundentakt.domain

/**
 * Gleitende Fenster (MEAS-30, MEAS-31, MEAS-33, MEAS-51).
 *
 * Gerechnet wird auf der monotonen Achse: Segmente dieses Boot-Zyklus liegen dort direkt,
 * Segmente früherer Boot-Zyklen werden über ihre Wanduhrlage relativ zu "jetzt" darauf
 * abgebildet (nur dort vergleichbar, ROB-04). Wanduhrsprünge beeinflussen den Verbrauch
 * damit nicht (ROB-13).
 */
class SlidingWindowCalculator {
    /** Verbrauch in Millisekunden in den letzten [windowLengthSeconds] vor [now]. */
    fun consumedMillis(windowLengthSeconds: Int, segments: List<UsageSegment>, now: TimeSample): Long {
        val from = now.monotonicMillis - windowLengthSeconds * 1000L
        return intervals(segments, now).sumOf { (a, b) -> overlap(a, b, from, now.monotonicMillis) }
    }

    /**
     * Frühester monotoner Zeitpunkt ab [now], an dem der Verbrauch auf höchstens
     * `quotaMillis - minFreeMillis` gefallen ist, also mindestens [minFreeMillis] frei sind.
     * `null`, wenn das nie eintritt (Kontingent kleiner als [minFreeMillis]).
     * Gleich [now], wenn schon jetzt genug frei ist.
     */
    fun freeAtMonotonic(
        windowLengthSeconds: Int,
        quotaMillis: Long,
        minFreeMillis: Long,
        segments: List<UsageSegment>,
        now: TimeSample,
    ): Long? {
        val target = quotaMillis - minFreeMillis
        if (target < 0) return null
        val length = windowLengthSeconds * 1000L
        val x0 = now.monotonicMillis - length
        val parts = intervals(segments, now)
            .map { (a, b) -> a to minOf(b, now.monotonicMillis) }
            .filter { (a, b) -> b > x0 && b > a }

        // f(x): Verbrauch im Fenster, das bei x beginnt. Stückweise linear und fallend in x.
        fun f(x: Long) = parts.sumOf { (a, b) -> (b - maxOf(a, x)).coerceAtLeast(0L) }

        var p = x0
        var fp = f(p)
        if (fp <= target) return now.monotonicMillis
        val breakpoints = parts.flatMap { listOf(it.first, it.second) }.filter { it > x0 }.distinct().sorted()
        for (q in breakpoints) {
            val fq = f(q)
            if (fq <= target) {
                val slope = (fp - fq) / (q - p) // ganzzahlig: Anzahl der gerade herausfallenden Segmente
                return p + ceilDiv(fp - target, slope) + length
            }
            p = q
            fp = fq
        }
        error("unreachable: f(letzter Haltepunkt) == 0 <= target")
    }

    private fun intervals(segments: List<UsageSegment>, now: TimeSample): List<Pair<Long, Long>> =
        segments.mapNotNull { s ->
            val duration = s.durationMillis
            if (duration == 0L) return@mapNotNull null
            val start = if (s.bootId == now.bootId) {
                s.startMonotonicMillis
            } else {
                now.monotonicMillis - (now.wallMillis - s.startWallMillis)
            }
            start to start + duration
        }
}

internal fun ceilDiv(a: Long, b: Long): Long = Math.floorDiv(a + b - 1, b)
