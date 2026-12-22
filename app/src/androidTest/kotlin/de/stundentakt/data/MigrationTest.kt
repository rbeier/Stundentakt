package de.stundentakt.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.stundentakt.data.db.AppDatabase
import de.stundentakt.domain.PackageName
import de.stundentakt.domain.PlanId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * ARC-51, ARC-55: läuft gegen das exportierte Schema `app/schemas/.../1.json`.
 *
 * Stand: es gibt nur Version 1, also keine echte Migration. Der Test legt mit dem
 * eingecheckten Schema 1 eine Datenbank mit Daten an und öffnet sie über den echten
 * Builder samt [AppDatabase.MIGRATIONS]. Sobald Version 2 existiert, greift
 * [allMigrationsLeadToCurrentVersion] ohne Änderung; zusätzlich gehört dann ein Test je
 * Migration mit Beispieldaten hierher.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val dbName = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
    )

    @Test
    fun schemaOneIsExportedAndMatchesCurrentVersion() {
        assertTrue("Schemaversion nicht erhöht ohne Migration?", AppDatabase.VERSION >= 1)
        // Wirft, wenn das exportierte Schema für Version 1 fehlt.
        helper.createDatabase(dbName, 1).close()
    }

    @Test
    fun realDataFromVersionOneSurvivesOpeningWithCurrentVersion() = runBlocking {
        helper.createDatabase(dbName, 1).apply {
            execSQL("INSERT INTO plan (id, name, enabled, windowMode, windowLengthSeconds, quotaSeconds) VALUES (1, 'Alt', 1, 'SLIDING', 7200, 1800)")
            execSQL("INSERT INTO plan_app (planId, packageName) VALUES (1, 'com.alt.a'), (1, 'com.alt.b')")
            execSQL("INSERT INTO active_period (id, planId, position, daysMask, startMinuteOfDay, endMinuteOfDay) VALUES (1, 1, 0, 3, 1320, 360)")
            execSQL("INSERT INTO usage_segment (id, planId, startWallMillis, endWallMillis, startMonotonicMillis, endMonotonicMillis, bootId) VALUES (1, 1, 1000, 6000, 100, 5100, '7')")
            close()
        }

        val db = Room.databaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java,
            dbName,
        ).addMigrations(*AppDatabase.MIGRATIONS).build()
        try {
            val plans = RoomPlanRepository(db.planDao())
            val plan = plans.plan(PlanId(1))!!
            assertEquals("Alt", plan.name)
            assertEquals(setOf(PackageName("com.alt.a"), PackageName("com.alt.b")), plan.apps)
            assertEquals(7200, plan.windowLengthSeconds)
            assertEquals(setOf(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.TUESDAY), plan.activePeriods.single().days)
            val segments = RoomUsageRepository(db.usageSegmentDao(), TestClock()).segmentsBetween(PlanId(1), 0, 10_000)
            assertEquals("7", segments.single().bootId)
        } finally {
            db.close()
        }
    }

    @Test
    fun allMigrationsLeadToCurrentVersion() {
        // Für jede Version ab 1: Datenbank in dieser Version anlegen, mit allen Migrationen
        // auf die aktuelle bringen und das Schema gegen das exportierte prüfen.
        for (start in 1 until AppDatabase.VERSION) {
            helper.createDatabase("chain-$start.db", start).close()
            helper.runMigrationsAndValidate("chain-$start.db", AppDatabase.VERSION, true, *AppDatabase.MIGRATIONS)
        }
        helper.createDatabase("current.db", AppDatabase.VERSION).close()
        helper.runMigrationsAndValidate("current.db", AppDatabase.VERSION, true, *AppDatabase.MIGRATIONS).close()
    }
}
