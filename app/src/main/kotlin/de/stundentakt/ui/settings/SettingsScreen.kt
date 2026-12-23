package de.stundentakt.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.stundentakt.R
import de.stundentakt.data.Settings
import de.stundentakt.system.EnforcementStatus
import de.stundentakt.ui.friction.TimedFrictionGate
import de.stundentakt.ui.friction.UnlockWindowIndicator
import kotlin.math.roundToInt

object SettingsTags {
    const val SCREEN = "settings_screen"
    const val LIST = "settings_list"
    const val BACK = "settings_back"
    const val WAIT_VALUE = "settings_wait_value"
    const val WAIT_DECREASE = "settings_wait_decrease"
    const val WAIT_INCREASE = "settings_wait_increase"
    const val WAIT_SLIDER = "settings_wait_slider"
    const val MIN_CHARS_VALUE = "settings_min_chars_value"
    const val MIN_CHARS_DECREASE = "settings_min_chars_decrease"
    const val MIN_CHARS_INCREASE = "settings_min_chars_increase"
    const val MIN_CHARS_SLIDER = "settings_min_chars_slider"
    const val UNLOCK_WINDOW_VALUE = "settings_unlock_window_value"
    const val UNLOCK_WINDOW_DECREASE = "settings_unlock_window_decrease"
    const val UNLOCK_WINDOW_INCREASE = "settings_unlock_window_increase"
    const val UNLOCK_WINDOW_SLIDER = "settings_unlock_window_slider"
    const val WARNINGS_ROW = "settings_warnings_row"
    const val WARNINGS_SWITCH = "settings_warnings_switch"
    const val STATUS_ACCESSIBILITY = "settings_status_accessibility"
    const val STATUS_OVERLAY = "settings_status_overlay"
    const val REPLAY_ONBOARDING = "settings_replay_onboarding"
    const val OPEN_PRIVACY = "settings_open_privacy"
    const val WIPE_ALL = "settings_wipe_all"
    const val WIPE_CONFIRM_DIALOG = "settings_wipe_confirm_dialog"
    const val WIPE_CONFIRM_BUTTON = "settings_wipe_confirm_button"
    const val WIPE_CANCEL_BUTTON = "settings_wipe_cancel_button"
    const val VERSION_VALUE = "settings_version_value"
}

/**
 * Einstellungsbildschirm (UI-60, UI-61, FRI-04, FRI-05, FRI-15, FRI-20, ONB-05, PRIV-24).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: Settings,
    enforcementStatus: EnforcementStatus,
    appVersion: String,
    onBack: () -> Unit,
    onFrictionWaitChange: (Int) -> Unit,
    onMinJustificationCharsChange: (Int) -> Unit,
    onUnlockWindowChange: (Int) -> Unit,
    onWarningsEnabledChange: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onWipeAllData: () -> Unit,
    modifier: Modifier = Modifier,
    frictionGate: TimedFrictionGate? = null,
) {
    var showWipeDialog by remember { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val layoutDirection = LocalLayoutDirection.current

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .testTag(SettingsTags.SCREEN),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.settings_title),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(48.dp).testTag(SettingsTags.BACK),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(innerPadding)
                .testTag(SettingsTags.LIST),
            contentPadding = PaddingValues(
                start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
                end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "section_friction") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeading(stringResource(R.string.settings_section_friction))
                    if (frictionGate != null) {
                        UnlockWindowIndicator(gate = frictionGate, planId = null)
                    }
                    Text(
                        text = stringResource(R.string.settings_friction_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    val waitSliderCd = stringResource(R.string.settings_wait_slider_cd)
                    NumericSettingCard(
                        title = stringResource(R.string.settings_wait_title),
                        rangeLabel = stringResource(R.string.settings_wait_range),
                        value = settings.frictionWaitSeconds,
                        minValue = SettingsViewModel.MIN_WAIT_SECONDS,
                        maxValue = SettingsViewModel.MAX_WAIT_SECONDS,
                        step = SettingsViewModel.WAIT_STEP_SECONDS,
                        formatValue = { formatWaitDuration(it) },
                        decreaseCd = stringResource(R.string.settings_wait_decrease_cd),
                        increaseCd = stringResource(R.string.settings_wait_increase_cd),
                        sliderCd = waitSliderCd,
                        valueTag = SettingsTags.WAIT_VALUE,
                        decreaseTag = SettingsTags.WAIT_DECREASE,
                        increaseTag = SettingsTags.WAIT_INCREASE,
                        sliderTag = SettingsTags.WAIT_SLIDER,
                        onCommitValue = onFrictionWaitChange,
                    )

                    val minCharsSliderCd = stringResource(R.string.settings_min_chars_slider_cd)
                    NumericSettingCard(
                        title = stringResource(R.string.settings_min_chars_title),
                        rangeLabel = stringResource(R.string.settings_min_chars_range),
                        value = settings.minJustificationChars,
                        minValue = SettingsViewModel.MIN_JUSTIFICATION_CHARS,
                        maxValue = SettingsViewModel.MAX_JUSTIFICATION_CHARS,
                        step = SettingsViewModel.JUSTIFICATION_STEP_CHARS,
                        formatValue = { stringResource(R.string.settings_min_chars_value, it) },
                        decreaseCd = stringResource(R.string.settings_min_chars_decrease_cd),
                        increaseCd = stringResource(R.string.settings_min_chars_increase_cd),
                        sliderCd = minCharsSliderCd,
                        valueTag = SettingsTags.MIN_CHARS_VALUE,
                        decreaseTag = SettingsTags.MIN_CHARS_DECREASE,
                        increaseTag = SettingsTags.MIN_CHARS_INCREASE,
                        sliderTag = SettingsTags.MIN_CHARS_SLIDER,
                        onCommitValue = onMinJustificationCharsChange,
                    )

                    val unlockSliderCd = stringResource(R.string.settings_unlock_window_slider_cd)
                    NumericSettingCard(
                        title = stringResource(R.string.settings_unlock_window_title),
                        rangeLabel = stringResource(R.string.settings_unlock_window_range),
                        value = settings.unlockWindowSeconds,
                        minValue = SettingsViewModel.MIN_UNLOCK_WINDOW_SECONDS,
                        maxValue = SettingsViewModel.MAX_UNLOCK_WINDOW_SECONDS,
                        step = SettingsViewModel.UNLOCK_WINDOW_STEP_SECONDS,
                        formatValue = { stringResource(R.string.settings_unlock_window_value, it / 60) },
                        decreaseCd = stringResource(R.string.settings_unlock_window_decrease_cd),
                        increaseCd = stringResource(R.string.settings_unlock_window_increase_cd),
                        sliderCd = unlockSliderCd,
                        valueTag = SettingsTags.UNLOCK_WINDOW_VALUE,
                        decreaseTag = SettingsTags.UNLOCK_WINDOW_DECREASE,
                        increaseTag = SettingsTags.UNLOCK_WINDOW_INCREASE,
                        sliderTag = SettingsTags.UNLOCK_WINDOW_SLIDER,
                        onCommitValue = onUnlockWindowChange,
                    )
                }
            }

            item(key = "section_general") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeading(stringResource(R.string.settings_section_general))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Switch) {
                                onWarningsEnabledChange(!settings.warningsEnabled)
                            }
                            .testTag(SettingsTags.WARNINGS_ROW),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_warnings_title),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = stringResource(R.string.settings_warnings_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = settings.warningsEnabled,
                                onCheckedChange = onWarningsEnabledChange,
                                modifier = Modifier.testTag(SettingsTags.WARNINGS_SWITCH),
                            )
                        }
                    }
                }
            }

            item(key = "section_permissions") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeading(stringResource(R.string.settings_section_permissions))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            val accessibilityStatus = when {
                                enforcementStatus.enforcing -> stringResource(R.string.status_active)
                                enforcementStatus.serviceEnabled -> stringResource(R.string.status_connecting)
                                else -> stringResource(R.string.status_missing)
                            }
                            ClickableSettingRow(
                                title = stringResource(R.string.status_accessibility_label),
                                subtitle = accessibilityStatus,
                                highlightError = !enforcementStatus.enforcing,
                                showChevron = true,
                                tag = SettingsTags.STATUS_ACCESSIBILITY,
                                onClick = onOpenAccessibilitySettings,
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            val overlayStatus = stringResource(
                                if (enforcementStatus.overlayPermissionGranted) R.string.status_granted
                                else R.string.status_missing,
                            )
                            ClickableSettingRow(
                                title = stringResource(R.string.status_overlay_label),
                                subtitle = overlayStatus,
                                highlightError = !enforcementStatus.overlayPermissionGranted,
                                showChevron = true,
                                tag = SettingsTags.STATUS_OVERLAY,
                                onClick = onOpenOverlaySettings,
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            ClickableSettingRow(
                                title = stringResource(R.string.settings_replay_onboarding),
                                subtitle = null,
                                highlightError = false,
                                showChevron = true,
                                tag = SettingsTags.REPLAY_ONBOARDING,
                                onClick = onReplayOnboarding,
                            )
                        }
                    }
                }
            }

            item(key = "section_privacy") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeading(stringResource(R.string.settings_section_privacy))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        ClickableSettingRow(
                            title = stringResource(R.string.settings_open_privacy),
                            subtitle = stringResource(R.string.settings_open_privacy_body),
                            highlightError = false,
                            showChevron = true,
                            tag = SettingsTags.OPEN_PRIVACY,
                            onClick = onOpenPrivacy,
                        )
                    }
                }
            }

            item(key = "section_data") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeading(stringResource(R.string.settings_section_data))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        ClickableSettingRow(
                            title = stringResource(R.string.settings_wipe_all_title),
                            subtitle = stringResource(R.string.settings_wipe_all_body),
                            highlightError = true,
                            showChevron = false,
                            tag = SettingsTags.WIPE_ALL,
                            onClick = { showWipeDialog = true },
                        )
                    }
                }
            }

            item(key = "section_info") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeading(stringResource(R.string.settings_section_info))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.settings_version_label),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = appVersion,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag(SettingsTags.VERSION_VALUE),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showWipeDialog) {
        AlertDialog(
            onDismissRequest = { showWipeDialog = false },
            modifier = Modifier.testTag(SettingsTags.WIPE_CONFIRM_DIALOG),
            title = { Text(stringResource(R.string.settings_wipe_confirm_title)) },
            text = { Text(stringResource(R.string.settings_wipe_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showWipeDialog = false
                        onWipeAllData()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.heightIn(min = 48.dp).testTag(SettingsTags.WIPE_CONFIRM_BUTTON),
                ) {
                    Text(stringResource(R.string.settings_wipe_confirm_action))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showWipeDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp).testTag(SettingsTags.WIPE_CANCEL_BUTTON),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun SectionHeading(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 4.dp).semantics { heading() },
    )
}

@Composable
private fun ClickableSettingRow(
    title: String,
    subtitle: String?,
    highlightError: Boolean,
    showChevron: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(tag),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (highlightError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (highlightError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (showChevron) {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun NumericSettingCard(
    title: String,
    rangeLabel: String,
    value: Int,
    minValue: Int,
    maxValue: Int,
    step: Int,
    formatValue: @Composable (Int) -> String,
    decreaseCd: String,
    increaseCd: String,
    sliderCd: String,
    valueTag: String,
    decreaseTag: String,
    increaseTag: String,
    sliderTag: String,
    onCommitValue: (Int) -> Unit,
) {
    // Vorschau nur während des Ziehens; nach Loslassen wird auf den gespeicherten Stand zurückgesetzt.
    var dragPreview by remember(value) { mutableStateOf<Int?>(null) }
    val displayValue = dragPreview ?: value
    val stepsCount = ((maxValue - minValue) / step) - 1

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = rangeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = formatValue(displayValue),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag(valueTag),
                )
            }

            Slider(
                value = displayValue.toFloat(),
                onValueChange = { raw ->
                    val snapped = minValue + (((raw - minValue) / step).roundToInt() * step)
                    dragPreview = snapped.coerceIn(minValue, maxValue)
                },
                onValueChangeFinished = {
                    val target = dragPreview
                    dragPreview = null
                    if (target != null && target != value) {
                        onCommitValue(target)
                    }
                },
                valueRange = minValue.toFloat()..maxValue.toFloat(),
                steps = stepsCount.coerceAtLeast(0),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = sliderCd }
                    .testTag(sliderTag),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = { onCommitValue((value - step).coerceAtLeast(minValue)) },
                    enabled = value > minValue,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = decreaseCd }
                        .testTag(decreaseTag),
                ) {
                    Text("−")
                }
                OutlinedButton(
                    onClick = { onCommitValue((value + step).coerceAtMost(maxValue)) },
                    enabled = value < maxValue,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = increaseCd }
                        .testTag(increaseTag),
                ) {
                    Text("+")
                }
            }
        }
    }
}

@Composable
private fun formatWaitDuration(seconds: Int): String = when {
    seconds < 60 -> stringResource(R.string.settings_wait_value_seconds, seconds)
    seconds % 60 == 0 -> stringResource(R.string.settings_wait_value_minutes, seconds / 60)
    else -> stringResource(R.string.settings_wait_value_minutes_seconds, seconds / 60, seconds % 60)
}
