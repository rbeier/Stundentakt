package de.stundentakt.ui.overview

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.stundentakt.R
import de.stundentakt.domain.Plan
import de.stundentakt.domain.WindowMode
import de.stundentakt.ui.apps.AppIcon
import de.stundentakt.ui.format.PlanFormatting
import java.time.ZoneId

object OverviewTags {
    const val SCREEN = "overview_screen"
    const val LIST = "overview_list"
    const val EMPTY_STATE = "overview_empty_state"
    const val EMPTY_ACTION = "overview_empty_action"
    const val FAB_ADD = "overview_fab_add"
    const val SETTINGS_BUTTON = "overview_settings_button"
    fun planCard(id: Long) = "overview_plan_card_$id"
    fun planStatus(id: Long) = "overview_plan_status_$id"
    fun planReset(id: Long) = "overview_plan_reset_$id"
    fun planToday(id: Long) = "overview_plan_today_$id"
    fun planMenu(id: Long) = "overview_plan_menu_$id"
    fun planPauseResume(id: Long) = "overview_plan_pause_resume_$id"
    fun planDelete(id: Long) = "overview_plan_delete_$id"
    fun planNotEnforced(id: Long) = "overview_plan_not_enforced_$id"
    fun planBadgePaused(id: Long) = "overview_plan_paused_$id"
}

/**
 * Startbildschirm (UI-10 bis UI-18). Keine untere Navigationsleiste (UI-03).
 *
 * [headerContent] ist der Platz für die Berechtigungs-Warnkarte aus Plan 09 (UI-13).
 * [enforcementReady] = false markiert jeden Plan sichtbar als „Nicht durchgesetzt“ (ONB-11).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewScreen(
    state: OverviewUiState,
    zone: ZoneId,
    onAddPlan: () -> Unit,
    onEditPlan: (Plan) -> Unit,
    onToggleEnabled: (Plan) -> Unit,
    onDeletePlan: (Plan) -> Unit,
    modifier: Modifier = Modifier,
    enforcementReady: Boolean = true,
    onOpenSettings: () -> Unit = {},
    headerContent: (@Composable () -> Unit)? = null,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val layoutDirection = LocalLayoutDirection.current

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .testTag(OverviewTags.SCREEN),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.overview_title),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                actions = {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.size(48.dp).testTag(OverviewTags.SETTINGS_BUTTON),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = stringResource(R.string.action_settings),
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddPlan,
                icon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                    )
                },
                text = { Text(stringResource(R.string.overview_add_plan)) },
                modifier = Modifier.heightIn(min = 56.dp).testTag(OverviewTags.FAB_ADD),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(innerPadding)
                .testTag(OverviewTags.LIST),
            contentPadding = PaddingValues(
                start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
                end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (headerContent != null) {
                item(key = "header_slot") {
                    headerContent()
                }
            }

            if (state.loaded && state.items.isEmpty()) {
                item(key = "empty_state") {
                    EmptyStateCard(onAddPlan = onAddPlan)
                }
            } else {
                items(
                    items = state.items,
                    key = { it.plan.id.value },
                ) { item ->
                    PlanOverviewCard(
                        item = item,
                        zone = zone,
                        enforcementReady = enforcementReady,
                        onClick = { onEditPlan(item.plan) },
                        onToggleEnabled = { onToggleEnabled(item.plan) },
                        onDelete = { onDeletePlan(item.plan) },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyStateCard(onAddPlan: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp)
            .testTag(OverviewTags.EMPTY_STATE),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_schedule),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(12.dp),
                )
            }
            Text(
                text = stringResource(R.string.overview_empty_message),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = onAddPlan,
                modifier = Modifier.heightIn(min = 48.dp).testTag(OverviewTags.EMPTY_ACTION),
            ) {
                Text(stringResource(R.string.overview_empty_action))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanOverviewCard(
    item: PlanOverviewItem,
    zone: ZoneId,
    enforcementReady: Boolean,
    onClick: () -> Unit,
    onToggleEnabled: () -> Unit,
    onDelete: () -> Unit,
) {
    val resources = LocalContext.current.resources
    val plan = item.plan
    val status = item.status
    val isPaused = !plan.enabled
    val isInactiveWindow = plan.enabled && !status.applicable
    val isExhausted = plan.enabled && status.applicable && status.exhausted

    val containerColor = when {
        isExhausted -> MaterialTheme.colorScheme.errorContainer
        isPaused -> MaterialTheme.colorScheme.surfaceContainerLow
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val primaryContentColor = when {
        isExhausted -> MaterialTheme.colorScheme.onErrorContainer
        isPaused -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurface
    }
    val secondaryContentColor = when {
        isExhausted -> MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val openCardCd = stringResource(R.string.overview_plan_card_open_cd, plan.name)
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isPaused) Modifier.alpha(0.75f) else Modifier)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClickLabel = openCardCd, onClick = onClick)
            .testTag(OverviewTags.planCard(plan.id.value)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = primaryContentColor,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = plan.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryContentColor,
                    )

                    if (isPaused || !enforcementReady) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (isPaused) {
                                StatusPill(
                                    label = stringResource(R.string.overview_status_paused),
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag(OverviewTags.planBadgePaused(plan.id.value)),
                                )
                            }
                            if (!enforcementReady) {
                                StatusPill(
                                    label = stringResource(R.string.overview_status_not_enforced),
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.testTag(OverviewTags.planNotEnforced(plan.id.value)),
                                )
                            }
                        }
                    }

                    // App-Symbole (UI-10, PLAN-14)
                    val appLabelsSummary = item.apps.joinToString(", ") { it.label }
                    val appsCd = stringResource(R.string.overview_apps_summary_cd, appLabelsSummary)
                    FlowRow(
                        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = appsCd },
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        item.apps.forEach { app ->
                            AppIcon(
                                app = app,
                                modifier = Modifier.size(26.dp),
                                contentDescription = if (!app.isInstalled) {
                                    stringResource(R.string.overview_app_uninstalled_cd, app.label)
                                } else {
                                    app.label
                                },
                            )
                        }
                    }
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag(OverviewTags.planMenu(plan.id.value)),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_more_vert),
                            contentDescription = stringResource(R.string.action_more_options, plan.name),
                            tint = secondaryContentColor,
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(
                                        if (plan.enabled) R.string.action_pause else R.string.action_resume,
                                    ),
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleEnabled()
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(OverviewTags.planPauseResume(plan.id.value)),
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_delete)) },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(OverviewTags.planDelete(plan.id.value)),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                when {
                    isPaused -> {
                        Text(
                            text = stringResource(R.string.overview_status_paused),
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryContentColor,
                            modifier = Modifier.testTag(OverviewTags.planStatus(plan.id.value)),
                        )
                    }
                    isInactiveWindow -> {
                        val nextAt = item.nextApplicableAtWallMillis
                        val text = if (nextAt != null) {
                            PlanFormatting.formatApplicableFrom(resources, nextAt, zone)
                        } else {
                            stringResource(R.string.overview_status_paused)
                        }
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = secondaryContentColor,
                            modifier = Modifier.testTag(OverviewTags.planStatus(plan.id.value)),
                        )
                    }
                    isExhausted -> {
                        val statusText = if (plan.quotaSeconds == 0) {
                            stringResource(R.string.overview_status_blocked)
                        } else {
                            stringResource(R.string.overview_status_exhausted)
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag(OverviewTags.planStatus(plan.id.value)),
                        )
                        val resetText = resetLine(resources, plan, status.resetAtWallMillis, status.nextFreeInSeconds, zone, exhausted = true)
                        if (resetText != null) {
                            Text(
                                text = resetText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = secondaryContentColor,
                                modifier = Modifier.testTag(OverviewTags.planReset(plan.id.value)),
                            )
                        }
                    }
                    else -> {
                        val remainingStr = PlanFormatting.formatRemainingDuration(resources, status.remainingSeconds)
                        Text(
                            text = stringResource(R.string.overview_status_remaining, remainingStr),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryContentColor,
                            modifier = Modifier.testTag(OverviewTags.planStatus(plan.id.value)),
                        )
                        if (plan.quotaSeconds > 0) {
                            val fraction = (status.remainingSeconds.toFloat() / plan.quotaSeconds.toFloat())
                                .coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                            )
                        }
                        val resetText = resetLine(resources, plan, status.resetAtWallMillis, status.nextFreeInSeconds, zone, exhausted = false)
                        if (resetText != null) {
                            Text(
                                text = resetText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = secondaryContentColor,
                                modifier = Modifier.testTag(OverviewTags.planReset(plan.id.value)),
                            )
                        }
                    }
                }

                // UI-16: heutiger Gesamtverbrauch als kleine Zeile
                val todayStr = PlanFormatting.formatConsumedDuration(resources, item.consumedTodaySeconds)
                Text(
                    text = stringResource(R.string.overview_consumed_today, todayStr),
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryContentColor,
                    modifier = Modifier.testTag(OverviewTags.planToday(plan.id.value)),
                )
            }
        }
    }
}

private fun resetLine(
    resources: android.content.res.Resources,
    plan: Plan,
    resetAtWallMillis: Long?,
    nextFreeInSeconds: Int?,
    zone: ZoneId,
    exhausted: Boolean,
): String? = when (plan.windowMode) {
    WindowMode.FIXED -> resetAtWallMillis?.let { wall ->
        val time = PlanFormatting.formatClockTime(wall, zone)
        if (exhausted) {
            resources.getString(R.string.overview_reset_fixed_at, time)
        } else {
            resources.getString(R.string.overview_reset_fixed_next, time)
        }
    }
    WindowMode.SLIDING -> when {
        nextFreeInSeconds != null -> PlanFormatting.formatSlidingNextFree(resources, nextFreeInSeconds)
        exhausted -> null
        else -> {
            val len = PlanFormatting.formatWindowLengthShort(resources, plan.windowLengthSeconds)
            resources.getString(R.string.overview_reset_sliding_idle, len)
        }
    }
}

@Composable
private fun StatusPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        contentColor = contentColor,
        shape = CircleShape,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}
