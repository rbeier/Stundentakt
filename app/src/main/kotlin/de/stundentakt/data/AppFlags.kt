package de.stundentakt.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Lokale UI-Zustandsflags außerhalb des fachlichen [Settings]-Vertrags:
 * Abschluss des Onboardings und einmaliger Akku-Hinweis (ONB-05, ONB-12, PRIV-24).
 */
data class AppFlags(
    val onboardingCompleted: Boolean = false,
    val batteryHintDismissed: Boolean = false,
)

interface AppFlagsRepository {
    fun observe(): Flow<AppFlags>
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun setBatteryHintDismissed(dismissed: Boolean)
}

/**
 * Speichert [AppFlags] im bestehenden `settingsStore`, damit `DataWiper.wipeAll()` /
 * `AppContainer.wipeAllData()` sie automatisch mit zurücksetzt (PRIV-24).
 */
class DataStoreAppFlagsRepository(private val store: DataStore<Preferences>) : AppFlagsRepository {
    override fun observe(): Flow<AppFlags> = store.data.map { it.toAppFlags() }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        store.edit { prefs -> prefs[ONBOARDING_COMPLETED] = completed }
    }

    override suspend fun setBatteryHintDismissed(dismissed: Boolean) {
        store.edit { prefs -> prefs[BATTERY_HINT_DISMISSED] = dismissed }
    }

    private fun Preferences.toAppFlags(): AppFlags = AppFlags(
        onboardingCompleted = this[ONBOARDING_COMPLETED] ?: false,
        batteryHintDismissed = this[BATTERY_HINT_DISMISSED] ?: false,
    )

    private companion object {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboardingCompleted")
        val BATTERY_HINT_DISMISSED = booleanPreferencesKey("batteryHintDismissed")
    }
}
