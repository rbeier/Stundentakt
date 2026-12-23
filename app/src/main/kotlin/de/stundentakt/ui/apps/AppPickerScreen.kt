package de.stundentakt.ui.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.stundentakt.R
import de.stundentakt.domain.PackageName

object AppPickerTags {
    const val SCREEN = "picker_screen"
    const val BACK = "picker_back"
    const val INFO = "picker_info"
    const val SEARCH = "picker_search"
    const val CLEAR_SEARCH = "picker_clear_search"
    const val LIST = "picker_list"
    const val DONE = "picker_done"
    const val EMPTY = "picker_empty"
    fun row(pkg: String) = "picker_row_$pkg"
    fun otherPlansHint(pkg: String) = "picker_other_plans_$pkg"
}

/**
 * App-Auswahl (UI-30 bis UI-32, PLAN-12 bis PLAN-14, PERM-03).
 * Alphabetische Liste mit Symbol, Name, Suchfeld, Mehrfachauswahl und dezentem Hinweis
 * bei Apps, die bereits in anderen Plänen verwendet werden.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPickerScreen(
    selectableApps: List<InstalledAppInfo>,
    selectedPackages: Set<PackageName>,
    resolvedApps: Map<PackageName, InstalledAppInfo>,
    otherPlanNamesByApp: Map<PackageName, List<String>>,
    onToggleApp: (PackageName) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var showProtectedInfo by remember { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val selectablePackageSet = remember(selectableApps) {
        selectableApps.mapTo(HashSet()) { it.packageName }
    }
    val selectedUninstalled = remember(selectedPackages, selectablePackageSet, resolvedApps) {
        selectedPackages
            .filter { it !in selectablePackageSet }
            .map { pkg -> resolvedApps[pkg] ?: InstalledAppInfo(pkg, pkg.value, null, isInstalled = false) }
            .sortedBy { it.label.lowercase() }
    }
    val filteredApps = remember(selectableApps, query) {
        val needle = query.trim()
        if (needle.isEmpty()) {
            selectableApps
        } else {
            selectableApps.filter { app ->
                app.label.contains(needle, ignoreCase = true) ||
                    app.packageName.value.contains(needle, ignoreCase = true)
            }
        }
    }

    if (showProtectedInfo) {
        AlertDialog(
            onDismissRequest = { showProtectedInfo = false },
            title = { Text(stringResource(R.string.picker_protected_info_title)) },
            text = { Text(stringResource(R.string.picker_protected_info_body)) },
            confirmButton = {
                TextButton(
                    onClick = { showProtectedInfo = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.picker_protected_info_ok))
                }
            },
        )
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .testTag(AppPickerTags.SCREEN),
        topBar = {
            TopAppBar(
                title = {
                    val title = if (selectedPackages.isEmpty()) {
                        stringResource(R.string.picker_title)
                    } else {
                        stringResource(R.string.picker_title_count, selectedPackages.size)
                    }
                    Text(
                        title,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onDone,
                        modifier = Modifier.size(48.dp).testTag(AppPickerTags.BACK),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showProtectedInfo = true },
                        modifier = Modifier.size(48.dp).testTag(AppPickerTags.INFO),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_info),
                            contentDescription = stringResource(R.string.picker_protected_info_cd),
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = {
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
                    Button(
                        onClick = onDone,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .heightIn(min = 48.dp)
                            .testTag(AppPickerTags.DONE),
                    ) {
                        Text(stringResource(R.string.action_done))
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.picker_search_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { query = "" },
                            modifier = Modifier.size(48.dp).testTag(AppPickerTags.CLEAR_SEARCH),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = stringResource(R.string.action_clear_search),
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag(AppPickerTags.SEARCH),
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag(AppPickerTags.LIST),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (selectedUninstalled.isNotEmpty() && query.isBlank()) {
                    item(key = "uninstalled_header") {
                        Text(
                            text = stringResource(R.string.picker_selected_uninstalled_section),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                    items(
                        items = selectedUninstalled,
                        key = { "uninstalled_${it.packageName.value}" },
                    ) { app ->
                        AppPickerRow(
                            app = app,
                            selected = app.packageName in selectedPackages,
                            otherPlans = otherPlanNamesByApp[app.packageName].orEmpty(),
                            onToggle = { onToggleApp(app.packageName) },
                        )
                    }
                }

                if (filteredApps.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = stringResource(
                                if (query.isBlank()) R.string.picker_empty_list else R.string.picker_empty_search,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 24.dp)
                                .testTag(AppPickerTags.EMPTY),
                        )
                    }
                } else {
                    items(
                        items = filteredApps,
                        key = { it.packageName.value },
                    ) { app ->
                        AppPickerRow(
                            app = app,
                            selected = app.packageName in selectedPackages,
                            otherPlans = otherPlanNamesByApp[app.packageName].orEmpty(),
                            onToggle = { onToggleApp(app.packageName) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppPickerRow(
    app: InstalledAppInfo,
    selected: Boolean,
    otherPlans: List<String>,
    onToggle: () -> Unit,
) {
    val rowBackground = if (selected) {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
    } else {
        Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(rowBackground)
            .toggleable(
                value = selected,
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(AppPickerTags.row(app.packageName.value)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(app = app, modifier = Modifier.size(36.dp))
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val label = if (app.isInstalled) {
                app.label
            } else {
                stringResource(R.string.editor_app_uninstalled, app.label)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (app.isInstalled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                },
            )
            if (otherPlans.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.picker_used_in_other_plans, otherPlans.joinToString(", ")),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag(AppPickerTags.otherPlansHint(app.packageName.value)),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Checkbox(
            checked = selected,
            onCheckedChange = null, // von der Zeile via toggleable gesteuert (UI-06 TalkBack)
        )
    }
}
