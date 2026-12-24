package de.stundentakt.ui.friction

import android.content.Context
import android.os.PowerManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import de.stundentakt.R
import de.stundentakt.domain.Clock
import kotlinx.coroutines.delay

object FrictionTags {
    const val DESCRIPTION = "friction_description"
    const val COUNTDOWN = "friction_countdown"
    const val CONFIRM = "friction_confirm"
    const val CANCEL = "friction_cancel"
}

/**
 * Reibungstor als Vollbild (UI-40) - kein Dialog, Tippen daneben schließt nichts. Reihenfolge:
 * geplante Änderung im Klartext (UI-41), sofort laufender Countdown mit fester Wartezeit von 60 s
 * (UI-43, FRI-10), dezenter Abbrechen-Eintrag (UI-45).
 *
 * Nach bestandener Reibung ruft der Bildschirm `gate.grant(request.planId)` und dann [onPassed];
 * [onCancel] verändert nichts (FRI-34). Der Bildschirm kennt keinen Planentwurf.
 */
@Composable
fun FrictionScreen(
    request: FrictionRequest,
    clock: Clock,
    gate: FrictionGate,
    onPassed: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val session = remember(request) { FrictionSession(clock) }
    val lifecycleOwner = LocalLifecycleOwner.current

    // FRI-11/FRI-12: Vordergrund (Lebenszyklus) und Bildschirm an; jede Unterbrechung setzt zurück.
    DisposableEffect(session, lifecycleOwner) {
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        session.setScreenOn(power?.isInteractive ?: true)
        val observer = LifecycleEventObserver { _, _ ->
            session.setForeground(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        session.setForeground(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    DisposableEffect(session) {
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: Context, intent: android.content.Intent) {
                when (intent.action) {
                    android.content.Intent.ACTION_SCREEN_OFF -> session.setScreenOn(false)
                    android.content.Intent.ACTION_SCREEN_ON -> session.setScreenOn(true)
                }
            }
        }
        val filter = android.content.IntentFilter().apply {
            addAction(android.content.Intent.ACTION_SCREEN_OFF)
            addAction(android.content.Intent.ACTION_SCREEN_ON)
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        onDispose { context.unregisterReceiver(receiver) }
    }
    LaunchedEffect(session) {
        while (true) {
            session.tick()
            delay(TICK_MILLIS)
        }
    }

    // FRI-14: Bildschirm bleibt während des Countdowns an.
    val view = LocalView.current
    DisposableEffect(view) {
        val previous = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = previous }
    }

    BackHandler(onBack = onCancel)

    Surface(
        modifier = modifier.fillMaxSize(), // Surface fängt Berührungen ab: nichts darunter ist erreichbar (UI-40, getestet)
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(
                request.description,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth().testTag(FrictionTags.DESCRIPTION),
            )
            WaitWay(session) {
                if (session.waitCompleted()) {
                    gate.grant(request.planId)
                    onPassed()
                }
            }
            TextButton(
                onClick = onCancel,
                modifier = Modifier.heightIn(min = 48.dp).testTag(FrictionTags.CANCEL),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
            ) { Text(stringResource(R.string.friction_cancel)) }
        }
    }
}

private const val TICK_MILLIS = 250L

/** UI-43: großer Countdown und linearer Fortschritt, sonst nichts. */
@Composable
private fun WaitWay(session: FrictionSession, onConfirm: () -> Unit) {
    val seconds = session.remainingSeconds
    val description = stringResource(R.string.friction_countdown_description, seconds)
    Text(
        seconds.toString(),
        style = MaterialTheme.typography.displayLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(FrictionTags.COUNTDOWN)
            .semantics { contentDescription = description },
    )
    LinearProgressIndicator(
        progress = { session.progress },
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(CircleShape),
    )
    val done = session.remainingMillis == 0L
    Button(
        onClick = onConfirm,
        enabled = done,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(FrictionTags.CONFIRM),
    ) { Text(stringResource(R.string.friction_confirm)) }
}
