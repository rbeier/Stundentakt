package de.stundentakt.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Geltungszeiten (PLAN-30 bis PLAN-33): Vereinigung aller Zeiträume, Wochentage beziehen
 * sich auf den Starttag. Alles in Ortszeit, Minutengenauigkeit.
 */
class ActivePeriodEvaluator {
    /** Leere Liste gilt immer (PLAN-30). */
    fun isActive(periods: List<ActivePeriod>, wallMillis: Long, zone: ZoneId): Boolean {
        if (periods.isEmpty()) return true
        val at = Instant.ofEpochMilli(wallMillis).atZone(zone)
        return periods.any { it.contains(at) }
    }

    /**
     * Nächster Wanduhr-Zeitpunkt nach [wallMillis], an dem sich das Ergebnis von [isActive]
     * ändert, oder null, wenn sich innerhalb von gut einer Woche nichts ändert (immer/nie).
     * Berücksichtigt Zeitumstellungen der Zone, soweit die Zonenregeln sie kennen.
     */
    fun nextTransition(periods: List<ActivePeriod>, wallMillis: Long, zone: ZoneId): Long? {
        if (periods.isEmpty()) return null
        val now = Instant.ofEpochMilli(wallMillis)
        val current = isActive(periods, wallMillis, zone)
        val today = now.atZone(zone).toLocalDate()

        val candidates = sortedSetOf<Long>()
        for (offset in -1L..HORIZON_DAYS) {
            val date = today.plusDays(offset)
            for (period in periods) {
                if (date.dayOfWeek !in period.days) continue
                val endDate = if (period.endMinuteOfDay <= period.startMinuteOfDay) date.plusDays(1) else date
                for ((d, minute) in listOf(date to period.startMinuteOfDay, endDate to period.endMinuteOfDay)) {
                    val local = d.atTime(minute / 60, minute % 60)
                    val first = ZonedDateTime.ofLocal(local, zone, null)
                    candidates += first.toInstant().toEpochMilli()
                    // Beim Zurückstellen der Uhr kommt dieselbe Ortszeit zweimal vor.
                    candidates += first.withLaterOffsetAtOverlap().toInstant().toEpochMilli()
                }
            }
        }
        // Die Zeitumstellung selbst kann das Ergebnis ändern (Lücke/Überlappung).
        val horizon = today.plusDays(HORIZON_DAYS).atStartOfDay(zone).toInstant()
        var transition = zone.rules.nextTransition(now)
        while (transition != null && transition.instant < horizon) {
            candidates += transition.instant.toEpochMilli()
            transition = zone.rules.nextTransition(transition.instant)
        }

        return candidates.firstOrNull { it > wallMillis && isActive(periods, it, zone) != current }
    }

    private fun ActivePeriod.contains(at: ZonedDateTime): Boolean {
        val minute = at.hour * 60 + at.minute
        val today = at.dayOfWeek
        return if (startMinuteOfDay < endMinuteOfDay) {
            today in days && minute in startMinuteOfDay until endMinuteOfDay
        } else {
            // Über Mitternacht (oder 24 h bei start == end): Rest des Starttags plus
            // Anfang des Folgetags, dessen Starttag der Vortag ist.
            (today in days && minute >= startMinuteOfDay) ||
                (today.previous() in days && minute < endMinuteOfDay)
        }
    }

    private fun DayOfWeek.previous(): DayOfWeek = minus(1)

    private companion object {
        const val HORIZON_DAYS = 9L
    }
}
