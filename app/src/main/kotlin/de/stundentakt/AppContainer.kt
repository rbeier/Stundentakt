package de.stundentakt

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import de.stundentakt.data.AppFlagsRepository
import de.stundentakt.data.DataStoreAppFlagsRepository
import de.stundentakt.data.DataStoreSettingsRepository
import de.stundentakt.data.DataWiper
import de.stundentakt.data.PlanRepository
import de.stundentakt.data.RetentionCleaner
import de.stundentakt.data.RoomPlanRepository
import de.stundentakt.data.RoomUsageRepository
import de.stundentakt.data.Settings
import de.stundentakt.data.SettingsRepository
import de.stundentakt.data.SystemClock
import de.stundentakt.data.UsageRepository
import de.stundentakt.data.db.AppDatabase
import de.stundentakt.domain.Clock
import de.stundentakt.enforcement.DefaultEnforcementEngine
import de.stundentakt.enforcement.EnforcementEngine
import de.stundentakt.enforcement.overlay.OverlayBlockPresenter
import de.stundentakt.system.BlockPresenter
import de.stundentakt.system.EnforcementRuntime
import de.stundentakt.system.EnforcementStatusMonitor
import de.stundentakt.system.StundentaktAccessibilityService
import de.stundentakt.system.SystemActions
import de.stundentakt.ui.friction.FrictionCoordinator
import de.stundentakt.ui.friction.GateRevocation
import de.stundentakt.ui.friction.GatedPlanRepository
import de.stundentakt.ui.friction.GatedSettingsRepository
import de.stundentakt.ui.friction.TimedFrictionGate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

/**
 * Ort der manuellen Verdrahtung (ARC-17, kein DI-Framework). Spätere Pläne hängen hier
 * ihre langlebigen Objekte ein.
 */
open class AppContainer(context: Context, private val scope: CoroutineScope) {
    private val appContext: Context = context.applicationContext
    open val clock: Clock = SystemClock(context)

    private val database: AppDatabase by lazy { AppDatabase.open(context) }
    private val settingsStore: DataStore<Preferences> by lazy {
        PreferenceDataStoreFactory.create(scope = scope) {
            context.applicationContext.filesDir.resolve("datastore/settings.preferences_pb")
        }
    }

    open val planRepository: PlanRepository by lazy { RoomPlanRepository(database.planDao()) }
    open val usageRepository: UsageRepository by lazy { RoomUsageRepository(database.usageSegmentDao(), clock) }
    open val settingsRepository: SettingsRepository by lazy { DataStoreSettingsRepository(settingsStore) }
    open val appFlagsRepository: AppFlagsRepository by lazy { DataStoreAppFlagsRepository(settingsStore) }
    open val retentionCleaner: RetentionCleaner by lazy { RetentionCleaner(usageRepository, clock) }
    val dataWiper: DataWiper by lazy { DataWiper(database, settingsStore) }

    // --- Plan 07: Reibungstor ------------------------------------------------------------

    private val settingsSnapshot by lazy { settingsRepository.observe().stateIn(scope, SharingStarted.Eagerly, Settings()) }

    /** Freigabefenster je Plan (nur im Speicher). Dauer: `Settings.unlockWindowSeconds` beim `grant`. */
    open val frictionGate: TimedFrictionGate by lazy { TimedFrictionGate(clock) { settingsSnapshot.value.unlockWindowSeconds } }

    /** Beendet Freigabefenster bei Hintergrund und Bildschirm aus; `StundentaktApp` hängt es ein. */
    val gateRevocation: GateRevocation by lazy { GateRevocation(frictionGate) }

    /** Für ViewModels von Plan 08/09: holt bei Bedarf das Tor und wiederholt den Schreibzugriff. */
    open val frictionCoordinator: FrictionCoordinator = FrictionCoordinator()

    /** **Alle** Schreibzugriffe der Oberfläche auf Pläne laufen hierüber (FRI-01); `planRepository` nur lesend. */
    open val gatedPlanRepository: PlanRepository by lazy { GatedPlanRepository(planRepository, frictionGate) }

    /** Einstellungen mit Tor (FRI-04/05); Plan 09 schreibt hierüber. */
    open val gatedSettingsRepository: SettingsRepository by lazy { GatedSettingsRepository(settingsRepository, frictionGate) }

    // --- Plan 05: Systemanbindung --------------------------------------------------------

    /** Quelle für `EnforcementStatus` (Plan 09): `container.statusMonitor.status`. */
    open val statusMonitor: EnforcementStatusMonitor by lazy { EnforcementStatusMonitor.forContext(appContext) }

    /** Aktionen, die nur der Bedienungshilfen-Dienst kann (zum Startbildschirm); für Plan 06. */
    val systemActions: SystemActions = SystemActions()

    /**
     * Überlagerung (Plan 06): Blockier-Overlay und Vorwarnung. **Austauschpunkt:** Tests überschreiben dies.
     */
    protected open fun createBlockPresenter(): BlockPresenter =
        OverlayBlockPresenter.create(appContext, clock, systemActions::goHome)

    /**
     * Engine (Plan 04), aus Plänen und den Segmenten der letzten 24 h der Datenbank wiederhergestellt
     * (ROB-20). **Austauschpunkt:** Tests und Plan 04 überschreiben dies. Wird beim Start und nach
     * jedem `enforcement.reset()` aufgerufen. `ShowWarning` filtert die Laufzeit nach
     * `Settings.warningsEnabled`, die Engine bekommt deshalb keinen eigenen Schalter.
     */
    protected open suspend fun createEngine(): EnforcementEngine =
        DefaultEnforcementEngine.restore(clock, planRepository, usageRepository, screenUnlocked())

    /**
     * "Alle Daten löschen" (PRIV-24) samt Neuaufbau der Engine. Plan 09 ruft dies statt
     * `dataWiper.wipeAll()` direkt auf. (Die gelöschten Pläne erreichen die Engine zusätzlich
     * über `observePlans()` als `PlansChanged`; der Neuaufbau verwirft auch Verbrauch und Ticks.)
     */
    open suspend fun wipeAllData() {
        dataWiper.wipeAll()
        enforcement.reset()
    }

    protected open fun screenUnlocked(): Boolean = StundentaktAccessibilityService.isScreenUnlocked(appContext)

    /** Verbindet Engine und System; gestartet vom Dienst und vom `BootReceiver`. */
    open val enforcement: EnforcementRuntime by lazy {
        EnforcementRuntime(
            scope = scope,
            engineFactory = ::createEngine,
            plans = planRepository,
            usage = usageRepository,
            settings = settingsRepository,
            clock = clock,
            presenter = createBlockPresenter(),
            screenUnlocked = ::screenUnlocked,
        )
    }
}
