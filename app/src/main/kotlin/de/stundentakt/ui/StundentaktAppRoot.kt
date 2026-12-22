package de.stundentakt.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import de.stundentakt.data.PlanRepository
import de.stundentakt.data.Settings
import de.stundentakt.data.SettingsRepository
import de.stundentakt.data.UsageRepository
import de.stundentakt.domain.Clock
import de.stundentakt.domain.DefaultQuotaCalculator
import de.stundentakt.domain.QuotaCalculator
import de.stundentakt.ui.apps.AndroidAppCatalog
import de.stundentakt.ui.apps.AppCatalog
import de.stundentakt.ui.apps.AppPickerScreen
import de.stundentakt.ui.editor.EditorScreen
import de.stundentakt.ui.editor.EditorViewModel
import de.stundentakt.ui.friction.EditPlanRequest
import de.stundentakt.ui.friction.FrictionCoordinator
import de.stundentakt.ui.friction.FrictionGateHost
import de.stundentakt.ui.friction.TimedFrictionGate
import de.stundentakt.ui.navigation.AppNavigator
import de.stundentakt.ui.navigation.AppScreen
import de.stundentakt.ui.overview.OverviewScreen
import de.stundentakt.ui.overview.OverviewViewModel
import de.stundentakt.ui.theme.StundentaktTheme
import kotlinx.coroutines.delay

/**
 * Gemeinsame App-Wurzel für die drei Bildschirme (Plan 08), umschlossen von [FrictionGateHost]
 * (FRI-34). Plan 09 hängt hier Warnkarte (`overviewHeaderContent`), `enforcementReady` und
 * `onOpenSettings` ein.
 */
@Composable
fun StundentaktAppRoot(
    clock: Clock,
    planRepository: PlanRepository,
    gatedPlanRepository: PlanRepository,
    usageRepository: UsageRepository,
    settingsRepository: SettingsRepository,
    frictionCoordinator: FrictionCoordinator,
    frictionGate: TimedFrictionGate,
    externalEditRequest: EditPlanRequest? = null,
    onExternalEditConsumed: () -> Unit = {},
    appCatalog: AppCatalog? = null,
    quotaCalculator: QuotaCalculator? = null,
    enforcementReady: Boolean = true,
    onOpenSettings: () -> Unit = {},
    overviewHeaderContent: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val resources = context.resources
    val scope = rememberCoroutineScope()
    val resolvedCatalog = remember(context, appCatalog) { appCatalog ?: AndroidAppCatalog(context) }
    val resolvedCalculator = remember(clock, quotaCalculator) { quotaCalculator ?: DefaultQuotaCalculator(clock) }
    val settings by settingsRepository.observe().collectAsState(initial = Settings())

    val navigator = remember { AppNavigator() }
    val overviewViewModel = remember(planRepository, gatedPlanRepository, usageRepository, resolvedCalculator, clock, resolvedCatalog, frictionCoordinator) {
        OverviewViewModel(
            planRepository = planRepository,
            gatedPlanRepository = gatedPlanRepository,
            usageRepository = usageRepository,
            quotaCalculator = resolvedCalculator,
            clock = clock,
            appCatalog = resolvedCatalog,
            frictionCoordinator = frictionCoordinator,
            resources = resources,
            scope = scope,
        )
    }
    val editorViewModel = remember(planRepository, gatedPlanRepository, resolvedCatalog, frictionCoordinator, frictionGate) {
        EditorViewModel(
            planRepository = planRepository,
            gatedPlanRepository = gatedPlanRepository,
            appCatalog = resolvedCatalog,
            frictionCoordinator = frictionCoordinator,
            frictionGate = frictionGate,
            resources = resources,
            scope = scope,
        )
    }

    val overviewState by overviewViewModel.uiState.collectAsState()
    val editorState by editorViewModel.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current

    // UI-17: Restzeit live aktualisieren, solange die Übersicht sichtbar ist.
    LaunchedEffect(navigator.current, lifecycleOwner) {
        if (navigator.current == AppScreen.Overview) {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    overviewViewModel.refresh()
                    delay(LIVE_REFRESH_MILLIS)
                }
            }
        }
    }

    // FRI-07: Einsprung aus dem Blockier-Overlay öffnet genau den Editor und startet sofort das Tor.
    LaunchedEffect(externalEditRequest) {
        val request = externalEditRequest ?: return@LaunchedEffect
        onExternalEditConsumed()
        navigator.openEditPlan(request.planId, fromExternalEntry = true)
        editorViewModel.openExisting(
            planId = request.planId,
            fromExternalEntry = true,
            onSavedOrClosed = { navigator.openOverview() },
        )
    }

    StundentaktTheme {
        Box(Modifier.fillMaxSize().testTag(MainActivity.ROOT_TAG)) {
            FrictionGateHost(
                coordinator = frictionCoordinator,
                gate = frictionGate,
                clock = clock,
                settings = settings,
            ) {
                BackHandler(enabled = navigator.current != AppScreen.Overview) {
                    navigator.navigateBack()
                }
                when (navigator.current) {
                    AppScreen.Overview -> {
                        OverviewScreen(
                            state = overviewState,
                            zone = clock.zone(),
                            enforcementReady = enforcementReady,
                            onOpenSettings = onOpenSettings,
                            headerContent = overviewHeaderContent,
                            onAddPlan = {
                                editorViewModel.openNew()
                                navigator.openNewPlan()
                            },
                            onEditPlan = { plan ->
                                editorViewModel.openExisting(plan.id)
                                navigator.openEditPlan(plan.id)
                            },
                            onToggleEnabled = overviewViewModel::toggleEnabled,
                            onDeletePlan = overviewViewModel::deletePlan,
                        )
                    }
                    is AppScreen.Editor -> {
                        EditorScreen(
                            state = editorState,
                            frictionGate = frictionGate,
                            onBack = { navigator.openOverview() },
                            onNameChange = editorViewModel::setName,
                            onOpenAppPicker = { navigator.openAppPicker() },
                            onRemoveApp = editorViewModel::removeApp,
                            onWindowModeChange = editorViewModel::setWindowMode,
                            onWindowLengthChange = editorViewModel::setWindowLength,
                            onQuotaMinutesChange = editorViewModel::setQuotaMinutes,
                            onPresetSelected = editorViewModel::selectPreset,
                            onAddCustomPeriod = editorViewModel::addCustomPeriod,
                            onRemovePeriod = editorViewModel::removePeriodAt,
                            onTogglePeriodDay = editorViewModel::togglePeriodDay,
                            onUpdatePeriodTimes = editorViewModel::updatePeriodTimes,
                            onSave = {
                                editorViewModel.save(onSaved = { navigator.openOverview() })
                            },
                            onDelete = {
                                editorViewModel.delete(onDeleted = { navigator.openOverview() })
                            },
                        )
                    }
                    AppScreen.AppPicker -> {
                        AppPickerScreen(
                            selectableApps = editorState.selectableApps,
                            selectedPackages = editorState.draft.apps,
                            resolvedApps = editorState.resolvedApps,
                            otherPlanNamesByApp = editorState.otherPlanNamesByApp,
                            onToggleApp = editorViewModel::toggleApp,
                            onDone = { navigator.closeAppPicker() },
                        )
                    }
                }
            }
        }
    }
}

private const val LIVE_REFRESH_MILLIS = 1000L
