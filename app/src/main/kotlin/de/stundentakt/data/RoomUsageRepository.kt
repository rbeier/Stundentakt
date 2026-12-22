package de.stundentakt.data

import de.stundentakt.data.db.UsageSegmentDao
import de.stundentakt.domain.Clock
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.UsageSegment
import java.time.Instant

class RoomUsageRepository(
    private val dao: UsageSegmentDao,
    private val clock: Clock,
) : UsageRepository {

    /** Halboffen: ein Segment zählt, wenn es [from, to) schneidet; reines Berühren genügt nicht. */
    override suspend fun segmentsBetween(planId: PlanId, fromWallMillis: Long, toWallMillis: Long): List<UsageSegment> =
        dao.between(planId.value, fromWallMillis, toWallMillis).map { it.toDomain() }

    override suspend fun append(segment: UsageSegment) = dao.insertIfPlanExists(segment.toEntity())

    override suspend fun pruneOlderThan(wallMillis: Long): Int = dao.deleteOlderThan(wallMillis)

    /**
     * Verbrauch seit Ortsmitternacht (Zone der [Clock]), nicht seit UTC-Mitternacht.
     * Ein Segment über die Tagesgrenze zählt nur mit seinem heutigen Anteil; die Dauer ist
     * wie in der Domäne das monotone Delta, platziert ab `startWallMillis` (Plan 02).
     * Auf volle Sekunden aufgerundet (wie `consumedSeconds` der Domäne).
     */
    override suspend fun consumedTodaySeconds(planId: PlanId): Int {
        val zone = clock.zone()
        val today = Instant.ofEpochMilli(clock.wallClockMillis()).atZone(zone).toLocalDate()
        val dayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val millis = dao.between(planId.value, dayStart, dayEnd).sumOf { s ->
            val duration = (s.endMonotonicMillis - s.startMonotonicMillis).coerceAtLeast(0L)
            val from = maxOf(s.startWallMillis, dayStart)
            val to = minOf(s.startWallMillis + duration, dayEnd)
            (to - from).coerceAtLeast(0L)
        }
        return ((millis + 999) / 1000).toInt()
    }
}
