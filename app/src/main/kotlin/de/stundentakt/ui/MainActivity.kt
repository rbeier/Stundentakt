package de.stundentakt.ui

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import de.stundentakt.StundentaktApp
import de.stundentakt.ui.friction.EditPlanEntry
import de.stundentakt.ui.friction.EditPlanRequest
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val pendingExternalEdit = MutableStateFlow<EditPlanRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            pendingExternalEdit.value = EditPlanEntry.parse(intent)
        }

        val container = (application as StundentaktApp).container
        val appVersion = readAppVersion()
        setContent {
            val externalEdit by pendingExternalEdit.collectAsState()
            StundentaktAppRoot(
                clock = container.clock,
                planRepository = container.planRepository,
                gatedPlanRepository = container.gatedPlanRepository,
                usageRepository = container.usageRepository,
                settingsRepository = container.settingsRepository,
                gatedSettingsRepository = container.gatedSettingsRepository,
                appFlagsRepository = container.appFlagsRepository,
                enforcementStatusFlow = container.statusMonitor.status,
                frictionCoordinator = container.frictionCoordinator,
                frictionGate = container.frictionGate,
                onWipeAllData = { container.wipeAllData() },
                appVersion = appVersion,
                manufacturer = Build.MANUFACTURER.orEmpty(),
                externalEditRequest = externalEdit,
                onExternalEditConsumed = { pendingExternalEdit.value = null },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        // ENF-06, ONB-04: Rückkehr aus den Systemeinstellungen sofort abbilden.
        (application as StundentaktApp).container.statusMonitor.refresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        EditPlanEntry.parse(intent)?.let { request ->
            pendingExternalEdit.value = request
        }
    }

    @Suppress("DEPRECATION")
    private fun readAppVersion(): String = runCatching {
        packageManager.getPackageInfo(packageName, 0).versionName
    }.getOrNull().takeUnless { it.isNullOrBlank() } ?: FALLBACK_VERSION

    companion object {
        const val ROOT_TAG = "main_root"
        private const val FALLBACK_VERSION = "0.1.0"
    }
}
