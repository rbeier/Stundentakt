package de.stundentakt.enforcement.overlay

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.stundentakt.R
import de.stundentakt.domain.Clock
import kotlinx.coroutines.delay

/** Was das Overlay anzeigt: nur lesbare Werte, nichts, womit sich ein Plan ändern ließe (ENF-13). */
data class BlockContent(val planName: String, val availability: Availability)

object OverlayTags {
    const val ROOT = "overlay_root"
    const val APP_LOGO = "overlay_app_logo"
    const val APP_NAME = "overlay_app_name"
    const val PLAN_NAME = "overlay_plan_name"
    const val AVAILABILITY = "overlay_availability"
    const val AVAILABILITY_VALUE = "overlay_availability_value"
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
 * Das Blockier-Overlay (ENF-12, UI-50 bis UI-52). Die Spalte scrollt bei wenig Platz.
 */
@Composable
fun BlockScreen(planName: String, availability: AvailabilityText, onGoHome: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxSize().testTag(OverlayTags.ROOT),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HourPiece(
                        modifier = Modifier.size(36.dp).testTag(OverlayTags.APP_LOGO),
                    )
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag(OverlayTags.APP_NAME),
                    )
                }

                Spacer(Modifier.height(56.dp))
                Text(
                    text = stringResource(R.string.overlay_plan_name, planName),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag(OverlayTags.PLAN_NAME),
                )
                Spacer(Modifier.height(20.dp))

                val (intro, value) = availabilityStrings(availability)
                Column(
                    modifier = Modifier
                        .semantics(mergeDescendants = true) {}
                        .testTag(OverlayTags.AVAILABILITY),
                ) {
                    if (intro != null) {
                        Text(
                            text = intro,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = value,
                        style = if (intro == null) MaterialTheme.typography.headlineSmall
                            else MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag(OverlayTags.AVAILABILITY_VALUE),
                    )
                }

                Spacer(Modifier.height(56.dp))
                Button(
                    onClick = onGoHome,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag(OverlayTags.GO_HOME),
                ) {
                    Text(
                        text = stringResource(R.string.overlay_go_home),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun HourPiece(modifier: Modifier = Modifier) {
    val ring = remember { PathParser().parsePathString("M0,-55A55,55 0,1 0,44.5,-32.3L24.3,-17.6A30,30 0,1 1,0,-30Z").toPath() }
    val piece = remember { PathParser().parsePathString("M7,-6V-60A54,54 0,0 1,50.7,-37.7Z").toPath() }
    val ringColor = MaterialTheme.colorScheme.onSurface
    val pieceColor = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        scale(size.minDimension / 120f, pivot = Offset.Zero) {
            translate(60f, 60f) {
                drawPath(ring, ringColor)
                drawPath(piece, pieceColor)
            }
        }
    }
}

@Composable
private fun availabilityStrings(text: AvailabilityText): Pair<String?, String> = when (text) {
    is AvailabilityText.Today -> stringResource(R.string.overlay_available_today) to text.time
    is AvailabilityText.Tomorrow -> stringResource(R.string.overlay_available_tomorrow) to text.time
    is AvailabilityText.OnDate -> stringResource(R.string.overlay_available_on_date, text.date) to text.time
    AvailabilityText.InLessThanMinute ->
        stringResource(R.string.overlay_available_in) to stringResource(R.string.overlay_less_than_minute)
    is AvailabilityText.InMinutes ->
        stringResource(R.string.overlay_available_in) to
            pluralStringResource(R.plurals.overlay_minutes, text.minutes, text.minutes)
    is AvailabilityText.InHours ->
        stringResource(R.string.overlay_available_in) to
            pluralStringResource(R.plurals.overlay_hours, text.hours, text.hours)
    is AvailabilityText.InHoursMinutes ->
        stringResource(R.string.overlay_available_in) to
            stringResource(R.string.overlay_hours_minutes, text.hours, text.minutes)
    AvailabilityText.Unknown -> null to stringResource(R.string.overlay_available_unknown)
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
    val locale = LocalConfiguration.current.locales[0]
    val text = AvailabilityText.describe(current.availability, clock.wallClockMillis(), nowMono, clock.zone(), locale)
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
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_schedule),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.testTag(OverlayTags.BANNER),
            )
        }
    }
}
