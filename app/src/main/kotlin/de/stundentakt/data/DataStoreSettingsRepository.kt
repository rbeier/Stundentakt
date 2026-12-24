package de.stundentakt.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** ARC-32: Einstellungen liegen in DataStore, nicht in Room. Fehlende Schlüssel = Standardwert. */
class DataStoreSettingsRepository(private val store: DataStore<Preferences>) : SettingsRepository {
    override fun observe(): Flow<Settings> = store.data.map { it.toSettings() }

    override suspend fun update(transform: (Settings) -> Settings) {
        store.edit { prefs ->
            val next = transform(prefs.toSettings())
            prefs[UNLOCK_WINDOW] = next.unlockWindowSeconds
            prefs[WARNINGS] = next.warningsEnabled
        }
    }

    private fun Preferences.toSettings(): Settings {
        val d = Settings()
        return Settings(
            unlockWindowSeconds = this[UNLOCK_WINDOW] ?: d.unlockWindowSeconds,
            warningsEnabled = this[WARNINGS] ?: d.warningsEnabled,
        )
    }

    private companion object {
        val UNLOCK_WINDOW = intPreferencesKey("unlockWindowSeconds")
        val WARNINGS = booleanPreferencesKey("warningsEnabled")
    }
}
