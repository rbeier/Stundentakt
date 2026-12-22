package de.stundentakt.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Alle Zugriffe sind `suspend` oder `Flow` (kein Hauptthread-Zugriff, ARC-33). */
@Dao
interface PlanDao {
    @Transaction
    @Query("SELECT * FROM plan ORDER BY id")
    fun observeAll(): Flow<List<PlanWithDetails>>

    @Transaction
    @Query("SELECT * FROM plan WHERE id = :id")
    suspend fun find(id: Long): PlanWithDetails?

    /** Aktualisiert in place (kein REPLACE!): REPLACE würde per Kaskade Segmente löschen. */
    @Upsert
    suspend fun upsertPlan(plan: PlanEntity): Long

    @Insert
    suspend fun insertApps(apps: List<PlanAppEntity>)

    @Insert
    suspend fun insertPeriods(periods: List<ActivePeriodEntity>)

    @Query("DELETE FROM plan_app WHERE planId = :planId")
    suspend fun deleteApps(planId: Long)

    @Query("DELETE FROM active_period WHERE planId = :planId")
    suspend fun deletePeriods(planId: Long)

    @Query("DELETE FROM plan WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM plan WHERE id = :id")
    suspend fun count(id: Long): Int

    @Transaction
    suspend fun save(plan: PlanEntity, apps: (Long) -> List<PlanAppEntity>, periods: (Long) -> List<ActivePeriodEntity>): Long {
        val inserted = upsertPlan(plan)
        // Room liefert bei einem Update -1 zurück; dann gilt die mitgegebene ID.
        val id = if (inserted == -1L) plan.id else inserted
        deleteApps(id)
        deletePeriods(id)
        insertApps(apps(id))
        insertPeriods(periods(id))
        return id
    }
}

/**
 * PRIV-31: Es gibt absichtlich keine Abfrage ohne Plan- und Zeitbegrenzung und keine
 * Aggregation über Tage. "Wirksames Ende" eines Segments = das spätere von gespeichertem
 * Wanduhr-Ende und Start + monotoner Dauer (so rechnet auch die Domäne, Plan 02), damit
 * ein Wanduhrsprung während eines Segments es nicht aus dem Blick verliert.
 */
@Dao
interface UsageSegmentDao {
    @Query(
        """
        SELECT * FROM usage_segment
        WHERE planId = :planId
          AND startWallMillis < :toWall
          AND MAX(endWallMillis, startWallMillis + (endMonotonicMillis - startMonotonicMillis)) > :fromWall
        ORDER BY startWallMillis, id
        """,
    )
    suspend fun between(planId: Long, fromWall: Long, toWall: Long): List<UsageSegmentEntity>

    @Insert
    suspend fun insert(segment: UsageSegmentEntity)

    @Query("SELECT COUNT(*) FROM plan WHERE id = :planId")
    suspend fun planExists(planId: Long): Int

    /** Ein Segment eines inzwischen gelöschten Plans wird verworfen statt zu scheitern. */
    @Transaction
    suspend fun insertIfPlanExists(segment: UsageSegmentEntity) {
        if (planExists(segment.planId) > 0) insert(segment)
    }

    @Query(
        """
        DELETE FROM usage_segment
        WHERE MAX(endWallMillis, startWallMillis + (endMonotonicMillis - startMonotonicMillis)) < :wall
        """,
    )
    suspend fun deleteOlderThan(wall: Long): Int
}
