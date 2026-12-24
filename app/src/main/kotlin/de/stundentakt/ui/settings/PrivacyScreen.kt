package de.stundentakt.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.stundentakt.R

object PrivacyTags {
    const val SCREEN = "privacy_screen"
    const val LIST = "privacy_list"
    const val BACK = "privacy_back"
    fun permissionCard(permissionShortName: String) = "privacy_perm_$permissionShortName"
    fun bypassCard(key: String) = "privacy_bypass_$key"
}

/**
 * Die vier deklarierten Berechtigungen gemäß PERM-01 und `AndroidManifest.xml`.
 * Der automatisierte Test `PrivacyManifestSyncTest` gleicht diese Anzeige gegen das gemergte
 * Manifest ab, damit Text und Wirklichkeit nicht auseinanderlaufen.
 */
object PrivacyDeclarations {
    data class PermissionEntry(
        val shortName: String,
        @param:StringRes val nameRes: Int,
        @param:StringRes val titleRes: Int,
        @param:StringRes val possibleRes: Int,
        @param:StringRes val actualRes: Int,
        @param:StringRes val blockedRes: Int,
    )

    data class BypassEntry(
        val key: String,
        @param:StringRes val titleRes: Int,
        @param:StringRes val reasonRes: Int,
    )

    val permissions: List<PermissionEntry> = listOf(
        PermissionEntry(
            shortName = "BIND_ACCESSIBILITY_SERVICE",
            nameRes = R.string.privacy_perm_accessibility_name,
            titleRes = R.string.privacy_perm_accessibility_title,
            possibleRes = R.string.privacy_perm_accessibility_possible,
            actualRes = R.string.privacy_perm_accessibility_actual,
            blockedRes = R.string.privacy_perm_accessibility_blocked,
        ),
        PermissionEntry(
            shortName = "SYSTEM_ALERT_WINDOW",
            nameRes = R.string.privacy_perm_overlay_name,
            titleRes = R.string.privacy_perm_overlay_title,
            possibleRes = R.string.privacy_perm_overlay_possible,
            actualRes = R.string.privacy_perm_overlay_actual,
            blockedRes = R.string.privacy_perm_overlay_blocked,
        ),
        PermissionEntry(
            shortName = "RECEIVE_BOOT_COMPLETED",
            nameRes = R.string.privacy_perm_boot_name,
            titleRes = R.string.privacy_perm_boot_title,
            possibleRes = R.string.privacy_perm_boot_possible,
            actualRes = R.string.privacy_perm_boot_actual,
            blockedRes = R.string.privacy_perm_boot_blocked,
        ),
        PermissionEntry(
            shortName = "POST_NOTIFICATIONS",
            nameRes = R.string.privacy_perm_notifications_name,
            titleRes = R.string.privacy_perm_notifications_title,
            possibleRes = R.string.privacy_perm_notifications_possible,
            actualRes = R.string.privacy_perm_notifications_actual,
            blockedRes = R.string.privacy_perm_notifications_blocked,
        ),
    )

    val bypasses: List<BypassEntry> = listOf(
        BypassEntry("uninstall", R.string.privacy_bypass_uninstall_title, R.string.privacy_bypass_uninstall_reason),
        BypassEntry("accessibility", R.string.privacy_bypass_accessibility_title, R.string.privacy_bypass_accessibility_reason),
        BypassEntry("profiles", R.string.privacy_bypass_profiles_title, R.string.privacy_bypass_profiles_reason),
        BypassEntry("browser", R.string.privacy_bypass_browser_title, R.string.privacy_bypass_browser_reason),
        BypassEntry("clone", R.string.privacy_bypass_clone_title, R.string.privacy_bypass_clone_reason),
        BypassEntry("other_app", R.string.privacy_bypass_other_app_title, R.string.privacy_bypass_other_app_reason),
        BypassEntry("reset", R.string.privacy_bypass_reset_title, R.string.privacy_bypass_reset_reason),
    )
}

/**
 * Datenschutz- und Transparenzbildschirm (PRIV-40, PRIV-41, ROB-30).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val layoutDirection = LocalLayoutDirection.current

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .testTag(PrivacyTags.SCREEN),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.privacy_title),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(48.dp).testTag(PrivacyTags.BACK),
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
                .testTag(PrivacyTags.LIST),
            contentPadding = PaddingValues(
                start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
                end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "intro") {
                Text(
                    text = stringResource(R.string.privacy_intro),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            item(key = "cannot_section") {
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_shield),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(R.string.privacy_section_cannot),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.semantics { heading() },
                            )
                        }
                        CannotBullet(R.string.privacy_cannot_network)
                        CannotBullet(R.string.privacy_cannot_content)
                        CannotBullet(R.string.privacy_cannot_history)
                        CannotBullet(R.string.privacy_cannot_friction_tracking)
                        CannotBullet(R.string.privacy_cannot_backup)
                        CannotBullet(R.string.privacy_cannot_sensors)
                    }
                }
            }

            item(key = "permissions_heading") {
                Text(
                    text = stringResource(R.string.privacy_section_permissions),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                )
            }

            items(PrivacyDeclarations.permissions, key = { it.shortName }) { entry ->
                PermissionDetailCard(entry)
            }

            item(key = "bypasses_heading") {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.privacy_section_bypasses),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = stringResource(R.string.privacy_bypasses_intro),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            items(PrivacyDeclarations.bypasses, key = { it.key }) { entry ->
                Card(
                    modifier = Modifier.fillMaxWidth().testTag(PrivacyTags.bypassCard(entry.key)),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(entry.titleRes),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(entry.reasonRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CannotBullet(@StringRes textRes: Int) {
    Text(
        text = "• " + stringResource(textRes),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun PermissionDetailCard(entry: PrivacyDeclarations.PermissionEntry) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag(PrivacyTags.permissionCard(entry.shortName)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(entry.titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(entry.nameRes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            LabeledParagraph(R.string.privacy_perm_label_possible, entry.possibleRes)
            LabeledParagraph(R.string.privacy_perm_label_actual, entry.actualRes)
            LabeledParagraph(R.string.privacy_perm_label_blocked, entry.blockedRes)
        }
    }
}

@Composable
private fun LabeledParagraph(@StringRes labelRes: Int, @StringRes bodyRes: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = stringResource(bodyRes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
