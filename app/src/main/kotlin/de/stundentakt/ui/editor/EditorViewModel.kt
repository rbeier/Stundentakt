package de.stundentakt.ui.editor

import android.content.res.Resources
import de.stundentakt.R
import de.stundentakt.data.PlanRepository
import de.stundentakt.domain.ActivePeriod
import de.stundentakt.domain.PackageName
import de.stundentakt.domain.Plan
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.PlanValidator
import de.stundentakt.domain.PlanViolation
import de.stundentakt.domain.WindowMode
import de.stundentakt.ui.apps.AppCatalog
import de.stundentakt.ui.apps.InstalledAppInfo
import de.stundentakt.ui.format.ActivePeriodPreset
import de.stundentakt.ui.friction.FrictionAction
import de.stundentakt.ui.friction.FrictionCoordinator
import de.stundentakt.ui.friction.FrictionGate
import de.stundentakt.ui.friction.FrictionRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.DayOfWeek

data class PlanDraft(
    val id: PlanId = NEW_PLAN_ID,
    val name: String = "",
    val enabled: Boolean = true,
    val apps: Set<PackageName> = emptySet(),
    val windowMode: WindowMode = WindowMode.FIXED,
    val windowLengthSeconds: Int = DEFAULT_WINDOW_LENGTH_SECONDS,
    val quotaSeconds: Int = DEFAULT_QUOTA_SECONDS,
    val activePeriods: List<ActivePeriod> = emptyList(),
    val selectedPreset: ActivePeriodPreset = ActivePeriodPreset.ALWAYS,
    val customExpanded: Boolean = false,
) {
    val isNew: Boolean get() = id == NEW_PLAN_ID

    fun toPlan(resolvedName: String): Plan = Plan(
        id = id,
        name = resolvedName,
        enabled = enabled,
        apps = apps,
        windowMode = windowMode,
        windowLengthSeconds = windowLengthSeconds,
        quotaSeconds = quotaSeconds,
        activePeriods = activePeriods,
    )

    companion object {
        val NEW_PLAN_ID = PlanId(0)
        const val DEFAULT_WINDOW_LENGTH_SECONDS = 3600 // 1 h
        const val DEFAULT_QUOTA_SECONDS = 300 // 5 min
    }
}

data class EditorUiState(
    val draft: PlanDraft = PlanDraft(),
    val violations: List<PlanViolation> = emptyList(),
    val selectableApps: List<InstalledAppInfo> = emptyList(),
    val resolvedApps: Map<PackageName, InstalledAppInfo> = emptyMap(),
    val otherPlanNamesByApp: Map<PackageName, List<String>> = emptyMap(),
    val isLoading: Boolean = false,
    val isWaitingForEntryGate: Boolean = false,
)

/**
 * ViewModel für Plan-Editor und App-Auswahl (UI-20 bis UI-26, UI-30 bis UI-32).
 *
 * **Alle Schreibzugriffe** laufen ausschließlich über [gatedPlanRepository] und
 * [frictionCoordinator] (FRI-01 bis FRI-04, PLAN-04). Neue Pläne (`PlanId(0)`) sind
 * reibungsfrei (FRI-03).
 */
class EditorViewModel(
    private val planRepository: PlanRepository,
    private val gatedPlanRepository: PlanRepository,
    private val appCatalog: AppCatalog,
    private val frictionCoordinator: FrictionCoordinator,
    private val frictionGate: FrictionGate,
    private val resources: Resources,
    private val scope: CoroutineScope,
    private val validator: PlanValidator = PlanValidator(),
) {
    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    /** Wird beim direkten Einsprung aus dem Overlay aufgerufen, falls der Plan nicht existiert oder das Tor abgebrochen wurde. */
    private var lastLoadedOriginalName: String = ""

    fun openNew() {
        val selectable = appCatalog.loadSelectableApps()
        val draft = PlanDraft()
        lastLoadedOriginalName = ""
        _uiState.value = EditorUiState(
            draft = draft,
            violations = validator.validate(draft.toPlan("")),
            selectableApps = selectable,
            resolvedApps = selectable.associateBy { it.packageName },
        )
        loadOtherPlanUsage(excludingPlanId = null)
    }

    fun openExisting(
        planId: PlanId,
        fromExternalEntry: Boolean = false,
        onSavedOrClosed: () -> Unit = {},
    ) {
        val selectable = appCatalog.loadSelectableApps()
        _uiState.value = _uiState.value.copy(
            isLoading = true,
            isWaitingForEntryGate = fromExternalEntry,
            selectableApps = selectable,
        )
        scope.launch {
            val plan = planRepository.plan(planId)
            if (plan == null) {
                _uiState.value = _uiState.value.copy(isLoading = false, isWaitingForEntryGate = false)
                onSavedOrClosed()
                return@launch
            }
            val resolved = buildMap {
                selectable.forEach { put(it.packageName, it) }
                putAll(appCatalog.resolveApps(plan.apps - keys))
            }
            val preset = ActivePeriodPreset.detect(plan.activePeriods)
            val draft = PlanDraft(
                id = plan.id,
                name = plan.name,
                enabled = plan.enabled,
                apps = plan.apps,
                windowMode = plan.windowMode,
                windowLengthSeconds = plan.windowLengthSeconds,
                quotaSeconds = plan.quotaSeconds,
                activePeriods = plan.activePeriods,
                selectedPreset = preset,
                customExpanded = preset == ActivePeriodPreset.CUSTOM,
            )
            lastLoadedOriginalName = plan.name
            _uiState.value = EditorUiState(
                draft = draft,
                violations = validator.validate(draft.toPlan(plan.name)),
                selectableApps = selectable,
                resolvedApps = resolved,
                isLoading = false,
                isWaitingForEntryGate = fromExternalEntry,
            )
            loadOtherPlanUsage(excludingPlanId = plan.id)

            if (fromExternalEntry) {
                val request = FrictionRequest(
                    planId = plan.id,
                    description = resources.getString(R.string.friction_desc_edit_open, plan.name),
                    planName = plan.name,
                    action = FrictionAction.EDIT_OPEN,
                )
                val unlocked = frictionCoordinator.ensureUnlocked(request, frictionGate)
                _uiState.value = _uiState.value.copy(isWaitingForEntryGate = false)
                if (!unlocked) {
                    onSavedOrClosed()
                }
            }
        }
    }

    private fun loadOtherPlanUsage(excludingPlanId: PlanId?) {
        scope.launch {
            val allPlans = planRepository.observePlans().first()
            val map = LinkedHashMap<PackageName, MutableList<String>>()
            for (plan in allPlans) {
                if (excludingPlanId != null && plan.id == excludingPlanId) continue
                for (pkg in plan.apps) {
                    map.getOrPut(pkg) { mutableListOf() }.add(plan.name)
                }
            }
            _uiState.value = _uiState.value.copy(otherPlanNamesByApp = map)
        }
    }

    private fun updateDraft(transform: (PlanDraft) -> PlanDraft) {
        val current = _uiState.value
        val next = transform(current.draft)
        val effectiveName = resolvePlanName(next, current.resolvedApps)
        val violations = validator.validate(next.toPlan(effectiveName))
        _uiState.value = current.copy(draft = next, violations = violations)
    }

    fun setName(name: String) = updateDraft { it.copy(name = name) }

    fun toggleApp(packageName: PackageName) = updateDraft { draft ->
        val nextApps = if (packageName in draft.apps) draft.apps - packageName else draft.apps + packageName
        draft.copy(apps = nextApps)
    }

    fun removeApp(packageName: PackageName) = updateDraft { draft ->
        draft.copy(apps = draft.apps - packageName)
    }

    fun setWindowMode(mode: WindowMode) = updateDraft { draft ->
        val maxWindow = if (mode == WindowMode.SLIDING) {
            PlanValidator.MAX_SLIDING_SECONDS
        } else {
            Int.MAX_VALUE
        }
        val length = draft.windowLengthSeconds.coerceAtMost(maxWindow)
        val quota = draft.quotaSeconds.coerceAtMost(length)
        draft.copy(windowMode = mode, windowLengthSeconds = length, quotaSeconds = quota)
    }

    fun setWindowLength(seconds: Int) = updateDraft { draft ->
        val allowed = if (seconds in PlanValidator.ALLOWED_WINDOW_LENGTHS_SECONDS) {
            seconds
        } else {
            draft.windowLengthSeconds
        }
        // PLAN-23 / UI-22: Kontingent darf die Fensterlänge nie überschreiten.
        val coercedQuota = draft.quotaSeconds.coerceAtMost(allowed)
        draft.copy(windowLengthSeconds = allowed, quotaSeconds = coercedQuota)
    }

    /** Setzt das Kontingent in Minuten (1-Min-Schritte, UI-22), begrenzt auf 0..Fensterlänge. */
    fun setQuotaMinutes(minutes: Int) = updateDraft { draft ->
        val maxMinutes = draft.windowLengthSeconds / 60
        val clampedSeconds = minutes.coerceIn(0, maxMinutes) * 60
        draft.copy(quotaSeconds = clampedSeconds)
    }

    fun selectPreset(preset: ActivePeriodPreset) = updateDraft { draft ->
        if (preset == ActivePeriodPreset.CUSTOM) {
            val initialPeriods = if (draft.activePeriods.isEmpty()) {
                preset.toActivePeriods()
            } else {
                draft.activePeriods
            }
            draft.copy(
                selectedPreset = preset,
                activePeriods = initialPeriods,
                customExpanded = true,
            )
        } else {
            draft.copy(
                selectedPreset = preset,
                activePeriods = preset.toActivePeriods(),
                customExpanded = false,
            )
        }
    }

    fun addCustomPeriod() = updateDraft { draft ->
        val newPeriod = ActivePeriod(
            days = ActivePeriodPreset.WEEKDAYS_SET,
            startMinuteOfDay = 8 * 60,
            endMinuteOfDay = 22 * 60,
        )
        draft.copy(
            selectedPreset = ActivePeriodPreset.CUSTOM,
            activePeriods = draft.activePeriods + newPeriod,
            customExpanded = true,
        )
    }

    fun removePeriodAt(index: Int) = updateDraft { draft ->
        if (index !in draft.activePeriods.indices) return@updateDraft draft
        val remaining = draft.activePeriods.filterIndexed { i, _ -> i != index }
        if (remaining.isEmpty()) {
            draft.copy(
                activePeriods = emptyList(),
                selectedPreset = ActivePeriodPreset.ALWAYS,
                customExpanded = false,
            )
        } else {
            draft.copy(
                activePeriods = remaining,
                selectedPreset = ActivePeriodPreset.CUSTOM,
                customExpanded = true,
            )
        }
    }

    fun togglePeriodDay(index: Int, day: DayOfWeek) = updateDraft { draft ->
        if (index !in draft.activePeriods.indices) return@updateDraft draft
        val updated = draft.activePeriods.mapIndexed { i, period ->
            if (i != index) {
                period
            } else {
                val nextDays = if (day in period.days) period.days - day else period.days + day
                period.copy(days = nextDays)
            }
        }
        draft.copy(
            activePeriods = updated,
            selectedPreset = ActivePeriodPreset.CUSTOM,
            customExpanded = true,
        )
    }

    fun updatePeriodTimes(index: Int, startMinuteOfDay: Int, endMinuteOfDay: Int) = updateDraft { draft ->
        if (index !in draft.activePeriods.indices) return@updateDraft draft
        val updated = draft.activePeriods.mapIndexed { i, period ->
            if (i != index) {
                period
            } else {
                period.copy(
                    startMinuteOfDay = startMinuteOfDay.coerceIn(0, 1439),
                    endMinuteOfDay = endMinuteOfDay.coerceIn(0, 1439),
                )
            }
        }
        draft.copy(
            activePeriods = updated,
            selectedPreset = ActivePeriodPreset.CUSTOM,
            customExpanded = true,
        )
    }

    /** PLAN-02: Fehlt der Name, wird der Anzeigename der ersten App verwendet. */
    fun resolvedAppLabels(draft: PlanDraft = _uiState.value.draft): List<String> =
        draft.apps.map { pkg ->
            _uiState.value.resolvedApps[pkg]?.label ?: pkg.value
        }

    private fun resolvePlanName(draft: PlanDraft, resolvedApps: Map<PackageName, InstalledAppInfo>): String {
        val trimmed = draft.name.trim()
        if (trimmed.isNotEmpty()) return trimmed
        val firstApp = draft.apps.firstOrNull() ?: return ""
        return resolvedApps[firstApp]?.label ?: firstApp.value
    }

    /**
     * Speichert den Entwurf. Bei einem neuen Plan (`PlanId(0)`) reibungsfrei (FRI-03, PLAN-04);
     * bei einem bestehenden Plan zwingend durch `frictionCoordinator` + `gatedPlanRepository` (FRI-01).
     * Bei Abbruch bleibt der Entwurf unverändert (FRI-34).
     */
    fun save(onSaved: (PlanId) -> Unit) {
        val current = _uiState.value
        val resolvedName = resolvePlanName(current.draft, current.resolvedApps)
        val plan = current.draft.toPlan(resolvedName)
        val violations = validator.validate(plan)
        if (violations.isNotEmpty()) {
            _uiState.value = current.copy(violations = violations)
            return
        }
        scope.launch {
            val savedId = if (current.draft.isNew) {
                gatedPlanRepository.upsert(plan)
            } else {
                val displayName = lastLoadedOriginalName.ifBlank { resolvedName }
                val description = resources.getString(R.string.friction_desc_save, displayName)
                frictionCoordinator.guarded(
                    FrictionRequest(
                        planId = plan.id,
                        description = description,
                        planName = displayName,
                        action = FrictionAction.SAVE,
                    ),
                ) {
                    gatedPlanRepository.upsert(plan)
                }
            }
            if (savedId != null) {
                onSaved(savedId)
            }
        }
    }

    /** FRI-01/02: Löschen im Editor durchläuft das Reibungstor. */
    fun delete(onDeleted: () -> Unit) {
        val draft = _uiState.value.draft
        if (draft.isNew) return
        val displayName = lastLoadedOriginalName.ifBlank { draft.name }
        val description = resources.getString(R.string.friction_desc_delete, displayName)
        scope.launch {
            val result = frictionCoordinator.guarded(
                FrictionRequest(
                    planId = draft.id,
                    description = description,
                    planName = displayName,
                    action = FrictionAction.DELETE,
                ),
            ) {
                gatedPlanRepository.delete(draft.id)
                true
            }
            if (result == true) {
                onDeleted()
            }
        }
    }
}
