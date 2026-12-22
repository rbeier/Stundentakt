package de.stundentakt

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import de.stundentakt.data.DataStoreSettingsRepository
import de.stundentakt.data.DataWiper
import de.stundentakt.data.PlanRepository
import de.stundentakt.data.RetentionCleaner
import de.stundentakt.data.RoomPlanRepository
import de.stundentakt.data.RoomUsageRepository
import de.stundentakt.data.SettingsRepository
import de.stundentakt.data.SystemClock
import de.stundentakt.data.UsageRepository
import de.stundentakt.data.db.AppDatabase
import de.stundentakt.domain.Clock
import kotlinx.coroutines.CoroutineScope

/**
 * Ort der manuellen Verdrahtung (ARC-17, kein DI-Framework). Spätere Pläne hängen hier
 * ihre langlebigen Objekte ein.
 */
class AppContainer(context: Context, scope: CoroutineScope) {
    val clock: Clock = SystemClock(context)

    private val database: AppDatabase by lazy { AppDatabase.open(context) }
    private val settingsStore: DataStore<Preferences> by lazy {
        PreferenceDataStoreFactory.create(scope = scope) {
            context.applicationContext.filesDir.resolve("datastore/settings.preferences_pb")
        }
    }

    val planRepository: PlanRepository by lazy { RoomPlanRepository(database.planDao()) }
    val usageRepository: UsageRepository by lazy { RoomUsageRepository(database.usageSegmentDao(), clock) }
    val settingsRepository: SettingsRepository by lazy { DataStoreSettingsRepository(settingsStore) }
    val retentionCleaner: RetentionCleaner by lazy { RetentionCleaner(usageRepository, clock) }
    val dataWiper: DataWiper by lazy { DataWiper(database, settingsStore) }
}
