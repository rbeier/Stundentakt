package de.stundentakt.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.stundentakt.R
import de.stundentakt.system.EnforcementStatus

object OnboardingTags {
    const val SCREEN = "onboarding_screen"
    const val STEP_INDICATOR = "onboarding_step_indicator"
    const val STEP_INTRO = "onboarding_step_intro"
    const val STEP_PERMISSIONS = "onboarding_step_permissions"
    const val STEP_SETUP = "onboarding_step_setup"
    const val INTRO_BODY = "onboarding_intro_body"
    const val ACCESSIBILITY_HONEST_NOTE = "onboarding_accessibility_honest"
    const val NEXT = "onboarding_next"
    const val BACK = "onboarding_back"
    const val SKIP = "onboarding_skip"
    const val FINISH = "onboarding_finish"
    const val REQUEST_ACCESSIBILITY = "onboarding_request_accessibility"
    const val REQUEST_OVERLAY = "onboarding_request_overlay"
    const val ACCESSIBILITY_STATUS = "onboarding_accessibility_status"
    const val OVERLAY_STATUS = "onboarding_overlay_status"
}

/**
 * Dreischrittiges Onboarding (ONB-01 bis ONB-06):
 * 1. Was Stundentakt tut und welche Berechtigungen nötig sind (höchstens 3 Sätze).
 * 2. Jede Berechtigung einzeln samt ehrlichem Absatz zur Bedienungshilfen-Berechtigung.
 * 3. Direkte Links in die Systemeinstellungen mit laufendem Statusabgleich.
 *
 * Erklärung erscheint zwingend **vor** jeder Berechtigungsabfrage.
 */
@Composable
fun OnboardingScreen(
    enforcementStatus: EnforcementStatus,
    hasPlans: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onComplete: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    initialStep: Int = 0,
    onBackFromFirstStep: (() -> Unit)? = null,
) {
    var step by rememberSaveable { mutableIntStateOf(initialStep.coerceIn(0, LAST_STEP)) }

    BackHandler(enabled = step > 0 || onBackFromFirstStep != null) {
        if (step > 0) {
            step -= 1
        } else {
            onBackFromFirstStep?.invoke()
        }
    }

    Surface(
        modifier = modifier.fillMaxSize().testTag(OnboardingTags.SCREEN),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.onboarding_step_indicator, step + 1, TOTAL_STEPS),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag(OnboardingTags.STEP_INDICATOR),
                )
                TextButton(
                    onClick = onSkip,
                    modifier = Modifier.heightIn(min = 48.dp).testTag(OnboardingTags.SKIP),
                ) {
                    Text(stringResource(R.string.onboarding_skip))
                }
            }

            LinearProgressIndicator(
                progress = { (step + 1).toFloat() / TOTAL_STEPS.toFloat() },
                modifier = Modifier.fillMaxWidth(),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (step) {
                    0 -> IntroStep()
                    1 -> ExplainPermissionsStep()
                    else -> SetupPermissionsStep(
                        enforcementStatus = enforcementStatus,
                        onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                        onOpenOverlaySettings = onOpenOverlaySettings,
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step -= 1 },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag(OnboardingTags.BACK),
                    ) {
                        Text(stringResource(R.string.action_back))
                    }
                }
                if (step < LAST_STEP) {
                    Button(
                        onClick = { step += 1 },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag(OnboardingTags.NEXT),
                    ) {
                        Text(stringResource(R.string.onboarding_next))
                    }
                } else {
                    Button(
                        onClick = onComplete,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag(OnboardingTags.FINISH),
                    ) {
                        Text(
                            stringResource(
                                if (hasPlans) R.string.onboarding_finish
                                else R.string.onboarding_finish_create_plan,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IntroStep() {
    Column(
        modifier = Modifier.fillMaxWidth().testTag(OnboardingTags.STEP_INTRO),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.onboarding_intro_title),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.onboarding_intro_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(OnboardingTags.INTRO_BODY),
        )
    }
}

@Composable
private fun ExplainPermissionsStep() {
    Column(
        modifier = Modifier.fillMaxWidth().testTag(OnboardingTags.STEP_PERMISSIONS),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.onboarding_permissions_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )

        PermissionExplanationCard(
            title = stringResource(R.string.onboarding_perm_accessibility_title),
            withoutText = stringResource(R.string.onboarding_perm_accessibility_without),
            extraNote = stringResource(R.string.onboarding_perm_accessibility_honest),
            extraNoteTag = OnboardingTags.ACCESSIBILITY_HONEST_NOTE,
        )

        PermissionExplanationCard(
            title = stringResource(R.string.onboarding_perm_overlay_title),
            withoutText = stringResource(R.string.onboarding_perm_overlay_without),
        )

        PermissionExplanationCard(
            title = stringResource(R.string.onboarding_perm_boot_title),
            withoutText = stringResource(R.string.onboarding_perm_boot_without),
        )

        PermissionExplanationCard(
            title = stringResource(R.string.onboarding_perm_notifications_title),
            withoutText = stringResource(R.string.onboarding_perm_notifications_without),
        )
    }
}

@Composable
private fun PermissionExplanationCard(
    title: String,
    withoutText: String,
    extraNote: String? = null,
    extraNoteTag: String? = null,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = withoutText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (extraNote != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(
                        text = extraNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .padding(12.dp)
                            .then(if (extraNoteTag != null) Modifier.testTag(extraNoteTag) else Modifier),
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupPermissionsStep(
    enforcementStatus: EnforcementStatus,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
) {
    val accessibilityStatusText = when {
        enforcementStatus.enforcing -> stringResource(R.string.status_active)
        enforcementStatus.serviceEnabled -> stringResource(R.string.status_connecting)
        else -> stringResource(R.string.status_missing)
    }
    val overlayStatusText = stringResource(
        if (enforcementStatus.overlayPermissionGranted) R.string.status_granted
        else R.string.status_missing,
    )

    Column(
        modifier = Modifier.fillMaxWidth().testTag(OnboardingTags.STEP_SETUP),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.onboarding_setup_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.onboarding_setup_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        PermissionActionCard(
            title = stringResource(R.string.status_accessibility_label),
            statusText = accessibilityStatusText,
            statusOk = enforcementStatus.enforcing,
            statusTag = OnboardingTags.ACCESSIBILITY_STATUS,
            actionLabel = stringResource(R.string.onboarding_open_settings),
            actionTag = OnboardingTags.REQUEST_ACCESSIBILITY,
            onAction = onOpenAccessibilitySettings,
        )

        PermissionActionCard(
            title = stringResource(R.string.status_overlay_label),
            statusText = overlayStatusText,
            statusOk = enforcementStatus.overlayPermissionGranted,
            statusTag = OnboardingTags.OVERLAY_STATUS,
            actionLabel = stringResource(R.string.onboarding_open_settings),
            actionTag = OnboardingTags.REQUEST_OVERLAY,
            onAction = onOpenOverlaySettings,
        )
    }
}

@Composable
private fun PermissionActionCard(
    title: String,
    statusText: String,
    statusOk: Boolean,
    statusTag: String,
    actionLabel: String,
    actionTag: String,
    onAction: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (statusOk) {
                MaterialTheme.colorScheme.surfaceContainer
            } else {
                MaterialTheme.colorScheme.errorContainer
            },
            contentColor = if (statusOk) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onErrorContainer
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag(statusTag),
                )
            }
            OutlinedButton(
                onClick = onAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(actionTag),
            ) {
                Text(actionLabel)
            }
        }
    }
}

private const val TOTAL_STEPS = 3
private const val LAST_STEP = TOTAL_STEPS - 1
