package de.stundentakt.ui.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.stundentakt.R
import de.stundentakt.domain.ActivePeriod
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
    const val WINDOW_LENGTH_ROW = "editor_window_length_row"
    const val WINDOW_LENGTH_VALUE = "editor_window_length_value"
    const val WINDOW_SHEET = "editor_window_sheet"
    const val WINDOW_SHEET_CANCEL = "editor_window_sheet_cancel"
    const val QUOTA_VALUE = "editor_quota_value"
    const val QUOTA_MINUS = "editor_quota_minus"
    const val QUOTA_PLUS = "editor_quota_plus"
    const val QUOTA_MAX = "editor_quota_max"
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
    fun periodDaysError(index: Int) = "editor_period_${index}_days_error"
    fun periodTimeError(index: Int) = "editor_period_${index}_time_error"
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
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f
    val screenBg = if (isDark) colorScheme.surface else colorScheme.surfaceContainerLow
    val cardBg = if (isDark) colorScheme.surfaceContainer else colorScheme.surfaceContainerLowest
    val railBg = if (isDark) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainer
    val dividerColor = colorScheme.outlineVariant.copy(alpha = 0.55f)

    val draft = state.draft
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showWindowSheet by remember { mutableStateOf(false) }
    var pendingWindowFocusReturn by remember { mutableStateOf(false) }
    var invalidTimePeriodIndices by remember { mutableStateOf(emptySet<Int>()) }
    val windowRowFocusRequester = remember { FocusRequester() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val selectedAppInfos = remember(draft.apps, state.resolvedApps) {
        draft.apps.map { pkg ->
            state.resolvedApps[pkg] ?: InstalledAppInfo(pkg, pkg.value, null, isInstalled = false)
        }
    }
    val summaryParts = PlanFormatting.formatPlanSummaryParts(
        resources = resources,
        appLabels = selectedAppInfos.map { it.label },
        windowMode = draft.windowMode,
        windowLengthSeconds = draft.windowLengthSeconds,
        quotaSeconds = draft.quotaSeconds,
        activePeriods = draft.activePeriods,
    )
    val summaryAnnotated = buildAnnotatedString {
        append(summaryParts.prefix)
        withStyle(
            SpanStyle(
                color = colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            ),
        ) {
            append(summaryParts.highlightedRule)
        }
        append(summaryParts.suffix)
    }

    LaunchedEffect(showWindowSheet, pendingWindowFocusReturn) {
        if (!showWindowSheet && pendingWindowFocusReturn) {
            pendingWindowFocusReturn = false
            runCatching { windowRowFocusRequester.requestFocus() }
        }
    }

    fun closeWindowSheet() {
        showWindowSheet = false
        pendingWindowFocusReturn = true
    }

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
                        color = colorScheme.error,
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

    if (showWindowSheet) {
        WindowLengthSheet(
            selectedSeconds = draft.windowLengthSeconds,
            containerColor = cardBg,
            dividerColor = dividerColor,
            onSelect = { seconds ->
                onWindowLengthChange(seconds)
                closeWindowSheet()
            },
            onDismiss = ::closeWindowSheet,
        )
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .testTag(EditorTags.SCREEN),
        containerColor = screenBg,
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
                                tint = colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = screenBg,
                    scrolledContainerColor = colorScheme.surfaceContainer,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = {
            // UI-23, PLAN-38: Zusammenfassung dauerhaft sichtbar über dem Speichern-Knopf.
            // Surface reicht bis zum unteren Bildschirmrand; Insets liegen innen (UI-04).
            val summaryMaxHeight = (LocalConfiguration.current.screenHeightDp * 0.18f)
                .dp
                .coerceIn(72.dp, 160.dp)
            Surface(
                color = cardBg,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
                ) {
                    HorizontalDivider(color = dividerColor)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = summaryMaxHeight)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            Text(
                                text = summaryAnnotated,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(EditorTags.SUMMARY),
                            )
                        }
                        Button(
                            onClick = onSave,
                            enabled = state.violations.isEmpty() && invalidTimePeriodIndices.isEmpty(),
                            shape = RoundedCornerShape(28.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag(EditorTags.SAVE),
                        ) {
                            Text(
                                text = stringResource(R.string.action_save),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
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
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
        ) {
            if (!draft.isNew && frictionGate != null) {
                UnlockWindowIndicator(
                    gate = frictionGate,
                    planId = draft.id,
                    modifier = Modifier
                        .padding(bottom = 12.dp)
                        .testTag(EditorTags.UNLOCK_INDICATOR),
                )
            }

            // 1. Name & 2. Apps (UI-20, PLAN-01, PLAN-02, PLAN-14)
            ProfileCard(
                name = draft.name,
                selectedApps = selectedAppInfos,
                showNoAppsError = PlanViolation.NO_APPS in state.violations,
                cardBg = cardBg,
                dividerColor = dividerColor,
                onNameChange = onNameChange,
                onOpenAppPicker = onOpenAppPicker,
            )

            Spacer(Modifier.height(20.dp))

            // 3. Fenstermodus, 4. Fensterlänge, 5. Kontingent (UI-20 bis UI-22)
            SectionHeading(
                iconRes = R.drawable.ic_schedule,
                text = stringResource(R.string.editor_section_time_limit),
            )
            Spacer(Modifier.height(10.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = cardBg,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                ) {
                    // 3. Fenstermodus (UI-20, UI-21)
                    WindowModeSegmentedControl(
                        selectedMode = draft.windowMode,
                        railBg = railBg,
                        onModeSelected = onWindowModeChange,
                    )

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = PlanFormatting.formatWindowModeHint(
                            resources = resources,
                            windowMode = draft.windowMode,
                            windowLengthSeconds = draft.windowLengthSeconds,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag(EditorTags.MODE_HINT),
                    )

                    Spacer(Modifier.height(6.dp))

                    // 4. Fensterlänge (UI-20, PLAN-21)
                    val windowOpenCd = stringResource(R.string.editor_window_length_open_cd)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .focusRequester(windowRowFocusRequester)
                            .focusable()
                            .clickable(
                                role = Role.Button,
                                onClickLabel = windowOpenCd,
                                onClick = { showWindowSheet = true },
                            )
                            .padding(vertical = 8.dp)
                            .testTag(EditorTags.WINDOW_LENGTH_ROW),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.editor_field_window_length_label),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = colorScheme.onSurface,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = PlanFormatting.formatWindowLengthLong(
                                        resources = resources,
                                        seconds = draft.windowLengthSeconds,
                                    ),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.primary,
                                    modifier = Modifier.testTag(EditorTags.WINDOW_LENGTH_VALUE),
                                )
                                Icon(
                                    painter = painterResource(R.drawable.ic_expand_more),
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = dividerColor,
                    )

                    // 5. Kontingent / Erlaubte Zeit (UI-20, UI-22, PLAN-23, PLAN-24)
                    val maxMinutes = (draft.windowLengthSeconds / 60).coerceAtLeast(1)
                    val quotaMinutes = (draft.quotaSeconds / 60).coerceIn(0, maxMinutes)
                    val quotaLabel = if (quotaMinutes == 0) {
                        stringResource(R.string.editor_quota_blocked)
                    } else {
                        stringResource(R.string.editor_quota_minutes, quotaMinutes)
                    }
                    val sliderCd = stringResource(R.string.editor_quota_slider_cd)
                    val sliderValueDesc = if (quotaMinutes == 0) {
                        stringResource(R.string.editor_quota_blocked)
                    } else {
                        resources.getQuantityString(R.plurals.summary_minutes, quotaMinutes, quotaMinutes)
                    }

                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.editor_field_quota_label),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = colorScheme.onSurface,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            QuotaStepButton(
                                iconRes = R.drawable.ic_remove,
                                contentDescription = stringResource(R.string.editor_quota_minus_cd),
                                enabled = quotaMinutes > 0,
                                onClick = { onQuotaMinutesChange((quotaMinutes - 1).coerceAtLeast(0)) },
                                modifier = Modifier.testTag(EditorTags.QUOTA_MINUS),
                            )
                            Text(
                                text = quotaLabel,
                                style = if (quotaMinutes == 0) {
                                    MaterialTheme.typography.titleMedium
                                } else {
                                    MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum")
                                },
                                fontWeight = FontWeight.SemiBold,
                                color = if (quotaMinutes == 0) colorScheme.error else colorScheme.primary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .widthIn(min = 84.dp)
                                    .padding(horizontal = 4.dp)
                                    .testTag(EditorTags.QUOTA_VALUE),
                            )
                            QuotaStepButton(
                                iconRes = R.drawable.ic_add,
                                contentDescription = stringResource(R.string.editor_quota_plus_cd),
                                enabled = quotaMinutes < maxMinutes,
                                onClick = { onQuotaMinutesChange((quotaMinutes + 1).coerceAtMost(maxMinutes)) },
                                modifier = Modifier.testTag(EditorTags.QUOTA_PLUS),
                            )
                        }
                    }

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
                            // Durchgehender Slider ohne Teilstriche; Schrittweite bleibt 1 min per roundToInt().
                            steps = 0,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics {
                                    contentDescription = sliderCd
                                    stateDescription = sliderValueDesc
                                }
                                .testTag(EditorTags.QUOTA_SLIDER),
                        )
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.editor_quota_blocked),
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.editor_quota_minutes, maxMinutes),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag(EditorTags.QUOTA_MAX),
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // 6. Geltungszeiten (UI-20, UI-25, UI-26, PLAN-34)
            SectionHeading(
                iconRes = R.drawable.ic_calendar,
                text = stringResource(R.string.editor_field_periods_label),
            )
            Spacer(Modifier.height(4.dp))

            val presetsGroupCd = stringResource(R.string.editor_presets_group_cd)
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = presetsGroupCd },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                ActivePeriodPreset.entries.forEach { preset ->
                    val selected = draft.selectedPreset == preset
                    FilterChip(
                        selected = selected,
                        onClick = { onPresetSelected(preset) },
                        label = {
                            Text(
                                text = presetLabel(preset),
                                fontWeight = FontWeight.Medium,
                            )
                        },
                        leadingIcon = if (selected) {
                            {
                                Icon(
                                    painter = painterResource(R.drawable.ic_check),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        } else {
                            null
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = cardBg,
                            labelColor = colorScheme.onSurface,
                            selectedContainerColor = colorScheme.secondaryContainer,
                            selectedLabelColor = colorScheme.onSecondaryContainer,
                            selectedLeadingIconColor = colorScheme.onSecondaryContainer,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = colorScheme.outlineVariant,
                            selectedBorderColor = Color.Transparent,
                        ),
                        modifier = Modifier.testTag(EditorTags.preset(preset)),
                    )
                }
            }

            // Erst „Benutzerdefiniert“ klappt Wochentagsschalter und Uhrzeitfelder auf (UI-25).
            if (draft.customExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .testTag(EditorTags.CUSTOM_SECTION),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    draft.activePeriods.forEachIndexed { index, period ->
                        CustomPeriodCard(
                            index = index,
                            period = period,
                            cardBg = cardBg,
                            onRemove = { onRemovePeriod(index) },
                            onToggleDay = { day -> onTogglePeriodDay(index, day) },
                            onUpdateTimes = { start, end -> onUpdatePeriodTimes(index, start, end) },
                            onTimeValidityChange = { valid ->
                                invalidTimePeriodIndices = if (valid) {
                                    invalidTimePeriodIndices - index
                                } else {
                                    invalidTimePeriodIndices + index
                                }
                            },
                        )
                    }
                    TextButton(
                        onClick = onAddCustomPeriod,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(EditorTags.ADD_PERIOD),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_add),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.editor_period_add),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            val otherViolations = state.violations.filter {
                it != PlanViolation.NO_APPS &&
                    !(it == PlanViolation.PERIOD_WITHOUT_DAYS && draft.customExpanded)
            }
            if (otherViolations.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier.testTag(EditorTags.VALIDATION_MESSAGES),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    otherViolations.forEach { violation ->
                        Text(
                            text = PlanFormatting.formatViolation(resources, violation),
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileCard(
    name: String,
    selectedApps: List<InstalledAppInfo>,
    showNoAppsError: Boolean,
    cardBg: Color,
    dividerColor: Color,
    onNameChange: (String) -> Unit,
    onOpenAppPicker: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    var nameFocused by remember { mutableStateOf(false) }
    val nameLabel = stringResource(R.string.editor_field_name_label)
    val namePlaceholder = selectedApps.firstOrNull()?.label ?: stringResource(R.string.editor_field_name_hint)
    val appsClickLabel = stringResource(
        if (selectedApps.isEmpty()) R.string.editor_select_apps else R.string.editor_change_apps,
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Planname
            val focusStrokeColor = colorScheme.primary
            BasicTextField(
                value = name,
                onValueChange = onNameChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    color = colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                ),
                cursorBrush = SolidColor(colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .onFocusChanged { nameFocused = it.isFocused }
                    .drawBehind {
                        if (nameFocused) {
                            val stroke = 2.dp.toPx()
                            drawLine(
                                color = focusStrokeColor,
                                start = Offset(18.dp.toPx(), size.height - stroke / 2f),
                                end = Offset(size.width - 18.dp.toPx(), size.height - stroke / 2f),
                                strokeWidth = stroke,
                            )
                        }
                    }
                    .semantics { contentDescription = nameLabel }
                    .testTag(EditorTags.NAME_INPUT),
                decorationBox = { innerTextField ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = nameLabel,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = colorScheme.onSurfaceVariant,
                            )
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (name.isEmpty()) {
                                    Text(
                                        text = namePlaceholder,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                }
                                innerTextField()
                            }
                        }
                        Icon(
                            painter = painterResource(R.drawable.ic_edit),
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            )

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 18.dp),
                color = dividerColor,
            )

            // 2. Apps
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = appsClickLabel,
                        onClick = onOpenAppPicker,
                    )
                    .padding(
                        start = 18.dp,
                        end = 18.dp,
                        top = 10.dp,
                        bottom = if (showNoAppsError && selectedApps.isEmpty()) 4.dp else 10.dp,
                    )
                    .testTag(EditorTags.APPS_BUTTON),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.editor_field_apps_label),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.onSurfaceVariant,
                    )
                    if (selectedApps.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            selectedApps.forEach { app ->
                                val label = if (app.isInstalled) {
                                    app.label
                                } else {
                                    stringResource(R.string.editor_app_uninstalled, app.label)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
                                    AppIcon(
                                        app = app,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clearAndSetSemantics {},
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = if (app.isInstalled) {
                                            colorScheme.onSurface
                                        } else {
                                            colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                        },
                                        modifier = Modifier.testTag(EditorTags.appChip(app.packageName.value)),
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.editor_select_apps),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.primary,
                        )
                    }
                }
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }

            if (showNoAppsError && selectedApps.isEmpty()) {
                Text(
                    text = stringResource(R.string.validation_no_apps),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.error,
                    modifier = Modifier
                        .padding(start = 18.dp, end = 18.dp, bottom = 10.dp)
                        .testTag(EditorTags.APPS_ERROR),
                )
            }
        }
    }
}

@Composable
private fun WindowModeSegmentedControl(
    selectedMode: WindowMode,
    railBg: Color,
    onModeSelected: (WindowMode) -> Unit,
) {
    val groupLabel = stringResource(R.string.editor_field_window_mode_label)
    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val stacked = maxWidth < 300.dp || fontScale >= 1.6f
        val railShape = RoundedCornerShape(if (stacked) 22.dp else 28.dp)
        val itemShape = RoundedCornerShape(if (stacked) 18.dp else 24.dp)

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = railShape,
            color = railBg,
        ) {
            if (stacked) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp)
                        .selectableGroup()
                        .semantics { contentDescription = groupLabel },
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    WindowModeSegment(
                        label = stringResource(R.string.editor_window_mode_fixed),
                        selected = selectedMode == WindowMode.FIXED,
                        shape = itemShape,
                        onClick = { onModeSelected(WindowMode.FIXED) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(EditorTags.MODE_FIXED),
                    )
                    WindowModeSegment(
                        label = stringResource(R.string.editor_window_mode_sliding),
                        selected = selectedMode == WindowMode.SLIDING,
                        shape = itemShape,
                        onClick = { onModeSelected(WindowMode.SLIDING) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(EditorTags.MODE_SLIDING),
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp)
                        .selectableGroup()
                        .semantics { contentDescription = groupLabel },
                ) {
                    WindowModeSegment(
                        label = stringResource(R.string.editor_window_mode_fixed),
                        selected = selectedMode == WindowMode.FIXED,
                        shape = itemShape,
                        onClick = { onModeSelected(WindowMode.FIXED) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag(EditorTags.MODE_FIXED),
                    )
                    WindowModeSegment(
                        label = stringResource(R.string.editor_window_mode_sliding),
                        selected = selectedMode == WindowMode.SLIDING,
                        shape = itemShape,
                        onClick = { onModeSelected(WindowMode.SLIDING) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag(EditorTags.MODE_SLIDING),
                    )
                }
            }
        }
    }
}

@Composable
private fun WindowModeSegment(
    label: String,
    selected: Boolean,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            ),
        shape = shape,
        color = if (selected) colorScheme.primary else Color.Transparent,
        contentColor = if (selected) colorScheme.onPrimary else colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun QuotaStepButton(
    iconRes: Int,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val alpha = if (enabled) 1f else 0.4f
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(48.dp),
    ) {
        Surface(
            modifier = Modifier.size(36.dp),
            shape = CircleShape,
            color = colorScheme.secondaryContainer.copy(alpha = alpha),
            contentColor = colorScheme.onSecondaryContainer.copy(alpha = alpha),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = contentDescription,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WindowLengthSheet(
    selectedSeconds: Int,
    containerColor: Color,
    dividerColor: Color,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val resources = LocalContext.current.resources
    val colorScheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = containerColor,
        modifier = Modifier.testTag(EditorTags.WINDOW_SHEET),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.editor_field_window_length_label),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .semantics { heading() },
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .selectableGroup(),
            ) {
                PlanValidator.ALLOWED_WINDOW_LENGTHS_SECONDS.forEachIndexed { index, seconds ->
                    val selected = seconds == selectedSeconds
                    val label = PlanFormatting.formatWindowLengthLong(resources, seconds)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                onClick = { onSelect(seconds) },
                            )
                            .padding(horizontal = 24.dp, vertical = 12.dp)
                            .testTag(EditorTags.windowLength(seconds)),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) colorScheme.primary else colorScheme.onSurface,
                        )
                        if (selected) {
                            Icon(
                                painter = painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    if (index < PlanValidator.ALLOWED_WINDOW_LENGTHS_SECONDS.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 24.dp),
                            color = dividerColor,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(EditorTags.WINDOW_SHEET_CANCEL),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomPeriodCard(
    index: Int,
    period: ActivePeriod,
    cardBg: Color,
    onRemove: () -> Unit,
    onToggleDay: (DayOfWeek) -> Unit,
    onUpdateTimes: (Int, Int) -> Unit,
    onTimeValidityChange: (Boolean) -> Unit,
) {
    val resources = LocalContext.current.resources
    val colorScheme = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale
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
    val timesValid = startValid && endValid

    LaunchedEffect(timesValid) {
        onTimeValidityChange(timesValid)
    }
    DisposableEffect(index) {
        onDispose { onTimeValidityChange(true) }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(EditorTags.periodRow(index)),
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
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
                    color = if (period.days.isEmpty() || !timesValid) colorScheme.error else colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(EditorTags.periodRemove(index)),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = stringResource(R.string.editor_period_remove_cd, formatted),
                        tint = colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = stringResource(R.string.editor_period_days_label),
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                DayOfWeek.entries.forEach { day ->
                    FilterChip(
                        selected = day in period.days,
                        onClick = { onToggleDay(day) },
                        label = { Text(PlanFormatting.formatDayShort(resources, day)) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag(EditorTags.periodDay(index, day)),
                    )
                }
            }

            if (period.days.isEmpty()) {
                Text(
                    text = stringResource(R.string.validation_period_without_days),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.error,
                    modifier = Modifier.testTag(EditorTags.periodDaysError(index)),
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackTimes = maxWidth < 280.dp || fontScale >= 1.6f
                if (stackTimes) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TimeField(
                            value = startText,
                            label = stringResource(R.string.editor_period_start_label),
                            isError = !startValid,
                            onValueChange = { input ->
                                startText = input
                                val parsedStart = PlanFormatting.parseMinuteOfDay(input)
                                val parsedEnd = PlanFormatting.parseMinuteOfDay(endText) ?: period.endMinuteOfDay
                                if (parsedStart != null) onUpdateTimes(parsedStart, parsedEnd)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(EditorTags.periodStart(index)),
                        )
                        TimeField(
                            value = endText,
                            label = stringResource(R.string.editor_period_end_label),
                            isError = !endValid,
                            onValueChange = { input ->
                                endText = input
                                val parsedStart = PlanFormatting.parseMinuteOfDay(startText) ?: period.startMinuteOfDay
                                val parsedEnd = PlanFormatting.parseMinuteOfDay(input)
                                if (parsedEnd != null) onUpdateTimes(parsedStart, parsedEnd)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(EditorTags.periodEnd(index)),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TimeField(
                            value = startText,
                            label = stringResource(R.string.editor_period_start_label),
                            isError = !startValid,
                            onValueChange = { input ->
                                startText = input
                                val parsedStart = PlanFormatting.parseMinuteOfDay(input)
                                val parsedEnd = PlanFormatting.parseMinuteOfDay(endText) ?: period.endMinuteOfDay
                                if (parsedStart != null) onUpdateTimes(parsedStart, parsedEnd)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag(EditorTags.periodStart(index)),
                        )
                        TimeField(
                            value = endText,
                            label = stringResource(R.string.editor_period_end_label),
                            isError = !endValid,
                            onValueChange = { input ->
                                endText = input
                                val parsedStart = PlanFormatting.parseMinuteOfDay(startText) ?: period.startMinuteOfDay
                                val parsedEnd = PlanFormatting.parseMinuteOfDay(input)
                                if (parsedEnd != null) onUpdateTimes(parsedStart, parsedEnd)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag(EditorTags.periodEnd(index)),
                        )
                    }
                }
            }

            if (!timesValid) {
                Text(
                    text = stringResource(R.string.editor_period_time_invalid),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.error,
                    modifier = Modifier.testTag(EditorTags.periodTimeError(index)),
                )
            } else if (period.startMinuteOfDay > period.endMinuteOfDay) {
                Text(
                    text = stringResource(R.string.editor_period_overnight_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TimeField(
    value: String,
    label: String,
    isError: Boolean,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = isError,
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
private fun SectionHeading(
    iconRes: Int,
    text: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
            .semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(21.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 19.sp,
                lineHeight = 25.sp,
            ),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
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
