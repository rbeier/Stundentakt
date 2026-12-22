package de.stundentakt.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import de.stundentakt.data.db.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** PRIV-24: "Alle Daten löschen" - Datenbank und Einstellungen in einem Schritt (ohne Reibung). */
class DataWiper(
    private val database: AppDatabase,
    private val settingsStore: DataStore<Preferences>,
) {
    suspend fun wipeAll() {
        withContext(Dispatchers.IO) { database.clearAllTables() }
        settingsStore.edit { it.clear() }
    }
}
