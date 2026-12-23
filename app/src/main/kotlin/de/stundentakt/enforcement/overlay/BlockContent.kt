package de.stundentakt.enforcement.overlay

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.stundentakt.domain.Clock
import de.stundentakt.R
import kotlinx.coroutines.delay

/** Was das Overlay anzeigt: nur lesbare Werte, nichts, womit sich ein Plan ändern ließe (ENF-13). */
data class BlockContent(val planName: String, val availability: Availability)

object OverlayTags {
    const val ROOT = "overlay_root"
    const val PLAN_NAME = "overlay_plan_name"
    const val AVAILABILITY = "overlay_availability"
    const val GO_HOME = "overlay_go_home"
    const val BANNER = "overlay_banner"
}

/**
 * Eigenes Farbschema für Overlay-Fenster. `enforcement` darf nicht auf `ui` zugreifen (ARC-22),
 * deshalb gibt es hier ein eigenes, kleines Theme statt des App-Themes aus Plan 08. Es folgt
 * Hell/Dunkel des Systems und nimmt die dynamischen Systemfarben (ab Android 12, minSdk ist 31);
 * ohne sie die ruhigen Standardfarben von Material 3 (UI-50, keine Warnfarben).
 */
@Composable
internal fun OverlayTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    MaterialTheme(colorScheme = remember(dark) { colorScheme(context, dark) }, content = content)
}

private fun colorScheme(context: Context, dark: Boolean): ColorScheme = runCatching {
    if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
}.getOrElse { if (dark) darkColorScheme() else lightColorScheme() }

/**
 * Das Blockier-Overlay (ENF-12, UI-50 bis UI-52). Zustandslos: Name, Verfügbarkeitstext und ein
 * einziger Rückruf. Kein Zähler, kein Vorwurf, kein Bedienelement außer "Zum Startbildschirm".
 * Die Spalte scrollt, damit bei Schriftgröße 200 % nichts abgeschnitten wird.
 */
@Composable
fun BlockScreen(planName: String, availability: AvailabilityText, onGoHome: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxSize().testTag(OverlayTags.ROOT),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 48.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = stringResource(R.string.overlay_blocked_by),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = planName,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag(OverlayTags.PLAN_NAME),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = availabilityString(availability),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag(OverlayTags.AVAILABILITY),
            )
            Spacer(Modifier.height(40.dp))
            Button(
                onClick = onGoHome,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag(OverlayTags.GO_HOME),
            ) {
                Text(stringResource(R.string.overlay_go_home))
            }
        }
    }
}

@Composable
private fun availabilityString(text: AvailabilityText): String = when (text) {
    is AvailabilityText.Today -> stringResource(R.string.overlay_available_today, text.time)
    is AvailabilityText.Tomorrow -> stringResource(R.string.overlay_available_tomorrow, text.time)
    is AvailabilityText.OnDate -> stringResource(R.string.overlay_available_on_date, text.date, text.time)
    AvailabilityText.InLessThanMinute -> stringResource(R.string.overlay_available_in_less_than_minute)
    is AvailabilityText.InMinutes ->
        pluralStringResource(R.plurals.overlay_available_in_minutes, text.minutes, text.minutes)
    is AvailabilityText.InHours -> pluralStringResource(R.plurals.overlay_available_in_hours, text.hours, text.hours)
    is AvailabilityText.InHoursMinutes ->
        stringResource(R.string.overlay_available_in_hours_minutes, text.hours, text.minutes)
    AvailabilityText.Unknown -> stringResource(R.string.overlay_available_unknown)
}

/**
 * Wie [BlockScreen], aber mit Live-Aktualisierung der Restdauer (UI-53): bei gleitendem Fenster
 * wird einmal pro Sekunde neu gerechnet. Die Zeit kommt aus der `Clock`; `delay` taktet nur die
 * Anzeige und ist im Test mit virtueller Zeit steuerbar.
 */
@Composable
internal fun LiveBlockScreen(content: State<BlockContent?>, clock: Clock, onGoHome: () -> Unit) {
    val current = content.value ?: return
    var nowMono by remember { mutableLongStateOf(clock.monotonicMillis()) }
    if (current.availability is Availability.SlidingAt) {
        LaunchedEffect(current.availability) {
            while (true) {
                nowMono = clock.monotonicMillis()
                delay(TICK_MILLIS)
            }
        }
    }
    val text = AvailabilityText.describe(current.availability, clock.wallClockMillis(), nowMono, clock.zone())
    BlockScreen(current.planName, text, onGoHome)
}

private const val TICK_MILLIS = 1000L

/** Vorwarnung (ENF-20): ein ruhiger Streifen, kein Bedienelement. */
@Composable
fun WarningBanner(secondsLeft: Int) {
    val message = if (secondsLeft >= 60) {
        val minutes = (secondsLeft + 59) / 60
        pluralStringResource(R.plurals.overlay_warning_minutes, minutes, minutes)
    } else {
        pluralStringResource(R.plurals.overlay_warning_seconds, secondsLeft.coerceAtLeast(1), secondsLeft.coerceAtLeast(1))
    }
    Text(
        text = message,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .statusBarsPadding()
            .displayCutoutPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(OverlayTags.BANNER),
    )
}
