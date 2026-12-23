package de.stundentakt.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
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
 * 1. Was Stundentakt tut und welche Freigaben nötig sind (höchstens 3 Sätze).
 * 2. Jede Berechtigung in Alltagssprache samt ehrlichem Hinweis zu den Bedienungshilfen.
 * 3. Geführte Einrichtung mit Direktlinks in die Systemeinstellungen und laufendem Statusabgleich.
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
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 8.dp),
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

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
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
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(
            text = stringResource(R.string.onboarding_intro_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.onboarding_intro_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(OnboardingTags.INTRO_BODY),
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                IntroHighlightRow(
                    iconRes = R.drawable.ic_schedule,
                    text = stringResource(R.string.onboarding_intro_point_limits),
                )
                IntroHighlightRow(
                    iconRes = R.drawable.ic_shield,
                    text = stringResource(R.string.onboarding_intro_point_privacy),
                )
                IntroHighlightRow(
                    iconRes = R.drawable.ic_check,
                    text = stringResource(R.string.onboarding_intro_point_quick),
                )
            }
        }
    }
}

@Composable
private fun IntroHighlightRow(
    @DrawableRes iconRes: Int,
    text: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(36.dp),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(8.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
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
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.onboarding_permissions_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(4.dp))
        GroupLabel(stringResource(R.string.onboarding_permissions_group_setup))

        PermissionExplanationCard(
            title = stringResource(R.string.onboarding_perm_accessibility_title),
            badge = stringResource(R.string.onboarding_perm_accessibility_badge),
            withoutText = stringResource(R.string.onboarding_perm_accessibility_without),
            extraNote = stringResource(R.string.onboarding_perm_accessibility_honest),
            extraNoteTag = OnboardingTags.ACCESSIBILITY_HONEST_NOTE,
            emphasized = true,
        )

        PermissionExplanationCard(
            title = stringResource(R.string.onboarding_perm_overlay_title),
            badge = stringResource(R.string.onboarding_perm_overlay_badge),
            withoutText = stringResource(R.string.onboarding_perm_overlay_without),
            emphasized = true,
        )

        Spacer(Modifier.height(4.dp))
        GroupLabel(stringResource(R.string.onboarding_permissions_group_background))

        PermissionExplanationCard(
            title = stringResource(R.string.onboarding_perm_boot_title),
            badge = stringResource(R.string.onboarding_perm_boot_badge),
            withoutText = stringResource(R.string.onboarding_perm_boot_without),
            emphasized = false,
        )

        PermissionExplanationCard(
            title = stringResource(R.string.onboarding_perm_notifications_title),
            badge = stringResource(R.string.onboarding_perm_notifications_badge),
            withoutText = stringResource(R.string.onboarding_perm_notifications_without),
            emphasized = false,
        )
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.semantics { heading() },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PermissionExplanationCard(
    title: String,
    badge: String,
    withoutText: String,
    emphasized: Boolean,
    extraNote: String? = null,
    extraNoteTag: String? = null,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (emphasized) {
                MaterialTheme.colorScheme.surfaceContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                OnboardingBadge(
                    label = badge,
                    containerColor = if (emphasized) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    contentColor = if (emphasized) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Text(
                text = withoutText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (extraNote != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_shield),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp).padding(top = 2.dp),
                        )
                        Text(
                            text = extraNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .weight(1f)
                                .then(if (extraNoteTag != null) Modifier.testTag(extraNoteTag) else Modifier),
                        )
                    }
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
        else -> stringResource(R.string.onboarding_setup_pending)
    }
    val overlayStatusText = stringResource(
        if (enforcementStatus.overlayPermissionGranted) R.string.status_granted
        else R.string.onboarding_setup_pending,
    )
    val allReady = enforcementStatus.enforcing && enforcementStatus.overlayPermissionGranted

    Column(
        modifier = Modifier.fillMaxWidth().testTag(OnboardingTags.STEP_SETUP),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.onboarding_setup_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.onboarding_setup_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        PermissionActionCard(
            stepNumber = 1,
            title = stringResource(R.string.status_accessibility_label),
            tip = stringResource(R.string.onboarding_setup_accessibility_tip),
            statusText = accessibilityStatusText,
            statusOk = enforcementStatus.enforcing,
            statusTag = OnboardingTags.ACCESSIBILITY_STATUS,
            actionTag = OnboardingTags.REQUEST_ACCESSIBILITY,
            onAction = onOpenAccessibilitySettings,
        )

        PermissionActionCard(
            stepNumber = 2,
            title = stringResource(R.string.status_overlay_label),
            tip = stringResource(R.string.onboarding_setup_overlay_tip),
            statusText = overlayStatusText,
            statusOk = enforcementStatus.overlayPermissionGranted,
            statusTag = OnboardingTags.OVERLAY_STATUS,
            actionTag = OnboardingTags.REQUEST_OVERLAY,
            onAction = onOpenOverlaySettings,
        )

        if (allReady) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.onboarding_setup_all_ready),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PermissionActionCard(
    stepNumber: Int,
    title: String,
    tip: String,
    statusText: String,
    statusOk: Boolean,
    statusTag: String,
    actionTag: String,
    onAction: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (statusOk) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.onboarding_setup_step_number, stepNumber),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                OnboardingBadge(
                    label = statusText,
                    containerColor = if (statusOk) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    contentColor = if (statusOk) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    leadingCheck = statusOk,
                    modifier = Modifier.testTag(statusTag),
                )
            }

            if (!statusOk) {
                Text(
                    text = tip,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = onAction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag(actionTag),
                ) {
                    Text(stringResource(R.string.onboarding_open_settings))
                }
            } else {
                OutlinedButton(
                    onClick = onAction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag(actionTag),
                ) {
                    Text(stringResource(R.string.onboarding_check_settings))
                }
            }
        }
    }
}

@Composable
private fun OnboardingBadge(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    leadingCheck: Boolean = false,
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        contentColor = contentColor,
        shape = CircleShape,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingCheck) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

private const val TOTAL_STEPS = 3
private const val LAST_STEP = TOTAL_STEPS - 1
