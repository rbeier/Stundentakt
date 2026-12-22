package de.stundentakt.ui.friction

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.data.DataStoreSettingsRepository
import de.stundentakt.data.RoomPlanRepository
import de.stundentakt.data.Settings
import de.stundentakt.data.db.AppDatabase
import de.stundentakt.domain.FakeClock
import de.stundentakt.domain.PackageName
import de.stundentakt.domain.Plan
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.WindowMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/**
 * Expliziter Nachweis zu FRI-21, PRIV-22, PRIV-23:
 * Nach Durchlaufen der Reibung mit Weg "Begründen" enthält weder Room (inkl. WAL/SHM),
 * noch DataStore, noch SharedPreferences, noch sonstige Dateien im App-Datenverzeichnis
 * den eingegebenen Text oder einen Zähler für Reibungsdurchläufe.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "de")
class JustificationNotPersistedTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val dbName = "friction_privacy_test.db"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var database: AppDatabase
    private lateinit var dataStoreFile: File

    @After
    fun tearDown() {
        if (::database.isInitialized) database.close()
        context.deleteDatabase(dbName)
        if (::dataStoreFile.isInitialized) dataStoreFile.delete()
        scope.cancel()
    }

    @Test
    fun `Begruendungstext ist nach Durchlaufen der Reibung nirgends persistiert`() {
        val sentinel = "SENTINEL_BEGRUENDUNG_NICHT_SPEICHERN_98765"
        val justification = (
            "$sentinel weil ich heute dringend nachsehen muss ob eine wichtige Nachricht " +
                "von der Familie eingetroffen ist und danach schliesse ich sofort wieder"
            )
        assertTrue(JustificationRules.isSufficient(justification, minChars = 120))

        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        database = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        dataStoreFile = File(context.filesDir, "datastore/friction_privacy_test.preferences_pb")
        dataStoreFile.parentFile?.mkdirs()
        dataStoreFile.delete()
        val dataStore = PreferenceDataStoreFactory.create(scope = scope) { dataStoreFile }

        val rawPlans = RoomPlanRepository(database.planDao())
        val rawSettings = DataStoreSettingsRepository(dataStore)
        val clock = FakeClock()
        val gate = TimedFrictionGate(clock) { 300 }
        val gatedPlans = GatedPlanRepository(rawPlans, gate)
        val gatedSettings = GatedSettingsRepository(rawSettings, gate)
        val coordinator = FrictionCoordinator()

        val initialId = runBlocking {
            rawPlans.upsert(
                Plan(
                    id = PlanId(0),
                    name = "Social Media",
                    enabled = true,
                    apps = setOf(PackageName("com.example.social")),
                    windowMode = WindowMode.FIXED,
                    windowLengthSeconds = 3600,
                    quotaSeconds = 300,
                    activePeriods = emptyList(),
                ),
            )
        }
        val prefs = context.getSharedPreferences("friction_privacy_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("marker_check", "harmloser_wert").commit()

        rule.setContent {
            val uiScope = rememberCoroutineScope()
            MaterialTheme {
                FrictionGateHost(coordinator, gate, clock, Settings(frictionWaitSeconds = 90, minJustificationChars = 120)) {
                    Button(
                        onClick = {
                            uiScope.launch {
                                coordinator.guarded(FrictionRequest(initialId, "Plan ‚Social Media' wird pausiert")) {
                                    val existing = gatedPlans.plan(initialId)!!
                                    gatedPlans.upsert(existing.copy(enabled = false))
                                }
                            }
                        },
                        modifier = Modifier.testTag("pause_plan"),
                    ) { Text("Pausieren") }
                }
            }
        }

        rule.onNodeWithTag("pause_plan").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(FrictionTags.OPTION_JUSTIFY).performClick()
        rule.waitForIdle()
        // In Stücken eingeben, damit PasteGuard normales Tippen erlaubt.
        justification.chunked(20).forEach { chunk ->
            rule.onNodeWithTag(FrictionTags.INPUT).performTextInput(chunk)
        }
        rule.waitForIdle()
        rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsEnabled().performClick()
        rule.waitForIdle()

        // Sicherstellen, dass die Änderung tatsächlich in Room angekommen ist und DataStore geschrieben wurde.
        runBlocking {
            assertEquals(false, rawPlans.plan(initialId)?.enabled)
            gatedSettings.update { it.copy(warningsEnabled = false) }
            assertEquals(false, rawSettings.observe().first().warningsEnabled)
        }
        // WAL-Inhalt explizit in die Hauptdatei schreiben, bevor alle Dateien geprüft werden.
        database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()

        // 1. Alle Room-Tabellen per SQL prüfen.
        val sqlite = database.openHelper.readableDatabase
        val tables = mutableListOf<String>()
        sqlite.query("SELECT name FROM sqlite_master WHERE type='table'").use { cursor ->
            while (cursor.moveToNext()) tables += cursor.getString(0)
        }
        assertTrue(tables.contains("plan"))
        for (table in tables) {
            sqlite.query("SELECT * FROM `$table`").use { cursor ->
                while (cursor.moveToNext()) {
                    for (col in 0 until cursor.columnCount) {
                        val value = if (cursor.isNull(col)) "" else cursor.getString(col).orEmpty()
                        assertFalse("Marker in Tabelle $table gefunden", value.contains(sentinel, ignoreCase = true))
                        assertFalse("Textteil in Tabelle $table gefunden", value.contains("wichtige Nachricht", ignoreCase = true))
                    }
                }
            }
        }

        // 2. DataStore enthält nur die vier bekannten Einstellungsschlüssel (keinen Text, keinen Zähler; PRIV-23).
        val allowedKeys = setOf("frictionWaitSeconds", "minJustificationChars", "unlockWindowSeconds", "warningsEnabled")
        val prefsKeys = runBlocking { dataStore.data.first().asMap().keys.map { it.name }.toSet() }
        assertEquals("Unerwartete DataStore-Schlüssel: $prefsKeys", allowedKeys, prefsKeys)
        val dataStoreBytes = dataStoreFile.readBytes().toString(Charsets.ISO_8859_1)
        assertFalse(dataStoreBytes.contains(sentinel, ignoreCase = true))
        assertFalse(dataStoreBytes.contains("wichtige Nachricht", ignoreCase = true))

        // 3. Datenbankdateien (inkl. -wal/-shm), SharedPreferences, filesDir und cacheDir roh durchsuchen.
        val dataDir = context.applicationInfo.dataDir?.let(::File) ?: context.filesDir.parentFile!!
        val filesToScan = buildList {
            val dbFile = context.getDatabasePath(dbName)
            add(dbFile)
            add(File(dbFile.path + "-wal"))
            add(File(dbFile.path + "-shm"))
            addAll(dataDir.resolve("shared_prefs").walkTopDown().filter { it.isFile })
            addAll(context.filesDir.walkTopDown().filter { it.isFile })
            addAll(context.cacheDir.walkTopDown().filter { it.isFile })
        }.distinct().filter { it.isFile }

        assertTrue("Datenbankdatei sollte geprüft werden", filesToScan.any { it.name == dbName })
        assertTrue("DataStore-Datei sollte geprüft werden", filesToScan.any { it.name == dataStoreFile.name })
        assertTrue("SharedPreferences-Datei sollte geprüft werden", filesToScan.any { it.name == "friction_privacy_prefs.xml" })

        for (file in filesToScan) {
            val content = file.readBytes().toString(Charsets.ISO_8859_1)
            assertFalse("Marker in ${file.path} gefunden", content.contains(sentinel, ignoreCase = true))
            assertFalse("Begründungsteil in ${file.path} gefunden", content.contains("wichtige Nachricht", ignoreCase = true))
            assertFalse("Begründungsteil in ${file.path} gefunden", content.contains("Familie eingetroffen", ignoreCase = true))
        }
    }
}
