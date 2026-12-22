package de.stundentakt.domain

import java.time.Instant
import java.time.ZoneId

/** Ein festes Fenster auf der Wanduhr: [start, end). */
data class FixedWindow(val startWallMillis: Long, val endWallMillis: Long)

/**
 * Ein lebendes Fenster auf beiden Zeitachsen samt Verbrauch darin. Das Fensterende ist
 * doppelt vorhanden (ROB-12): [endWallMillis] auf der Wanduhr, [endMonotonicMillis] auf der
 * monotonen Achse. Maßgeblich für "läuft noch" ist die monotone Achse (ROB-15).
 */
data class AnchoredWindow(
    val startWallMillis: Long,
    val endWallMillis: Long,
    val startMonotonicMillis: Long,
    val endMonotonicMillis: Long,
    val consumedMillis: Long,
)

/**
 * Feste Fenster (MEAS-20 bis MEAS-24, ROB-12 bis ROB-15).
 *
 * Fenstergrenzen: Ortsmitternacht plus ganzzahlige Vielfache der Fensterlänge, gezählt in
 * echt verstrichener Zeit ab dieser Mitternacht. Dadurch ändert eine Zeitumstellung mitten
 * im Tag keine bereits berechnete Grenze, ein laufendes Fenster wird nie verkürzt (MEAS-24).
 * Fenster liegen innerhalb eines Ortstages: Der letzte Block reicht bis zur nächsten
 * Ortsmitternacht. Bei 23-h-Tagen ist er entsprechend kürzer, bei 25-h-Tagen länger (kein
 * Zwergfenster am Tagesende). Alle Grenzen sind aus den Zonenregeln im Voraus bekannt und
 * ändern sich nicht, wenn die Zeitumstellung eintritt.
 */
class FixedWindowCalculator(
    private val jumpToleranceMillis: Long = TimeJumpDetector.DEFAULT_THRESHOLD_MILLIS,
) {
    fun windowContaining(wallMillis: Long, windowLengthSeconds: Int, zone: ZoneId): FixedWindow {
        val length = windowLengthSeconds * 1000L
        val date = Instant.ofEpochMilli(wallMillis).atZone(zone).toLocalDate()
        val midnight = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val nextMidnight = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val dayLength = nextMidnight - midnight
        val blocks = if (dayLength < FULL_DAY_MILLIS) ceilDiv(dayLength, length) else maxOf(1L, dayLength / length)
        val index = minOf((wallMillis - midnight) / length, blocks - 1)
        val start = midnight + index * length
        val end = if (index == blocks - 1) nextMidnight else start + length
        return FixedWindow(start, end)
    }

    /** Alle Fenster, die das Intervall [fromWall, toWall) schneiden. */
    fun windowsOverlapping(fromWall: Long, toWall: Long, windowLengthSeconds: Int, zone: ZoneId): List<FixedWindow> {
        val result = mutableListOf<FixedWindow>()
        var window = windowContaining(fromWall, windowLengthSeconds, zone)
        while (window.startWallMillis < toWall) {
            result += window
            window = windowContaining(window.endWallMillis, windowLengthSeconds, zone)
        }
        return result
    }

    /**
     * Alle Fenster, die jetzt noch Wirkung haben, mit ihrem Verbrauch:
     *  - das Fenster, in dem die Wanduhr gerade steht, und
     *  - jedes Fenster, in dem ein Segment dieses Boot-Zyklus lag und dessen Ende auf der
     *    monotonen Achse noch nicht erreicht ist (Wanduhr zurück/vor gestellt).
     * Verbrauch zählt auf der monotonen Achse (nur gleicher Boot-Zyklus); Segmente früherer
     * Boot-Zyklen sind nur über die Wanduhr vergleichbar (ROB-04).
     * Ein abgeschlossenes Fenster lebt nie wieder auf (ROB-15).
     */
    fun aliveWindows(
        windowLengthSeconds: Int,
        segments: List<UsageSegment>,
        now: TimeSample,
        zone: ZoneId,
    ): List<AnchoredWindow> {
        class Candidate(val ws: Long, val we: Long, var ms: Long, var me: Long)

        val candidates = mutableListOf<Candidate>()
        fun add(ws: Long, we: Long, ms: Long, me: Long) {
            val twin = candidates.firstOrNull { it.ws == ws && kotlin.math.abs(it.ms - ms) <= jumpToleranceMillis }
            if (twin == null) {
                candidates += Candidate(ws, we, ms, me)
            } else {
                // Doppelte Endzeit: das spätere Ende gewinnt.
                twin.ms = minOf(twin.ms, ms)
                twin.me = maxOf(twin.me, me)
            }
        }

        val current = windowContaining(now.wallMillis, windowLengthSeconds, zone)
        add(
            current.startWallMillis,
            current.endWallMillis,
            now.monotonicMillis - (now.wallMillis - current.startWallMillis),
            now.monotonicMillis + (current.endWallMillis - now.wallMillis),
        )

        val (sameBoot, otherBoot) = segments.partition { it.bootId == now.bootId }
        for (segment in sameBoot) {
            val duration = segment.durationMillis
            if (duration == 0L) continue
            val wallStart = segment.startWallMillis
            for (window in windowsOverlapping(wallStart, wallStart + duration, windowLengthSeconds, zone)) {
                val ms = segment.startMonotonicMillis + (window.startWallMillis - wallStart)
                val me = segment.startMonotonicMillis + (window.endWallMillis - wallStart)
                if (me > now.monotonicMillis) add(window.startWallMillis, window.endWallMillis, ms, me)
            }
        }

        return candidates.map { c ->
            val consumed = sameBoot.sumOf {
                overlap(it.startMonotonicMillis, it.startMonotonicMillis + it.durationMillis, c.ms, c.me)
            } + otherBoot.sumOf {
                overlap(it.startWallMillis, it.startWallMillis + it.durationMillis, c.ws, c.we)
            }
            AnchoredWindow(c.ws, c.we, c.ms, c.me, consumed)
        }
    }
}

private const val FULL_DAY_MILLIS = 24 * 3_600_000L

internal fun overlap(aStart: Long, aEnd: Long, bStart: Long, bEnd: Long): Long =
    (minOf(aEnd, bEnd) - maxOf(aStart, bStart)).coerceAtLeast(0L)
