package de.stundentakt.ui.friction

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.stundentakt.R
import de.stundentakt.data.Settings
import de.stundentakt.domain.Clock
import de.stundentakt.domain.PlanId
import kotlinx.coroutines.delay

/**
 * Umschließt den Editor (Plan 08) bzw. die Einstellungen (Plan 09). Der Inhalt bleibt unter dem
 * Tor **in der Komposition** - sein Zustand, also der Planentwurf, bleibt beim Abbrechen
 * unverändert (FRI-34). Er ist währenddessen weder berührbar, noch fokussierbar, noch für
 * Bedienungshilfen sichtbar.
 */
@Composable
fun FrictionGateHost(
    coordinator: FrictionCoordinator,
    gate: FrictionGate,
    clock: Clock,
    settings: Settings,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val request by coordinator.pending.collectAsState()
    val active = request != null
    val focusManager = LocalFocusManager.current
    LaunchedEffect(active) { if (active) focusManager.clearFocus(force = true) }

    Box(modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .then(if (active) Modifier.focusProperties { canFocus = false }.clearAndSetSemantics { } else Modifier),
        ) { content() }
        request?.let { current ->
            FrictionScreen(
                request = current,
                waitSeconds = settings.frictionWaitSeconds,
                minChars = settings.minJustificationChars,
                clock = clock,
                gate = gate,
                onPassed = coordinator::onPassed,
                onCancel = coordinator::onCancelled,
            )
        }
    }
}

/** FRI-33: verbleibende Dauer des Freigabefensters im Editor; leer, wenn keines offen ist. */
@Composable
fun UnlockWindowIndicator(gate: TimedFrictionGate, planId: PlanId?, modifier: Modifier = Modifier) {
    val remaining by produceState(gate.remainingMillis(planId), gate, planId) {
        while (true) {
            value = gate.remainingMillis(planId)
            delay(1000)
        }
    }
    if (remaining > 0) {
        val seconds = ((remaining + 999) / 1000).toInt()
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = modifier.semantics(mergeDescendants = true) {},
        ) {
            Text(
                stringResource(R.string.friction_unlock_remaining, "%d:%02d".format(seconds / 60, seconds % 60)),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}
