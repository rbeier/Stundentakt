package de.stundentakt.ui.friction

import android.content.Context
import android.os.PowerManager
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import de.stundentakt.R
import de.stundentakt.domain.Clock
import java.util.Locale
import kotlinx.coroutines.delay

object FrictionTags {
    const val DESCRIPTION = "friction_description"
    const val EXPLANATION = "friction_explanation"
    const val TIMER_STATUS = "friction_timer_status"
    const val COUNTDOWN = "friction_countdown"
    const val PROGRESS = "friction_progress"
    const val STAY_HINT = "friction_stay_hint"
    const val CONFIRM = "friction_confirm"
    const val CANCEL = "friction_cancel"
}

/**
 * Reibungstor als Vollbild (UI-40, ADR-0014) – kein Dialog, Tippen daneben schließt nichts.
 * Aufbau: Planname und Vorhaben (UI-41), kurze Erklärung zum aktuellen Zustand, abgesetzte
 * Timer-Karte mit großer `mm:ss`-Restzeit und linearem Fortschritt (UI-43, FRI-10), Hinweis zum
 * Neustart bei Unterbrechung, Bestätigungs-Schaltfläche (erst bei `00:00` aktiv) und dezentes
 * „Abbrechen“ (UI-45).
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

    val colorScheme = MaterialTheme.colorScheme
    val done = session.remainingMillis == 0L
    val seconds = session.remainingSeconds
    val isDark = colorScheme.surface.luminance() < 0.5f
    val cardBg = if (isDark) colorScheme.primaryContainer else colorScheme.inverseSurface
    val cardInk = if (isDark) colorScheme.onPrimaryContainer else colorScheme.inverseOnSurface
    val cardAccent = if (isDark) colorScheme.primary else colorScheme.inversePrimary
    val trackBg = cardInk.copy(alpha = 0.25f)

    val headingAnnotated = if (!request.planName.isNullOrBlank() && request.action != FrictionAction.GENERIC) {
        val quotedName = stringResource(R.string.friction_plan_quoted, request.planName)
        val actionVerb = stringResource(actionHeadingRes(request.action))
        buildAnnotatedString {
            append(quotedName)
            append("\n")
            withStyle(SpanStyle(color = colorScheme.primary)) {
                append(actionVerb)
            }
        }
    } else {
        buildAnnotatedString { append(request.description) }
    }

    val explanationText = stringResource(explanationRes(request.action, done))
    val confirmLabel = stringResource(confirmLabelRes(request.action))
    val timerStatusText = stringResource(
        if (done) R.string.friction_timer_status_ready else R.string.friction_timer_status_waiting,
    )
    val countdownDescription = if (done) {
        stringResource(R.string.friction_countdown_done_description)
    } else {
        stringResource(R.string.friction_countdown_description, seconds)
    }

    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val countdownFontSize = (68f * fontScale.coerceAtMost(1.22f) / fontScale).sp

    Surface(
        modifier = modifier.fillMaxSize(), // Surface fängt Berührungen ab: nichts darunter ist erreichbar (UI-40, getestet)
        color = colorScheme.surface,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
            val horizontalGutter = if (maxWidth < 374.dp) 18.dp else 24.dp
            val compactHeight = maxHeight < 640.dp

            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = horizontalGutter,
                            end = horizontalGutter,
                            top = if (compactHeight) 20.dp else 36.dp,
                            bottom = 16.dp,
                        ),
                ) {
                    Text(
                        text = headingAnnotated,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 34.sp,
                            lineHeight = 38.sp,
                            letterSpacing = (-0.7).sp,
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { heading() }
                            .testTag(FrictionTags.DESCRIPTION),
                    )

                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = explanationText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(FrictionTags.EXPLANATION),
                    )

                    Spacer(Modifier.height(if (compactHeight) 20.dp else 28.dp))

                    // UI-43: abgesetzte Timer-Karte mit großer Restzeit mm:ss und linearem Fortschritt.
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp),
                        color = cardBg,
                        contentColor = cardInk,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = if (compactHeight) 22.dp else 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .semantics(mergeDescendants = true) {
                                        liveRegion = LiveRegionMode.Polite
                                    }
                                    .testTag(FrictionTags.TIMER_STATUS),
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (done) R.drawable.ic_check_circle else R.drawable.ic_timer,
                                    ),
                                    contentDescription = null,
                                    tint = cardAccent,
                                    modifier = Modifier.size(19.dp),
                                )
                                Text(
                                    text = timerStatusText,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = cardAccent,
                                )
                            }

                            Spacer(Modifier.height(14.dp))

                            Text(
                                text = formatCountdown(seconds),
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = countdownFontSize,
                                    lineHeight = countdownFontSize * 1.12f,
                                    letterSpacing = (-1.5).sp,
                                    fontFeatureSettings = "tnum",
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = cardInk,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(FrictionTags.COUNTDOWN)
                                    .semantics { contentDescription = countdownDescription },
                            )

                            Spacer(Modifier.height(22.dp))

                            LinearProgressIndicator(
                                progress = { session.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .testTag(FrictionTags.PROGRESS),
                                color = cardAccent,
                                trackColor = trackBg,
                                strokeCap = StrokeCap.Round,
                                gapSize = 0.dp,
                                drawStopIndicator = {},
                            )
                        }
                    }

                    Spacer(Modifier.height(if (compactHeight) 18.dp else 24.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .semantics(mergeDescendants = true) {}
                            .testTag(FrictionTags.STAY_HINT),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.friction_stay_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.friction_stay_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Unten verankert: Bestätigen (erst ab 00:00 aktiv) + dezentes Abbrechen (UI-45).
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = horizontalGutter,
                            end = horizontalGutter,
                            top = 8.dp,
                            bottom = if (compactHeight) 8.dp else 16.dp,
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Button(
                        onClick = {
                            if (session.waitCompleted()) {
                                gate.grant(request.planId)
                                onPassed()
                            }
                        },
                        enabled = done,
                        shape = RoundedCornerShape(28.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary,
                            disabledContainerColor = colorScheme.surfaceContainerHighest,
                            disabledContentColor = colorScheme.onSurfaceVariant,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag(FrictionTags.CONFIRM),
                    ) {
                        if (!done) {
                            Icon(
                                painter = painterResource(R.drawable.ic_lock),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = confirmLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(FrictionTags.CANCEL),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = colorScheme.onSurfaceVariant,
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.friction_cancel),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

internal fun formatCountdown(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d", safe / 60, safe % 60)
}

@StringRes
private fun actionHeadingRes(action: FrictionAction): Int = when (action) {
    FrictionAction.PAUSE -> R.string.friction_action_pause
    FrictionAction.RESUME -> R.string.friction_action_resume
    FrictionAction.SAVE -> R.string.friction_action_save
    FrictionAction.DELETE -> R.string.friction_action_delete
    FrictionAction.EDIT_OPEN -> R.string.friction_action_edit_open
    FrictionAction.GENERIC -> R.string.friction_action_save
}

@StringRes
private fun explanationRes(action: FrictionAction, done: Boolean): Int = when (action) {
    FrictionAction.PAUSE -> if (done) R.string.friction_explanation_ready_pause else R.string.friction_explanation_waiting_pause
    FrictionAction.RESUME -> if (done) R.string.friction_explanation_ready_resume else R.string.friction_explanation_waiting_resume
    FrictionAction.SAVE -> if (done) R.string.friction_explanation_ready_save else R.string.friction_explanation_waiting_save
    FrictionAction.DELETE -> if (done) R.string.friction_explanation_ready_delete else R.string.friction_explanation_waiting_delete
    FrictionAction.EDIT_OPEN -> if (done) R.string.friction_explanation_ready_edit_open else R.string.friction_explanation_waiting_edit_open
    FrictionAction.GENERIC -> if (done) R.string.friction_explanation_ready_generic else R.string.friction_explanation_waiting_generic
}

@StringRes
private fun confirmLabelRes(action: FrictionAction): Int = when (action) {
    FrictionAction.PAUSE -> R.string.friction_confirm_pause
    FrictionAction.RESUME -> R.string.friction_confirm_resume
    FrictionAction.SAVE -> R.string.friction_confirm_save
    FrictionAction.DELETE -> R.string.friction_confirm_delete
    FrictionAction.EDIT_OPEN -> R.string.friction_confirm_edit_open
    FrictionAction.GENERIC -> R.string.friction_confirm
}

private const val TICK_MILLIS = 250L
