package de.stundentakt.data

import android.database.sqlite.SQLiteConstraintException
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import de.stundentakt.data.db.AppDatabase
import de.stundentakt.domain.ActivePeriod
import de.stundentakt.domain.PlanId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlanRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var plans: RoomPlanRepository
    private lateinit var usage: RoomUsageRepository

    @Before
    fun setUp() {
        db = inMemoryDatabase(ApplicationProvider.getApplicationContext())
        plans = RoomPlanRepository(db.planDao())
        usage = RoomUsageRepository(db.usageSegmentDao(), TestClock())
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun planWithSeveralAppsAndPeriodsComesBackUnchanged() = runBlocking {
        val plan = newPlan(
            name = "Arbeit",
            apps = setOf("com.a", "com.b", "com.c"),
            periods = listOf(
                ActivePeriod(weekdays, 9 * 60, 17 * 60),
                ActivePeriod(setOf(java.time.DayOfWeek.FRIDAY), 22 * 60, 2 * 60),
                ActivePeriod(java.time.DayOfWeek.entries.toSet(), 0, 0),
            ),
        ).copy(enabled = false, windowMode = de.stundentakt.domain.WindowMode.SLIDING, quotaSeconds = 0)
        val id = plans.upsert(plan)
        assertNotEquals(0L, id.value)
        assertEquals(plan.copy(id = id), plans.plan(id))
        assertEquals(listOf(plan.copy(id = id)), plans.observePlans().first())
    }

    @Test
    fun unknownPlanIsNull() = runBlocking { assertNull(plans.plan(PlanId(99))) }

    @Test
    fun updateReplacesAppsAndPeriodsButKeepsSegments() = runBlocking {
        val id = plans.upsert(newPlan(apps = setOf("com.a", "com.b"), periods = listOf(ActivePeriod(weekdays, 0, 60))))
        usage.append(segment(id, 1_000, 5_000))
        val changed = newPlan(name = "Neu", apps = setOf("com.c"), id = id.value)
        assertEquals(id, plans.upsert(changed))
        assertEquals(changed, plans.plan(id))
        assertEquals(1, usage.segmentsBetween(id, 0, 100_000).size)
    }

    @Test
    fun planWithoutAppIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { plans.upsert(newPlan(apps = emptySet())) }
        }
    }

    @Test
    fun uninstalledAppStaysInPlan() = runBlocking {
        // PLAN-14: Die Datenbank kennt keine Installationsliste; der Paketname bleibt.
        val id = plans.upsert(newPlan(apps = setOf("com.not.installed.anymore")))
        assertEquals("com.not.installed.anymore", plans.plan(id)!!.apps.single().value)
    }

    @Test
    fun sameAppInSeveralPlans() = runBlocking {
        val a = plans.upsert(newPlan(name = "A", apps = setOf("com.shared")))
        val b = plans.upsert(newPlan(name = "B", apps = setOf("com.shared")))
        assertEquals("com.shared", plans.plan(a)!!.apps.single().value)
        assertEquals("com.shared", plans.plan(b)!!.apps.single().value)
    }

    @Test
    fun deleteRemovesAppsPeriodsAndSegments() = runBlocking {
        val doomed = plans.upsert(newPlan(apps = setOf("com.a", "com.b"), periods = listOf(ActivePeriod(weekdays, 0, 60))))
        val kept = plans.upsert(newPlan(name = "bleibt", apps = setOf("com.k"), periods = listOf(ActivePeriod(weekdays, 0, 60))))
        usage.append(segment(doomed, 1_000, 5_000))
        usage.append(segment(kept, 1_000, 5_000))

        plans.delete(doomed)

        assertNull(plans.plan(doomed))
        assertEquals(0, count("plan_app WHERE planId = ${doomed.value}"))
        assertEquals(0, count("active_period WHERE planId = ${doomed.value}"))
        assertEquals(0, count("usage_segment WHERE planId = ${doomed.value}"))
        // Der andere Plan ist unberührt.
        assertEquals(1, count("plan_app WHERE planId = ${kept.value}"))
        assertEquals(1, count("active_period WHERE planId = ${kept.value}"))
        assertEquals(1, count("usage_segment WHERE planId = ${kept.value}"))
    }

    @Test
    fun deletingUnknownPlanIsHarmless() = runBlocking { plans.delete(PlanId(404)) }

    @Test
    fun appendForDeletedPlanIsDiscardedInsteadOfCrashing() = runBlocking {
        val id = plans.upsert(newPlan())
        plans.delete(id)
        usage.append(segment(id, 1_000, 5_000))
        assertEquals(0, count("usage_segment"))
    }

    @Test
    fun observePlansEmitsNewValueAfterUpsertAndDelete() = runBlocking {
        plans.observePlans().test {
            assertEquals(emptyList<Any>(), awaitItem())
            val id = plans.upsert(newPlan(name = "Eins"))
            assertEquals(listOf("Eins"), awaitItem().map { it.name })
            plans.upsert(newPlan(name = "Zwei", id = id.value))
            assertEquals(listOf("Zwei"), awaitItem().map { it.name })
            plans.upsert(newPlan(name = "Zwei", apps = setOf("com.x", "com.y"), id = id.value))
            assertEquals(2, awaitItem().single().apps.size)
            plans.delete(id)
            assertTrue(awaitItem().isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun foreignKeysAreEnforced() {
        // Ohne Elternplan lässt sich kein Segment direkt einfügen (Schutz gegen Waisen).
        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking { db.usageSegmentDao().insert(segment(PlanId(555), 1, 1).toEntity()) }
        }
    }

    private fun count(fromWhere: String): Int =
        db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM $fromWhere").use { c ->
            c.moveToFirst()
            c.getInt(0)
        }
}
