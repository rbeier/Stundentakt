package de.stundentakt.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import de.stundentakt.data.db.AppDatabase
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsRepositoryTest {
    private lateinit var scope: CoroutineScope
    private lateinit var file: File
    private lateinit var store: DataStore<Preferences>
    private lateinit var settings: DataStoreSettingsRepository

    @Before
    fun setUp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        file = File(ApplicationProvider.getApplicationContext<android.content.Context>().cacheDir, "settings-${UUID.randomUUID()}.preferences_pb")
        store = PreferenceDataStoreFactory.create(scope = scope) { file }
        settings = DataStoreSettingsRepository(store)
    }

    @After
    fun tearDown() {
        scope.cancel()
        file.delete()
    }

    @Test
    fun defaultsWhenNothingStored() = runBlocking {
        assertEquals(Settings(frictionWaitSeconds = 90, minJustificationChars = 120, unlockWindowSeconds = 300, warningsEnabled = true), settings.observe().first())
    }

    @Test
    fun updateChangesOnlyWhatTheTransformChanges() = runBlocking {
        settings.update { it.copy(frictionWaitSeconds = 30) }
        assertEquals(Settings(frictionWaitSeconds = 30), settings.observe().first())
        settings.update { it.copy(warningsEnabled = false, minJustificationChars = 200) }
        assertEquals(Settings(frictionWaitSeconds = 30, minJustificationChars = 200, warningsEnabled = false), settings.observe().first())
    }

    @Test
    fun observeEmitsOnEveryChange() = runBlocking {
        settings.observe().test {
            assertEquals(Settings(), awaitItem())
            settings.update { it.copy(unlockWindowSeconds = 60) }
            assertEquals(60, awaitItem().unlockWindowSeconds)
            settings.update { it.copy(warningsEnabled = false) }
            assertEquals(false, awaitItem().warningsEnabled)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun settingsSurviveReopeningTheStore() = runBlocking {
        settings.update { it.copy(frictionWaitSeconds = 45) }
        scope.coroutineContext[Job]!!.cancelAndJoin() // erst danach ist die Datei wieder frei
        val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val reopened = DataStoreSettingsRepository(PreferenceDataStoreFactory.create(scope = scope2) { file })
        assertEquals(45, reopened.observe().first().frictionWaitSeconds)
        scope2.cancel()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    @Test
    fun wipeAllLeavesEmptyUsableDatabaseAndDefaultSettings() = runBlocking {
        val db: AppDatabase = inMemoryDatabase(ApplicationProvider.getApplicationContext())
        try {
            val plans = RoomPlanRepository(db.planDao())
            val usage = RoomUsageRepository(db.usageSegmentDao(), TestClock())
            val id = plans.upsert(newPlan(apps = setOf("com.a", "com.b"), periods = listOf(de.stundentakt.domain.ActivePeriod(weekdays, 0, 60))))
            usage.append(segment(id, 1_000, 5_000))
            settings.update { it.copy(frictionWaitSeconds = 10, warningsEnabled = false) }

            DataWiper(db, store).wipeAll()

            assertTrue(plans.observePlans().first().isEmpty())
            assertEquals(Settings(), settings.observe().first())
            for (table in listOf("plan", "plan_app", "active_period", "usage_segment")) {
                db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM $table").use { c ->
                    c.moveToFirst()
                    assertEquals("Tabelle $table", 0, c.getInt(0))
                }
            }
            // Benutzbar: neuer Plan samt Segment lässt sich wieder speichern.
            val again = plans.upsert(newPlan(name = "danach"))
            usage.append(segment(again, 2_000, 1_000))
            assertEquals("danach", plans.plan(again)!!.name)
            assertEquals(1, usage.segmentsBetween(again, 0, 10_000).size)
        } finally {
            db.close()
        }
    }
}
