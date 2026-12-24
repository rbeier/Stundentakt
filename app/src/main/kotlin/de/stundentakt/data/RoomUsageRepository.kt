package de.stundentakt.data

import de.stundentakt.data.db.UsageSegmentDao
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.UsageSegment

class RoomUsageRepository(
    private val dao: UsageSegmentDao,
) : UsageRepository {

    /** Halboffen: ein Segment zählt, wenn es [from, to) schneidet; reines Berühren genügt nicht. */
    override suspend fun segmentsBetween(planId: PlanId, fromWallMillis: Long, toWallMillis: Long): List<UsageSegment> =
        dao.between(planId.value, fromWallMillis, toWallMillis).map { it.toDomain() }

    override suspend fun append(segment: UsageSegment) = dao.insertIfPlanExists(segment.toEntity())

    override suspend fun pruneOlderThan(wallMillis: Long): Int = dao.deleteOlderThan(wallMillis)
}
