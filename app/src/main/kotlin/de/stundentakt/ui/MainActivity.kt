package de.stundentakt.ui

import android.content.Intent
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
        setContent {
            val externalEdit by pendingExternalEdit.collectAsState()
            StundentaktAppRoot(
                clock = container.clock,
                planRepository = container.planRepository,
                gatedPlanRepository = container.gatedPlanRepository,
                usageRepository = container.usageRepository,
                settingsRepository = container.settingsRepository,
                frictionCoordinator = container.frictionCoordinator,
                frictionGate = container.frictionGate,
                externalEditRequest = externalEdit,
                onExternalEditConsumed = { pendingExternalEdit.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        EditPlanEntry.parse(intent)?.let { request ->
            pendingExternalEdit.value = request
        }
    }

    companion object {
        const val ROOT_TAG = "main_root"
    }
}
