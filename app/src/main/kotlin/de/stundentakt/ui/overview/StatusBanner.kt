package de.stundentakt.ui.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.stundentakt.R
import de.stundentakt.system.EnforcementStatus

object StatusBannerTags {
    const val ACCESSIBILITY_WARNING = "banner_accessibility_warning"
    const val ACCESSIBILITY_ACTION = "banner_accessibility_action"
    const val OVERLAY_WARNING = "banner_overlay_warning"
    const val OVERLAY_ACTION = "banner_overlay_action"
    const val BATTERY_HINT = "banner_battery_hint"
    const val BATTERY_ACTION = "banner_battery_action"
    const val BATTERY_DISMISS = "banner_battery_dismiss"
    const val PERMISSION_REBIND_DIALOG = "dialog_permission_rebind"
    const val PERMISSION_REBIND_CONFIRM = "dialog_permission_rebind_confirm"
    const val PERMISSION_REBIND_DISMISS = "dialog_permission_rebind_dismiss"
}

/**
 * Warnkarten (ONB-10, ENF-06, ENF-18) und einmaliger Akku-Hinweis (ONB-12, ROB-21)
 * im Kopfbereich der Übersicht.
 */
@Composable
fun OverviewStatusHeader(
    enforcementStatus: EnforcementStatus,
    showBatteryHint: Boolean,
    manufacturerDisplayName: String,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onDismissBatteryHint: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val showAccessibilityWarning = !enforcementStatus.enforcing
    val showOverlayWarning = !enforcementStatus.overlayPermissionGranted
    val needsAccessibilityRebind = enforcementStatus.serviceEnabled && !enforcementStatus.serviceConnected

    var rebindAlertDismissed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(needsAccessibilityRebind) {
        if (!needsAccessibilityRebind) {
            rebindAlertDismissed = false
        }
    }

    if (needsAccessibilityRebind && !rebindAlertDismissed) {
        AlertDialog(
            modifier = Modifier.testTag(StatusBannerTags.PERMISSION_REBIND_DIALOG),
            onDismissRequest = { rebindAlertDismissed = true },
            icon = {
                Icon(
                    painter = painterResource(R.drawable.ic_warning),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = { Text(stringResource(R.string.alert_permission_rebind_title)) },
            text = { Text(stringResource(R.string.alert_permission_rebind_body)) },
            confirmButton = {
                Button(
                    onClick = onOpenAccessibilitySettings,
                    modifier = Modifier.testTag(StatusBannerTags.PERMISSION_REBIND_CONFIRM),
                ) {
                    Text(stringResource(R.string.warning_accessibility_action))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { rebindAlertDismissed = true },
                    modifier = Modifier.testTag(StatusBannerTags.PERMISSION_REBIND_DISMISS),
                ) {
                    Text(stringResource(R.string.alert_permission_rebind_dismiss))
                }
            },
        )
    }

    if (!showAccessibilityWarning && !showOverlayWarning && !showBatteryHint) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showAccessibilityWarning) {
            val isDisabled = !enforcementStatus.serviceEnabled
            WarningCard(
                title = stringResource(
                    if (isDisabled) R.string.warning_accessibility_disabled_title
                    else R.string.warning_accessibility_disconnected_title,
                ),
                body = stringResource(
                    if (isDisabled) R.string.warning_accessibility_disabled_body
                    else R.string.warning_accessibility_disconnected_body,
                ),
                actionLabel = stringResource(R.string.warning_accessibility_action),
                cardTag = StatusBannerTags.ACCESSIBILITY_WARNING,
                actionTag = StatusBannerTags.ACCESSIBILITY_ACTION,
                onAction = onOpenAccessibilitySettings,
            )
        }

        if (showOverlayWarning) {
            WarningCard(
                title = stringResource(R.string.warning_overlay_missing_title),
                body = stringResource(R.string.warning_overlay_missing_body),
                actionLabel = stringResource(R.string.warning_overlay_action),
                cardTag = StatusBannerTags.OVERLAY_WARNING,
                actionTag = StatusBannerTags.OVERLAY_ACTION,
                onAction = onOpenOverlaySettings,
            )
        }

        if (showBatteryHint) {
            BatteryHintCard(
                manufacturerDisplayName = manufacturerDisplayName,
                onOpenBatterySettings = onOpenBatterySettings,
                onDismiss = onDismissBatteryHint,
            )
        }
    }
}

@Composable
private fun WarningCard(
    title: String,
    body: String,
    actionLabel: String,
    cardTag: String,
    actionTag: String,
    onAction: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag(cardTag),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_warning),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier.heightIn(min = 48.dp).testTag(actionTag),
            ) {
                Text(actionLabel)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BatteryHintCard(
    manufacturerDisplayName: String,
    onOpenBatterySettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag(StatusBannerTags.BATTERY_HINT),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.battery_hint_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.battery_hint_body, manufacturerDisplayName),
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenBatterySettings,
                    modifier = Modifier.heightIn(min = 48.dp).testTag(StatusBannerTags.BATTERY_ACTION),
                ) {
                    Text(stringResource(R.string.battery_hint_open))
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp).testTag(StatusBannerTags.BATTERY_DISMISS),
                ) {
                    Text(stringResource(R.string.battery_hint_dismiss))
                }
            }
        }
    }
}
