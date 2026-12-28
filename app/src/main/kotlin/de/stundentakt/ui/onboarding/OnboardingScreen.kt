package de.stundentakt.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.stundentakt.R
import de.stundentakt.system.EnforcementStatus

object OnboardingTags {
    const val SCREEN = "onboarding_screen"
    const val STEP_INDICATOR = "onboarding_step_indicator"
    const val STEP_INTRO = "onboarding_step_intro"
    const val STEP_PERMISSIONS = "onboarding_step_permissions"
    const val STEP_SETUP = "onboarding_step_setup"
    const val INTRO_BODY = "onboarding_intro_body"
    const val INTRO_EXAMPLE_CARD = "onboarding_intro_example_card"
    const val INTRO_EXAMPLE_NOTE = "onboarding_intro_example_note"
    const val INTRO_PERMISSIONS_NOTE = "onboarding_intro_permissions_note"
    const val ACCESSIBILITY_HONEST_NOTE = "onboarding_accessibility_honest"
    const val STORAGE_TOGGLE = "onboarding_storage_toggle"
    const val STORAGE_DETAILS = "onboarding_storage_details"
    const val PERMISSIONS_INFO_TOGGLE = "onboarding_permissions_info_toggle"
    const val PERMISSIONS_INFO_DETAILS = "onboarding_permissions_info_details"
    const val SETUP_TITLE = "onboarding_setup_title"
    const val SETUP_NOTICE = "onboarding_setup_notice"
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
 * 1. Zeitlimit am Beispiel mit höchstens drei erklärenden Sätzen.
 * 2. Datenschutz auf dem Gerät, ehrlicher Hinweis zu den Bedienungshilfen und zwei unabhängige
 *    Aufklappbereiche (Speicherung und Berechtigungsübersicht).
 * 3. Geführte Einrichtung in den Android-Einstellungen mit realem Statusabgleich.
 *
 * Erklärung erscheint zwingend **vor** jeder Berechtigungsabfrage.
 */
@OptIn(ExperimentalLayoutApi::class)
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
    var storageExpanded by rememberSaveable { mutableStateOf(false) }
    var permissionsExpanded by rememberSaveable { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val headingFocusRequester = remember { FocusRequester() }
    var hasNavigatedBetweenSteps by remember { mutableStateOf(false) }

    val allReady = enforcementStatus.enforcing && enforcementStatus.overlayPermissionGranted
    val opensPlanEditorOnFinish = !hasPlans && onBackFromFirstStep == null

    fun navigateToStep(target: Int) {
        hasNavigatedBetweenSteps = true
        step = target.coerceIn(0, LAST_STEP)
    }

    LaunchedEffect(step) {
        scrollState.scrollTo(0)
        if (hasNavigatedBetweenSteps) {
            runCatching { headingFocusRequester.requestFocus() }
        }
    }

    BackHandler(enabled = step > 0 || onBackFromFirstStep != null) {
        if (step > 0) {
            navigateToStep(step - 1)
        } else {
            onBackFromFirstStep?.invoke()
        }
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag(OnboardingTags.SCREEN),
        color = MaterialTheme.colorScheme.surface,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
            val horizontalGutter = if (maxWidth < 374.dp) 18.dp else 24.dp
            val compactHeight = maxHeight < 640.dp

            Column(modifier = Modifier.fillMaxSize()) {
                // Ruhiger Kopf: Zurück-Pfeil (ab Schritt 2 oder bei Rücksprung in Einstellungen),
                // Schrittanzeige und Überspringen.
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalGutter, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.Center,
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        if (step > 0 || onBackFromFirstStep != null) {
                            IconButton(
                                onClick = {
                                    if (step > 0) navigateToStep(step - 1) else onBackFromFirstStep?.invoke()
                                },
                                modifier = Modifier
                                    .offset(x = (-12).dp)
                                    .size(48.dp)
                                    .testTag(OnboardingTags.BACK),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_arrow_back),
                                    contentDescription = stringResource(R.string.action_back),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.onboarding_step_indicator, step + 1, TOTAL_STEPS),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag(OnboardingTags.STEP_INDICATOR),
                        )
                    }

                    if (!(step == LAST_STEP && allReady)) {
                        TextButton(
                            onClick = onSkip,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(OnboardingTags.SKIP),
                        ) {
                            Text(
                                text = stringResource(R.string.onboarding_skip),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                // Drei Fortschrittssegmente (dekorativ; Fortschritt wird über „Schritt n von 3“ angesagt).
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalGutter)
                        .clearAndSetSemantics {},
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    repeat(TOTAL_STEPS) { index ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (index <= step) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                ),
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(
                            start = horizontalGutter,
                            end = horizontalGutter,
                            top = if (compactHeight) 20.dp else 28.dp,
                            bottom = 16.dp,
                        ),
                ) {
                    when (step) {
                        0 -> IntroStep(
                            headingFocusRequester = headingFocusRequester,
                            compactHeight = compactHeight,
                        )
                        1 -> PrivacyAndPermissionsStep(
                            headingFocusRequester = headingFocusRequester,
                            storageExpanded = storageExpanded,
                            permissionsExpanded = permissionsExpanded,
                            onToggleStorage = { storageExpanded = !storageExpanded },
                            onTogglePermissions = { permissionsExpanded = !permissionsExpanded },
                        )
                        else -> SetupPermissionsStep(
                            headingFocusRequester = headingFocusRequester,
                            enforcementStatus = enforcementStatus,
                            opensPlanEditorOnFinish = opensPlanEditorOnFinish,
                            onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                            onOpenOverlaySettings = onOpenOverlaySettings,
                        )
                    }
                }

                // Eine sichtbare Hauptaktion unten (56 dp).
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = horizontalGutter,
                            end = horizontalGutter,
                            top = 8.dp,
                            bottom = if (compactHeight) 8.dp else 16.dp,
                        ),
                ) {
                    val primaryTag = if (step < LAST_STEP) OnboardingTags.NEXT else OnboardingTags.FINISH
                    val primaryText = when {
                        step == 0 -> stringResource(R.string.onboarding_next)
                        step == 1 -> stringResource(R.string.onboarding_next_setup)
                        opensPlanEditorOnFinish -> stringResource(R.string.onboarding_finish_create_plan)
                        else -> stringResource(R.string.onboarding_finish)
                    }
                    val showArrow = step < LAST_STEP || opensPlanEditorOnFinish

                    Button(
                        onClick = {
                            if (step < LAST_STEP) navigateToStep(step + 1) else onComplete()
                        },
                        shape = RoundedCornerShape(28.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag(primaryTag),
                    ) {
                        Text(
                            text = primaryText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (showArrow) {
                            Spacer(Modifier.width(10.dp))
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_forward),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IntroStep(
    headingFocusRequester: FocusRequester,
    compactHeight: Boolean,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f
    val exampleBg = if (isDark) colorScheme.primaryContainer else colorScheme.inverseSurface
    val exampleInk = if (isDark) colorScheme.onPrimaryContainer else colorScheme.inverseOnSurface
    val exampleAccent = if (isDark) colorScheme.primary else colorScheme.inversePrimary
    val exampleEmptySegment = exampleInk.copy(alpha = 0.25f)

    val titleAnnotated = buildAnnotatedString {
        append(stringResource(R.string.onboarding_intro_title_line1))
        append("\n")
        withStyle(SpanStyle(color = colorScheme.primary)) {
            append(stringResource(R.string.onboarding_intro_title_line2))
        }
    }

    val amountAnnotated = buildAnnotatedString {
        withStyle(
            SpanStyle(
                fontSize = 32.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.8).sp,
            ),
        ) {
            append(stringResource(R.string.onboarding_intro_example_amount))
        }
        append(stringResource(R.string.onboarding_intro_example_unit))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(OnboardingTags.STEP_INTRO),
    ) {
        if (!compactHeight) {
            Spacer(Modifier.height(12.dp))
        }

        Text(
            text = titleAnnotated,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 36.sp,
                lineHeight = 40.sp,
                letterSpacing = (-0.8).sp,
            ),
            fontWeight = FontWeight.SemiBold,
            color = colorScheme.onSurface,
            modifier = Modifier
                .focusRequester(headingFocusRequester)
                .focusable()
                .semantics { heading() },
        )

        Spacer(Modifier.height(14.dp))

        Text(
            text = stringResource(R.string.onboarding_intro_body),
            style = MaterialTheme.typography.bodyLarge,
            color = colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(OnboardingTags.INTRO_BODY),
        )

        Spacer(Modifier.height(26.dp))

        // Statische Beispielkarte: festes Stundenlimit, 12 gleich breite 5-Minuten-Abschnitte.
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(OnboardingTags.INTRO_EXAMPLE_CARD),
            shape = RoundedCornerShape(24.dp),
            color = exampleBg,
            contentColor = exampleInk,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 22.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_schedule),
                        contentDescription = null,
                        tint = exampleAccent,
                        modifier = Modifier.size(19.dp),
                    )
                    Text(
                        text = stringResource(R.string.onboarding_intro_example_header),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = exampleAccent,
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = amountAnnotated,
                    style = MaterialTheme.typography.bodyLarge,
                    color = exampleInk,
                )

                Spacer(Modifier.height(18.dp))

                // Zwölf gleich breite 5-Minuten-Abschnitte (dekorativ, nicht einzeln für TalkBack).
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clearAndSetSemantics {},
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    repeat(EXAMPLE_SEGMENTS) { index ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (index == 0) exampleAccent else exampleEmptySegment),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_intro_example_used),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Medium,
                        color = exampleAccent,
                    )
                    Text(
                        text = stringResource(R.string.onboarding_intro_example_pause),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Medium,
                        color = exampleInk,
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        Text(
            text = stringResource(R.string.onboarding_intro_example_note),
            style = MaterialTheme.typography.bodyLarge,
            color = colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(OnboardingTags.INTRO_EXAMPLE_NOTE),
        )

        Spacer(Modifier.height(18.dp))
        HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.65f))
        Spacer(Modifier.height(18.dp))

        Text(
            text = stringResource(R.string.onboarding_intro_permissions_note),
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(OnboardingTags.INTRO_PERMISSIONS_NOTE),
        )
    }
}

@Composable
private fun PrivacyAndPermissionsStep(
    headingFocusRequester: FocusRequester,
    storageExpanded: Boolean,
    permissionsExpanded: Boolean,
    onToggleStorage: () -> Unit,
    onTogglePermissions: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val expandedState = stringResource(R.string.onboarding_state_expanded)
    val collapsedState = stringResource(R.string.onboarding_state_collapsed)
    val expandAction = stringResource(R.string.onboarding_action_expand)
    val collapseAction = stringResource(R.string.onboarding_action_collapse)

    val honestNoteAnnotated = buildAnnotatedString {
        append(stringResource(R.string.onboarding_perm_accessibility_honest_prefix))
        withStyle(
            SpanStyle(
                color = colorScheme.onSecondaryContainer,
                fontWeight = FontWeight.SemiBold,
            ),
        ) {
            append(stringResource(R.string.onboarding_perm_accessibility_honest_bold))
        }
        append(stringResource(R.string.onboarding_perm_accessibility_honest_suffix))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(OnboardingTags.STEP_PERMISSIONS),
    ) {
        Text(
            text = stringResource(R.string.onboarding_privacy_title),
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 32.sp,
                lineHeight = 36.sp,
                letterSpacing = (-0.6).sp,
            ),
            fontWeight = FontWeight.SemiBold,
            color = colorScheme.onSurface,
            modifier = Modifier
                .focusRequester(headingFocusRequester)
                .focusable()
                .semantics { heading() },
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = stringResource(R.string.onboarding_privacy_lead),
            style = MaterialTheme.typography.bodyLarge,
            color = colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(22.dp))

        // Hervorgehobene Datenschutzfläche: immer sichtbarer ehrlicher Hinweis + Aufklappbereich „Was wird gespeichert?“.
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = colorScheme.secondaryContainer,
            contentColor = colorScheme.onSecondaryContainer,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = if (storageExpanded) 16.dp else 6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.semantics(mergeDescendants = true) { heading() },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_shield),
                        contentDescription = null,
                        tint = colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(21.dp),
                    )
                    Text(
                        text = stringResource(R.string.onboarding_privacy_box_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSecondaryContainer,
                    )
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    text = honestNoteAnnotated,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSecondaryContainer.copy(alpha = 0.88f),
                    modifier = Modifier.testTag(OnboardingTags.ACCESSIBILITY_HONEST_NOTE),
                )

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = if (storageExpanded) collapseAction else expandAction,
                            onClick = onToggleStorage,
                        )
                        .semantics {
                            stateDescription = if (storageExpanded) expandedState else collapsedState
                        }
                        .padding(vertical = 8.dp)
                        .testTag(OnboardingTags.STORAGE_TOGGLE),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_storage_toggle),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        painter = painterResource(R.drawable.ic_expand_more),
                        contentDescription = null,
                        tint = colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { rotationZ = if (storageExpanded) 180f else 0f },
                    )
                }

                if (storageExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .testTag(OnboardingTags.STORAGE_DETAILS),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_storage_detail_1),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSecondaryContainer.copy(alpha = 0.88f),
                        )
                        Text(
                            text = stringResource(R.string.onboarding_storage_detail_2),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSecondaryContainer.copy(alpha = 0.88f),
                        )
                        Text(
                            text = stringResource(R.string.onboarding_storage_detail_3),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSecondaryContainer.copy(alpha = 0.88f),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // Zweiter, unabhängiger Aufklappbereich: „Informationen zu Berechtigungen“ (nur die 2 relevanten Freigaben).
        HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.65f))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .clickable(
                    role = Role.Button,
                    onClickLabel = if (permissionsExpanded) collapseAction else expandAction,
                    onClick = onTogglePermissions,
                )
                .semantics {
                    stateDescription = if (permissionsExpanded) expandedState else collapsedState
                }
                .padding(vertical = 10.dp)
                .testTag(OnboardingTags.PERMISSIONS_INFO_TOGGLE),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.onboarding_permissions_info_toggle),
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp),
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                painter = painterResource(R.drawable.ic_expand_more),
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = if (permissionsExpanded) 180f else 0f },
            )
        }

        if (permissionsExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 18.dp)
                    .testTag(OnboardingTags.PERMISSIONS_INFO_DETAILS),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                PermissionExplanationItem(
                    iconRes = R.drawable.ic_accessibility,
                    title = stringResource(R.string.status_accessibility_label),
                    description = stringResource(R.string.onboarding_perm_accessibility_without),
                )
                PermissionExplanationItem(
                    iconRes = R.drawable.ic_layers,
                    title = stringResource(R.string.status_overlay_label),
                    description = stringResource(R.string.onboarding_perm_overlay_without),
                )
            }
        }

        HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.65f))
    }
}

@Composable
private fun PermissionExplanationItem(
    @DrawableRes iconRes: Int,
    title: String,
    description: String,
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                color = colorScheme.secondaryContainer,
                contentColor = colorScheme.onSecondaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
            )
        }
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SetupPermissionsStep(
    headingFocusRequester: FocusRequester,
    enforcementStatus: EnforcementStatus,
    opensPlanEditorOnFinish: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val accessibilityActive = enforcementStatus.enforcing
    val accessibilityDisconnected = enforcementStatus.serviceEnabled && !enforcementStatus.serviceConnected
    val overlayActive = enforcementStatus.overlayPermissionGranted
    val allReady = accessibilityActive && overlayActive

    val accessibilityStatusText = when {
        accessibilityActive -> stringResource(R.string.status_active)
        accessibilityDisconnected -> stringResource(R.string.onboarding_setup_disconnected)
        else -> stringResource(R.string.onboarding_setup_pending)
    }
    val overlayStatusText = stringResource(
        if (overlayActive) R.string.status_active else R.string.onboarding_setup_pending,
    )

    val setupTitle = stringResource(
        if (allReady) R.string.onboarding_setup_title_ready else R.string.onboarding_setup_title,
    )
    val setupBody = stringResource(
        when {
            allReady && opensPlanEditorOnFinish -> R.string.onboarding_setup_body_ready_create
            allReady -> R.string.onboarding_setup_body_ready_done
            else -> R.string.onboarding_setup_body
        },
    )

    val noticeText = stringResource(
        when {
            allReady && opensPlanEditorOnFinish -> R.string.onboarding_setup_notice_ready_create
            allReady -> R.string.onboarding_setup_notice_ready_done
            !accessibilityActive && opensPlanEditorOnFinish -> R.string.onboarding_setup_notice_missing_accessibility_create
            !accessibilityActive -> R.string.onboarding_setup_notice_missing_accessibility_done
            else -> R.string.onboarding_setup_notice_missing_overlay
        },
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(OnboardingTags.STEP_SETUP),
    ) {
        Text(
            text = setupTitle,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 32.sp,
                lineHeight = 36.sp,
                letterSpacing = (-0.6).sp,
            ),
            fontWeight = FontWeight.SemiBold,
            color = colorScheme.onSurface,
            modifier = Modifier
                .focusRequester(headingFocusRequester)
                .focusable()
                .semantics { heading() }
                .testTag(OnboardingTags.SETUP_TITLE),
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = setupBody,
            style = MaterialTheme.typography.bodyLarge,
            color = colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(24.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SetupTaskCard(
                stepNumber = 1,
                title = stringResource(R.string.status_accessibility_label),
                statusText = accessibilityStatusText,
                tip = stringResource(
                    if (accessibilityDisconnected) {
                        R.string.onboarding_setup_accessibility_disconnected_tip
                    } else {
                        R.string.onboarding_setup_accessibility_tip
                    },
                ),
                actionLabel = stringResource(
                    if (accessibilityActive || accessibilityDisconnected) {
                        R.string.onboarding_check_settings
                    } else {
                        R.string.onboarding_open_settings
                    },
                ),
                isActive = accessibilityActive,
                isNext = !accessibilityActive,
                statusTag = OnboardingTags.ACCESSIBILITY_STATUS,
                actionTag = OnboardingTags.REQUEST_ACCESSIBILITY,
                onAction = onOpenAccessibilitySettings,
            )

            SetupTaskCard(
                stepNumber = 2,
                title = stringResource(R.string.status_overlay_label),
                statusText = overlayStatusText,
                tip = stringResource(R.string.onboarding_setup_overlay_tip),
                actionLabel = stringResource(
                    if (overlayActive) R.string.onboarding_check_settings else R.string.onboarding_open_settings,
                ),
                isActive = overlayActive,
                isNext = accessibilityActive && !overlayActive,
                statusTag = OnboardingTags.OVERLAY_STATUS,
                actionTag = OnboardingTags.REQUEST_OVERLAY,
                onAction = onOpenOverlaySettings,
            )
        }

        Spacer(Modifier.height(20.dp))

        if (allReady) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
                    .testTag(OnboardingTags.SETUP_NOTICE),
                shape = RoundedCornerShape(18.dp),
                color = colorScheme.secondaryContainer,
                contentColor = colorScheme.onSecondaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(20.dp),
                    )
                    Text(
                        text = noticeText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
                    .testTag(OnboardingTags.SETUP_NOTICE),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_info),
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(20.dp),
                )
                Text(
                    text = noticeText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SetupTaskCard(
    stepNumber: Int,
    title: String,
    statusText: String,
    tip: String,
    actionLabel: String,
    isActive: Boolean,
    isNext: Boolean,
    statusTag: String,
    actionTag: String,
    onAction: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val cardBg = if (isNext) colorScheme.secondaryContainer else colorScheme.surfaceContainer
    val titleColor = if (isNext) colorScheme.onSecondaryContainer else colorScheme.onSurface
    val bodyColor = if (isNext) {
        colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
    } else {
        colorScheme.onSurfaceVariant
    }
    val statusColor = when {
        isActive -> colorScheme.primary
        isNext -> colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
        else -> colorScheme.onSurfaceVariant
    }
    val badgeBg = if (isActive || isNext) colorScheme.primary else colorScheme.surface
    val badgeInk = if (isActive || isNext) colorScheme.onPrimary else colorScheme.onSurfaceVariant
    val actionColor = if (isNext) colorScheme.onSecondaryContainer else colorScheme.primary
    val actionCd = stringResource(R.string.onboarding_setting_action_cd, title, actionLabel)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = cardBg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 18.dp,
                    end = 18.dp,
                    top = 18.dp,
                    bottom = if (isActive) 8.dp else 10.dp,
                ),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Surface(
                    color = badgeBg,
                    contentColor = badgeInk,
                    shape = CircleShape,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(36.dp)
                        .clearAndSetSemantics {},
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isActive) {
                            Icon(
                                painter = painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Text(
                                text = stepNumber.toString(),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = titleColor,
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                        color = statusColor,
                        modifier = Modifier.testTag(statusTag),
                    )
                }
            }

            if (!isActive) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = tip,
                    style = MaterialTheme.typography.bodyMedium,
                    color = bodyColor,
                )
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        role = Role.Button,
                        onClick = onAction,
                    )
                    .semantics { contentDescription = actionCd }
                    .padding(vertical = 8.dp)
                    .testTag(actionTag),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = actionColor,
                    modifier = Modifier
                        .weight(1f)
                        .clearAndSetSemantics {},
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_open_in_new),
                    contentDescription = null,
                    tint = actionColor,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

private const val TOTAL_STEPS = 3
private const val LAST_STEP = TOTAL_STEPS - 1
private const val EXAMPLE_SEGMENTS = 12
