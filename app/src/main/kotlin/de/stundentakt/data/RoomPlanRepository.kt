package de.stundentakt.data

import de.stundentakt.data.db.PlanDao
import de.stundentakt.domain.Plan
import de.stundentakt.domain.PlanId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomPlanRepository(private val dao: PlanDao) : PlanRepository {
    override fun observePlans(): Flow<List<Plan>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun plan(id: PlanId): Plan? = dao.find(id.value)?.toDomain()

    /**
     * `PlanId(0)` legt einen neuen Plan an und liefert die vergebene ID; jede andere ID
     * aktualisiert den Plan (Apps und Geltungszeiten werden ersetzt, Segmente bleiben).
     * PLAN-01: ein Plan ohne App wird nicht gespeichert.
     */
    override suspend fun upsert(plan: Plan): PlanId {
        require(plan.apps.isNotEmpty()) { "Ein Plan muss mindestens eine App enthalten (PLAN-01)" }
        val id = dao.save(plan.toEntity(), plan::appEntities, plan::periodEntities)
        return PlanId(id)
    }

    /** Apps, Geltungszeiten und Segmente des Plans verschwinden per Fremdschlüssel-Kaskade mit. */
    override suspend fun delete(id: PlanId) = dao.delete(id.value)
}
