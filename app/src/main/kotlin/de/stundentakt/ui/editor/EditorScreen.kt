package de.stundentakt.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.stundentakt.R
import de.stundentakt.domain.ActivePeriod
import de.stundentakt.domain.PackageName
import de.stundentakt.domain.PlanValidator
import de.stundentakt.domain.PlanViolation
import de.stundentakt.domain.WindowMode
import de.stundentakt.ui.apps.AppIcon
import de.stundentakt.ui.apps.InstalledAppInfo
import de.stundentakt.ui.format.ActivePeriodPreset
import de.stundentakt.ui.format.PlanFormatting
import de.stundentakt.ui.friction.TimedFrictionGate
import de.stundentakt.ui.friction.UnlockWindowIndicator
import java.time.DayOfWeek
import kotlin.math.roundToInt

object EditorTags {
    const val SCREEN = "editor_screen"
    const val BACK = "editor_back"
    const val DELETE = "editor_delete"
    const val UNLOCK_INDICATOR = "editor_unlock_indicator"
    const val NAME_INPUT = "editor_name_input"
    const val APPS_BUTTON = "editor_apps_button"
    const val APPS_ERROR = "editor_apps_error"
    const val MODE_FIXED = "editor_mode_fixed"
    const val MODE_SLIDING = "editor_mode_sliding"
    const val MODE_HINT = "editor_mode_hint"
    const val QUOTA_VALUE = "editor_quota_value"
    const val QUOTA_SLIDER = "editor_quota_slider"
    const val QUOTA_SLIDER_CONTAINER = "editor_quota_slider_container"
    const val CUSTOM_SECTION = "editor_custom_section"
    const val ADD_PERIOD = "editor_add_period"
    const val SUMMARY = "editor_summary"
    const val SAVE = "editor_save"
    const val VALIDATION_MESSAGES = "editor_validation_messages"

    fun appChip(pkg: String) = "editor_app_chip_$pkg"
    fun windowLength(seconds: Int) = "editor_window_length_$seconds"
    fun preset(preset: ActivePeriodPreset) = "editor_preset_${preset.name}"
    fun periodRow(index: Int) = "editor_period_row_$index"
    fun periodRemove(index: Int) = "editor_period_remove_$index"
    fun periodDay(index: Int, day: DayOfWeek) = "editor_period_${index}_day_${day.name}"
    fun periodStart(index: Int) = "editor_period_${index}_start"
    fun periodEnd(index: Int) = "editor_period_${index}_end"
}

/**
 * Plan-Editor (UI-20 bis UI-26).
 *
 * Reihenfolge der Felder (UI-20):
 * 1. Name
 * 2. Apps
 * 3. Fenstermodus
 * 4. Fensterlänge
 * 5. Kontingent
 * 6. Geltungszeiten
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(
    state: EditorUiState,
    frictionGate: TimedFrictionGate?,
    onBack: () -> Unit,
    onNameChange: (String) -> Unit,
    onOpenAppPicker: () -> Unit,
    onRemoveApp: (PackageName) -> Unit,
    onWindowModeChange: (WindowMode) -> Unit,
    onWindowLengthChange: (Int) -> Unit,
    onQuotaMinutesChange: (Int) -> Unit,
    onPresetSelected: (ActivePeriodPreset) -> Unit,
    onAddCustomPeriod: () -> Unit,
    onRemovePeriod: (Int) -> Unit,
    onTogglePeriodDay: (Int, DayOfWeek) -> Unit,
    onUpdatePeriodTimes: (Int, Int, Int) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalContext.current.resources
    val draft = state.draft
    var showDeleteDialog by remember { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val selectedAppInfos = remember(draft.apps, state.resolvedApps) {
        draft.apps.map { pkg ->
            state.resolvedApps[pkg] ?: InstalledAppInfo(pkg, pkg.value, null, isInstalled = false)
        }
    }
    val summaryText = PlanFormatting.formatPlanSummary(
        resources = resources,
        appLabels = selectedAppInfos.map { it.label },
        windowMode = draft.windowMode,
        windowLengthSeconds = draft.windowLengthSeconds,
        quotaSeconds = draft.quotaSeconds,
        activePeriods = draft.activePeriods,
    )

    if (showDeleteDialog) {
        val displayName = draft.name.ifBlank { selectedAppInfos.firstOrNull()?.label.orEmpty() }
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.editor_delete_confirm_title)) },
            text = { Text(stringResource(R.string.editor_delete_confirm_body, displayName)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDelete()
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .testTag(EditorTags.SCREEN),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (draft.isNew) R.string.editor_title_new else R.string.editor_title_edit,
                        ),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(48.dp).testTag(EditorTags.BACK),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    if (!draft.isNew) {
                        IconButton(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier.size(48.dp).testTag(EditorTags.DELETE),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete),
                                contentDescription = stringResource(R.string.editor_delete_plan),
                            )
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = {
            // UI-23, PLAN-38: Zusammenfassung dauerhaft sichtbar über dem Speichern-Knopf.
            // Surface reicht bis zum unteren Bildschirmrand; Insets liegen innen (UI-04).
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = summaryText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag(EditorTags.SUMMARY),
                        )
                        Button(
                            onClick = onSave,
                            enabled = state.violations.isEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag(EditorTags.SAVE),
                        ) {
                            Text(stringResource(R.string.action_save))
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (!draft.isNew && frictionGate != null) {
                UnlockWindowIndicator(
                    gate = frictionGate,
                    planId = draft.id,
                    modifier = Modifier.testTag(EditorTags.UNLOCK_INDICATOR),
                )
            }

            // 1. Name (UI-20, PLAN-02)
            OutlinedTextField(
                value = draft.name,
                onValueChange = onNameChange,
                label = { Text(stringResource(R.string.editor_field_name_label)) },
                placeholder = { Text(stringResource(R.string.editor_field_name_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag(EditorTags.NAME_INPUT),
            )

            // 2. Apps (UI-20, PLAN-01, PLAN-14)
            EditorSectionCard {
                SectionLabel(stringResource(R.string.editor_field_apps_label))
                if (selectedAppInfos.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        selectedAppInfos.forEach { app ->
                            val label = if (app.isInstalled) {
                                app.label
                            } else {
                                stringResource(R.string.editor_app_uninstalled, app.label)
                            }
                            val removeCd = stringResource(R.string.editor_remove_app_cd, app.label)
                            InputChip(
                                selected = app.isInstalled,
                                onClick = { onRemoveApp(app.packageName) },
                                leadingIcon = {
                                    AppIcon(app = app, modifier = Modifier.size(18.dp))
                                },
                                label = {
                                    Text(
                                        text = label,
                                        color = if (app.isInstalled) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                        },
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_close),
                                        contentDescription = removeCd,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag(EditorTags.appChip(app.packageName.value)),
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = onOpenAppPicker,
                    modifier = Modifier.heightIn(min = 48.dp).testTag(EditorTags.APPS_BUTTON),
                ) {
                    Text(
                        stringResource(
                            if (selectedAppInfos.isEmpty()) {
                                R.string.editor_select_apps
                            } else {
                                R.string.editor_change_apps
                            },
                        ),
                    )
                }
                if (PlanViolation.NO_APPS in state.violations) {
                    Text(
                        text = stringResource(R.string.validation_no_apps),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag(EditorTags.APPS_ERROR),
                    )
                }
            }

            // 3. Fenstermodus, 4. Fensterlänge, 5. Kontingent (UI-20 bis UI-22)
            EditorSectionCard {
                // 3. Fenstermodus (UI-20, UI-21)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(stringResource(R.string.editor_field_window_mode_label))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = draft.windowMode == WindowMode.FIXED,
                            onClick = { onWindowModeChange(WindowMode.FIXED) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            modifier = Modifier.heightIn(min = 48.dp).testTag(EditorTags.MODE_FIXED),
                        ) {
                            Text(stringResource(R.string.editor_window_mode_fixed))
                        }
                        SegmentedButton(
                            selected = draft.windowMode == WindowMode.SLIDING,
                            onClick = { onWindowModeChange(WindowMode.SLIDING) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            modifier = Modifier.heightIn(min = 48.dp).testTag(EditorTags.MODE_SLIDING),
                        ) {
                            Text(stringResource(R.string.editor_window_mode_sliding))
                        }
                    }
                    Text(
                        text = stringResource(
                            if (draft.windowMode == WindowMode.FIXED) {
                                R.string.editor_window_mode_fixed_hint
                            } else {
                                R.string.editor_window_mode_sliding_hint
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag(EditorTags.MODE_HINT),
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // 4. Fensterlänge (UI-20, PLAN-21)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(stringResource(R.string.editor_field_window_length_label))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PlanValidator.ALLOWED_WINDOW_LENGTHS_SECONDS.forEach { seconds ->
                            val label = PlanFormatting.formatWindowLengthShort(resources, seconds)
                            FilterChip(
                                selected = draft.windowLengthSeconds == seconds,
                                onClick = { onWindowLengthChange(seconds) },
                                label = { Text(label) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag(EditorTags.windowLength(seconds)),
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // 5. Kontingent (UI-20, UI-22, PLAN-23, PLAN-24)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val maxMinutes = (draft.windowLengthSeconds / 60).coerceAtLeast(1)
                    val quotaMinutes = (draft.quotaSeconds / 60).coerceIn(0, maxMinutes)
                    val quotaLabel = if (quotaMinutes == 0) {
                        stringResource(R.string.editor_quota_blocked)
                    } else {
                        stringResource(R.string.editor_quota_minutes, quotaMinutes)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionLabel(stringResource(R.string.editor_field_quota_label))
                        Text(
                            text = quotaLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (quotaMinutes == 0) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.testTag(EditorTags.QUOTA_VALUE),
                        )
                    }
                    val sliderCd = stringResource(R.string.editor_quota_slider_cd)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag(EditorTags.QUOTA_SLIDER_CONTAINER),
                        contentAlignment = Alignment.Center,
                    ) {
                        Slider(
                            value = quotaMinutes.toFloat(),
                            onValueChange = { onQuotaMinutesChange(it.roundToInt()) },
                            valueRange = 0f..maxMinutes.toFloat(),
                            // Bei Fenstern > 60 min keine hundertfachen Teilstriche zeichnen; Schrittweite bleibt 1 min per roundToInt().
                            steps = if (maxMinutes <= 60) (maxMinutes - 1).coerceAtLeast(0) else 0,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = sliderCd }
                                .testTag(EditorTags.QUOTA_SLIDER),
                        )
                    }
                }
            }

            // 6. Geltungszeiten (UI-20, UI-25, UI-26, PLAN-34)
            EditorSectionCard {
                SectionLabel(stringResource(R.string.editor_field_periods_label))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ActivePeriodPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = draft.selectedPreset == preset,
                            onClick = { onPresetSelected(preset) },
                            label = { Text(presetLabel(preset)) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(EditorTags.preset(preset)),
                        )
                    }
                }

                // Erst „Benutzerdefiniert“ klappt Wochentagsschalter und Uhrzeitfelder auf (UI-25).
                if (draft.customExpanded) {
                    Column(
                        modifier = Modifier.fillMaxWidth().testTag(EditorTags.CUSTOM_SECTION),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        draft.activePeriods.forEachIndexed { index, period ->
                            CustomPeriodCard(
                                index = index,
                                period = period,
                                onRemove = { onRemovePeriod(index) },
                                onToggleDay = { day -> onTogglePeriodDay(index, day) },
                                onUpdateTimes = { start, end -> onUpdatePeriodTimes(index, start, end) },
                            )
                        }
                        OutlinedButton(
                            onClick = onAddCustomPeriod,
                            modifier = Modifier.heightIn(min = 48.dp).testTag(EditorTags.ADD_PERIOD),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_add),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.editor_period_add))
                        }
                    }
                }
            }

            val otherViolations = state.violations.filter { it != PlanViolation.NO_APPS }
            if (otherViolations.isNotEmpty()) {
                Column(
                    modifier = Modifier.testTag(EditorTags.VALIDATION_MESSAGES),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    otherViolations.forEach { violation ->
                        Text(
                            text = PlanFormatting.formatViolation(resources, violation),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun EditorSectionCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomPeriodCard(
    index: Int,
    period: ActivePeriod,
    onRemove: () -> Unit,
    onToggleDay: (DayOfWeek) -> Unit,
    onUpdateTimes: (Int, Int) -> Unit,
) {
    val resources = LocalContext.current.resources
    val formatted = PlanFormatting.formatActivePeriod(resources, period)

    // Lokaler Textzustand für flüssige Eingabe von "HH:MM".
    var startText by remember(index, period.startMinuteOfDay) {
        mutableStateOf(PlanFormatting.formatMinuteOfDay(period.startMinuteOfDay))
    }
    var endText by remember(index, period.endMinuteOfDay) {
        mutableStateOf(PlanFormatting.formatMinuteOfDay(period.endMinuteOfDay))
    }
    val startValid = PlanFormatting.parseMinuteOfDay(startText) != null
    val endValid = PlanFormatting.parseMinuteOfDay(endText) != null

    OutlinedCard(
        modifier = Modifier.fillMaxWidth().testTag(EditorTags.periodRow(index)),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatted,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(48.dp).testTag(EditorTags.periodRemove(index)),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = stringResource(R.string.editor_period_remove_cd, formatted),
                    )
                }
            }

            Text(
                text = stringResource(R.string.editor_period_days_label),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DayOfWeek.entries.forEach { day ->
                    FilterChip(
                        selected = day in period.days,
                        onClick = { onToggleDay(day) },
                        label = { Text(PlanFormatting.formatDayShort(resources, day)) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(EditorTags.periodDay(index, day)),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = startText,
                    onValueChange = { input ->
                        startText = input
                        val parsedStart = PlanFormatting.parseMinuteOfDay(input)
                        val parsedEnd = PlanFormatting.parseMinuteOfDay(endText) ?: period.endMinuteOfDay
                        if (parsedStart != null) onUpdateTimes(parsedStart, parsedEnd)
                    },
                    label = { Text(stringResource(R.string.editor_period_start_label)) },
                    isError = !startValid,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag(EditorTags.periodStart(index)),
                )
                OutlinedTextField(
                    value = endText,
                    onValueChange = { input ->
                        endText = input
                        val parsedStart = PlanFormatting.parseMinuteOfDay(startText) ?: period.startMinuteOfDay
                        val parsedEnd = PlanFormatting.parseMinuteOfDay(input)
                        if (parsedEnd != null) onUpdateTimes(parsedStart, parsedEnd)
                    },
                    label = { Text(stringResource(R.string.editor_period_end_label)) },
                    isError = !endValid,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag(EditorTags.periodEnd(index)),
                )
            }

            if (!startValid || !endValid) {
                Text(
                    text = stringResource(R.string.editor_period_time_invalid),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            } else if (period.startMinuteOfDay > period.endMinuteOfDay) {
                Text(
                    text = stringResource(R.string.editor_period_overnight_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun presetLabel(preset: ActivePeriodPreset): String = stringResource(
    when (preset) {
        ActivePeriodPreset.ALWAYS -> R.string.editor_preset_always
        ActivePeriodPreset.DAILY_7_20 -> R.string.editor_preset_daily_7_20
        ActivePeriodPreset.WEEKDAYS -> R.string.editor_preset_weekdays
        ActivePeriodPreset.WEEKEND -> R.string.editor_preset_weekend
        ActivePeriodPreset.NIGHTLY -> R.string.editor_preset_nightly
        ActivePeriodPreset.CUSTOM -> R.string.editor_preset_custom
    },
)
