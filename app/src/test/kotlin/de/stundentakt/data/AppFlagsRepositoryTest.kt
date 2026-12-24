package de.stundentakt.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class AppFlagsRepositoryTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `speichert Flags im gemeinsamen DataStore und clear setzt beide zurueck`() = runTest {
        val storeScope = TestScope(testScheduler)
        val store = PreferenceDataStoreFactory.create(scope = storeScope) {
            tempFolder.newFile("settings.preferences_pb")
        }
        val settingsRepo = DataStoreSettingsRepository(store)
        val flagsRepo = DataStoreAppFlagsRepository(store)

        assertEquals(AppFlags(onboardingCompleted = false, batteryHintDismissed = false), flagsRepo.observe().first())

        settingsRepo.update { it.copy(unlockWindowSeconds = 600) }
        flagsRepo.setOnboardingCompleted(true)
        flagsRepo.setBatteryHintDismissed(true)

        assertTrue(flagsRepo.observe().first().onboardingCompleted)
        assertTrue(flagsRepo.observe().first().batteryHintDismissed)
        assertEquals(600, settingsRepo.observe().first().unlockWindowSeconds)

        // Entspricht DataWiper.wipeAll() auf dem gemeinsamen settingsStore (PRIV-24).
        store.edit { it.clear() }

        assertFalse(flagsRepo.observe().first().onboardingCompleted)
        assertFalse(flagsRepo.observe().first().batteryHintDismissed)
        assertEquals(Settings(), settingsRepo.observe().first())
    }
}
