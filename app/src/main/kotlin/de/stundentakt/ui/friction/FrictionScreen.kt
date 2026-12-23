package de.stundentakt.ui.friction

import android.content.Context
import android.os.PowerManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.platform.PlatformTextInputSession
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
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
    const val OPTION_WAIT = "friction_option_wait"
    const val OPTION_JUSTIFY = "friction_option_justify"
    const val COUNTDOWN = "friction_countdown"
    const val INPUT = "friction_justification_input"
    const val COUNTER = "friction_counter"
    const val WORD_COUNTER = "friction_word_counter"
    const val CONFIRM = "friction_confirm"
    const val CANCEL = "friction_cancel"
}

/**
 * Reibungstor als Vollbild (UI-40) - kein Dialog, Tippen daneben schließt nichts. Reihenfolge:
 * geplante Änderung im Klartext (UI-41), zwei gleich dargestellte Wege (UI-42), dezenter
 * Abbrechen-Eintrag (UI-45).
 *
 * Nach bestandener Reibung ruft der Bildschirm `gate.grant(request.planId)` und dann [onPassed];
 * [onCancel] verändert nichts (FRI-34). Der Bildschirm kennt keinen Planentwurf.
 *
 * **Datenschutz (FRI-21, PRIV-22):** Der Begründungstext lebt ausschließlich in `remember`
 * (nie `rememberSaveable`, kein SavedStateHandle, kein ViewModel, kein Log). Er überlebt weder
 * Prozessende noch Drehen des Geräts.
 */
@Composable
fun FrictionScreen(
    request: FrictionRequest,
    waitSeconds: Int,
    minChars: Int,
    clock: Clock,
    gate: FrictionGate,
    onPassed: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val session = remember(request, waitSeconds, minChars) { FrictionSession(clock, waitSeconds, minChars) }
    val lifecycleOwner = LocalLifecycleOwner.current

    // FRI-11/FRI-12: Vordergrund (Lebenszyklus) und Bildschirm an; jede Unterbrechung setzt zurück.
    DisposableEffect(session, lifecycleOwner) {
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        session.setScreenOn(power?.isInteractive ?: true)
        val observer = LifecycleEventObserver { _, _ ->
            session.setForeground(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        }
        lifecycleOwner.lifecycle.addObserver(observer)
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
    val waiting = session.path == FrictionSession.Path.WAIT
    DisposableEffect(waiting) {
        val previous = view.keepScreenOn
        if (waiting) view.keepScreenOn = true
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
            when (session.path) {
                FrictionSession.Path.CHOOSE -> ChooseWay(session)
                FrictionSession.Path.WAIT -> WaitWay(session) {
                    if (session.waitCompleted()) {
                        gate.grant(request.planId)
                        onPassed()
                    }
                }
                FrictionSession.Path.JUSTIFY -> JustifyWay(minChars) {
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

/** UI-42: gleiche Schaltfläche, gleiche Größe, gleiche Farbe - kein Weg wird hervorgehoben. */
@Composable
private fun ChooseWay(session: FrictionSession) {
    Text(stringResource(R.string.friction_choose_hint), style = MaterialTheme.typography.bodyLarge)
    WayButton(
        title = stringResource(R.string.friction_wait_title),
        body = stringResource(R.string.friction_wait_body, session.waitSeconds),
        tag = FrictionTags.OPTION_WAIT,
        onClick = session::chooseWait,
    )
    WayButton(
        title = stringResource(R.string.friction_justify_title),
        body = stringResource(R.string.friction_justify_body, session.minChars, JustificationRules.MIN_WORDS),
        tag = FrictionTags.OPTION_JUSTIFY,
        onClick = session::chooseJustify,
    )
}

@Composable
private fun WayButton(title: String, body: String, tag: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp).testTag(tag),
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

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

@OptIn(ExperimentalComposeUiApi::class, ExperimentalLayoutApi::class)
@Composable
private fun JustifyWay(minChars: Int, onConfirm: () -> Unit) {
    // Nur Speicher des Bildschirms (FRI-21): bewusst remember, nicht rememberSaveable.
    var value by remember { mutableStateOf(TextFieldValue("")) }
    val chars = JustificationRules.characterCount(value.text)
    val words = JustificationRules.wordCount(value.text)
    val sufficient = JustificationRules.isSufficient(value.text, minChars)

    CompositionLocalProvider(LocalTextToolbar provides NoMenuTextToolbar) {
        InterceptPlatformTextInput(NoSuggestionsInterceptor) {
            Box(Modifier.onPreviewKeyEvent(::isPasteShortcut)) {
                OutlinedTextField(
                    value = value,
                    onValueChange = { new -> if (PasteGuard.accepts(value.text, new.text)) value = new },
                    label = { Text(stringResource(R.string.friction_justify_label)) },
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Text,
                    ),
                    minLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag(FrictionTags.INPUT),
                )
            }
        }
    }
    // FRI-24: dezenter Zähler, keine Fehlermeldung.
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            stringResource(R.string.friction_counter, chars, minChars),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(FrictionTags.COUNTER),
        )
        Text(
            stringResource(R.string.friction_word_counter, words, JustificationRules.MIN_WORDS),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(FrictionTags.WORD_COUNTER),
        )
    }
    Button(
        onClick = {
            if (JustificationRules.isSufficient(value.text, minChars)) {
                value = TextFieldValue("")
                onConfirm()
            }
        },
        enabled = sufficient,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(FrictionTags.CONFIRM),
    ) { Text(stringResource(R.string.friction_confirm)) }
}

/** Kein Textmenü, damit es kein "Einfügen" gibt (FRI-22); das Kopieren entfällt mit. */
internal object NoMenuTextToolbar : TextToolbar {
    override val status: TextToolbarStatus = TextToolbarStatus.Hidden
    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?,
    ) = Unit

    override fun hide() = Unit
}

/** Strg/Meta+V, Strg/Meta+Umschalt+V und Umschalt+Einfg einer angeschlossenen Tastatur. */
internal fun isPasteShortcut(event: KeyEvent): Boolean =
    ((event.isCtrlPressed || event.isMetaPressed) && event.key == Key.V) ||
        (event.isShiftPressed && event.key == Key.Insert)

/** FRI-22: keine Vorschläge, keine Anpassung der Tastatur an die Eingabe. */
@OptIn(ExperimentalComposeUiApi::class)
private object NoSuggestionsInterceptor : PlatformTextInputInterceptor {
    override suspend fun interceptStartInputMethod(
        request: PlatformTextInputMethodRequest,
        nextHandler: PlatformTextInputSession,
    ): Nothing = nextHandler.startInputMethod(
        object : PlatformTextInputMethodRequest {
            override fun createInputConnection(outAttributes: EditorInfo): InputConnection =
                request.createInputConnection(outAttributes).also { outAttributes.disableSuggestions() }
        },
    )
}

internal fun EditorInfo.disableSuggestions() {
    inputType = inputType or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
    imeOptions = imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
}
