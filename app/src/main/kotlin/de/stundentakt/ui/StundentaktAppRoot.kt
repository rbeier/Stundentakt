package de.stundentakt.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import de.stundentakt.data.AppFlags
import de.stundentakt.data.AppFlagsRepository
import de.stundentakt.data.PlanRepository
import de.stundentakt.data.Settings
import de.stundentakt.data.SettingsRepository
import de.stundentakt.data.UsageRepository
import de.stundentakt.domain.Clock
import de.stundentakt.domain.DefaultQuotaCalculator
import de.stundentakt.domain.QuotaCalculator
import de.stundentakt.system.EnforcementStatus
import de.stundentakt.ui.apps.AndroidAppCatalog
import de.stundentakt.ui.apps.AppCatalog
import de.stundentakt.ui.apps.AppPickerScreen
import de.stundentakt.ui.editor.EditorScreen
import de.stundentakt.ui.editor.EditorViewModel
import de.stundentakt.ui.friction.EditPlanRequest
import de.stundentakt.ui.friction.FrictionCoordinator
import de.stundentakt.ui.friction.FrictionGateHost
import de.stundentakt.ui.friction.GatedSettingsRepository
import de.stundentakt.ui.friction.TimedFrictionGate
import de.stundentakt.ui.navigation.AppNavigator
import de.stundentakt.ui.navigation.AppScreen
import de.stundentakt.ui.onboarding.BatteryHintPolicy
import de.stundentakt.ui.onboarding.OnboardingScreen
import de.stundentakt.ui.onboarding.SystemSettingsIntents
import de.stundentakt.ui.overview.OverviewScreen
import de.stundentakt.ui.overview.OverviewStatusHeader
import de.stundentakt.ui.overview.OverviewViewModel
import de.stundentakt.ui.settings.PrivacyScreen
import de.stundentakt.ui.settings.SettingsScreen
import de.stundentakt.ui.settings.SettingsViewModel
import de.stundentakt.ui.theme.StundentaktTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Gemeinsame App-Wurzel für alle Bildschirme (Plan 08 & 09), umschlossen von [FrictionGateHost]
 * (FRI-34).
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
    gatedSettingsRepository: SettingsRepository? = null,
    appFlagsRepository: AppFlagsRepository? = null,
    enforcementStatusFlow: StateFlow<EnforcementStatus>? = null,
    onWipeAllData: suspend () -> Unit = {},
    appVersion: String = "0.1.0",
    manufacturer: String = Build.MANUFACTURER.orEmpty(),
    onOpenAccessibilitySettings: (() -> Unit)? = null,
    onOpenOverlaySettings: (() -> Unit)? = null,
    onOpenBatterySettings: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val resources = context.resources
    val scope = rememberCoroutineScope()
    val resolvedCatalog = remember(context, appCatalog) { appCatalog ?: AndroidAppCatalog(context) }
    val resolvedCalculator = remember(clock, quotaCalculator) { quotaCalculator ?: DefaultQuotaCalculator(clock) }
    val resolvedGatedSettings = remember(settingsRepository, frictionGate, gatedSettingsRepository) {
        gatedSettingsRepository ?: GatedSettingsRepository(settingsRepository, frictionGate)
    }
    val resolvedStatusFlow = remember(enforcementStatusFlow) {
        enforcementStatusFlow ?: MutableStateFlow(
            EnforcementStatus(serviceEnabled = true, serviceConnected = true, overlayPermissionGranted = true),
        )
    }
    val openAccessibility = onOpenAccessibilitySettings ?: { SystemSettingsIntents.openAccessibilitySettings(context) }
    val openOverlay = onOpenOverlaySettings ?: { SystemSettingsIntents.openOverlayPermission(context) }
    val openBattery = onOpenBatterySettings ?: { SystemSettingsIntents.openBatteryOptimizationSettings(context) }

    val settings by settingsRepository.observe().collectAsState(initial = Settings())
    val enforcementStatus by resolvedStatusFlow.collectAsState()
    val appFlagsState = if (appFlagsRepository != null) {
        appFlagsRepository.observe().collectAsState(initial = null)
    } else {
        remember { mutableStateOf<AppFlags?>(AppFlags(onboardingCompleted = true)) }
    }
    val appFlags = appFlagsState.value

    val navigator = remember { AppNavigator() }
    var initialRouteResolved by remember { mutableStateOf(false) }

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
    val settingsViewModel = remember(settingsRepository, resolvedGatedSettings, frictionCoordinator, onWipeAllData) {
        SettingsViewModel(
            settingsRepository = settingsRepository,
            gatedSettingsRepository = resolvedGatedSettings,
            frictionCoordinator = frictionCoordinator,
            onWipeAllData = onWipeAllData,
            resources = resources,
            scope = scope,
        )
    }

    val overviewState by overviewViewModel.uiState.collectAsState()
    val editorState by editorViewModel.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current

    // FRI-07: Einsprung aus dem Blockier-Overlay öffnet genau den Editor und startet sofort das Tor
    // (auch bei noch nicht abgeschlossenem Onboarding).
    LaunchedEffect(externalEditRequest) {
        val request = externalEditRequest ?: return@LaunchedEffect
        initialRouteResolved = true
        onExternalEditConsumed()
        navigator.openEditPlan(request.planId, fromExternalEntry = true)
        editorViewModel.openExisting(
            planId = request.planId,
            fromExternalEntry = true,
            onSavedOrClosed = { navigator.openOverview() },
        )
    }

    // ONB-01: Bei frischer Installation zuerst das Onboarding anzeigen.
    LaunchedEffect(appFlags, initialRouteResolved) {
        if (initialRouteResolved) return@LaunchedEffect
        val loadedFlags = appFlags ?: return@LaunchedEffect
        initialRouteResolved = true
        if (!loadedFlags.onboardingCompleted) {
            navigator.openOnboarding(fromSettings = false)
        }
    }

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

    val finishOnboarding: (Boolean) -> Unit = { fromSettings ->
        scope.launch {
            appFlagsRepository?.setOnboardingCompleted(true)
            if (fromSettings) {
                navigator.openSettings()
            } else {
                // ONB-06: Nach dem ersten Onboarding direkt zum Anlegen des ersten Plans.
                val hasPlans = planRepository.observePlans().first().isNotEmpty()
                if (!hasPlans) {
                    editorViewModel.openNew()
                    navigator.openNewPlan()
                } else {
                    navigator.openOverview()
                }
            }
        }
    }

    StundentaktTheme {
        Surface(
            modifier = Modifier.fillMaxSize().testTag(MainActivity.ROOT_TAG),
            color = MaterialTheme.colorScheme.background,
        ) {
            if (!initialRouteResolved) {
                return@Surface
            }
            FrictionGateHost(
                coordinator = frictionCoordinator,
                gate = frictionGate,
                clock = clock,
                settings = settings,
            ) {
                BackHandler(
                    enabled = navigator.current != AppScreen.Overview &&
                        !(navigator.current is AppScreen.Onboarding && !(navigator.current as AppScreen.Onboarding).fromSettings),
                ) {
                    navigator.navigateBack()
                }
                when (val screen = navigator.current) {
                    is AppScreen.Onboarding -> {
                        OnboardingScreen(
                            enforcementStatus = enforcementStatus,
                            hasPlans = overviewState.items.isNotEmpty(),
                            onOpenAccessibilitySettings = openAccessibility,
                            onOpenOverlaySettings = openOverlay,
                            onComplete = { finishOnboarding(screen.fromSettings) },
                            onSkip = { finishOnboarding(screen.fromSettings) },
                            onBackFromFirstStep = if (screen.fromSettings) {
                                { navigator.openSettings() }
                            } else {
                                null
                            },
                        )
                    }
                    AppScreen.Overview -> {
                        val showBatteryHint = appFlags?.batteryHintDismissed == false &&
                            BatteryHintPolicy.shouldShowHint(manufacturer)
                        OverviewScreen(
                            state = overviewState,
                            zone = clock.zone(),
                            enforcementReady = enforcementStatus.enforcing,
                            onOpenSettings = { navigator.openSettings() },
                            headerContent = {
                                OverviewStatusHeader(
                                    enforcementStatus = enforcementStatus,
                                    showBatteryHint = showBatteryHint,
                                    manufacturerDisplayName = manufacturer.trim().ifEmpty { "Android" },
                                    onOpenAccessibilitySettings = openAccessibility,
                                    onOpenOverlaySettings = openOverlay,
                                    onOpenBatterySettings = openBattery,
                                    onDismissBatteryHint = {
                                        scope.launch { appFlagsRepository?.setBatteryHintDismissed(true) }
                                    },
                                )
                            },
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
                    AppScreen.Settings -> {
                        SettingsScreen(
                            settings = settings,
                            enforcementStatus = enforcementStatus,
                            appVersion = appVersion,
                            frictionGate = frictionGate,
                            onBack = { navigator.openOverview() },
                            onFrictionWaitChange = settingsViewModel::setFrictionWaitSeconds,
                            onMinJustificationCharsChange = settingsViewModel::setMinJustificationChars,
                            onUnlockWindowChange = settingsViewModel::setUnlockWindowSeconds,
                            onWarningsEnabledChange = settingsViewModel::setWarningsEnabled,
                            onOpenAccessibilitySettings = openAccessibility,
                            onOpenOverlaySettings = openOverlay,
                            onReplayOnboarding = { navigator.openOnboarding(fromSettings = true) },
                            onOpenPrivacy = { navigator.openPrivacy() },
                            onWipeAllData = {
                                settingsViewModel.wipeAllData {
                                    navigator.openOnboarding(fromSettings = false)
                                }
                            },
                        )
                    }
                    AppScreen.Privacy -> {
                        PrivacyScreen(
                            onBack = { navigator.openSettings() },
                        )
                    }
                }
            }
        }
    }
}

private const val LIVE_REFRESH_MILLIS = 1000L
