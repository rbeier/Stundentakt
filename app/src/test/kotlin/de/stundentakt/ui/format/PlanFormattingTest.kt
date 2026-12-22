package de.stundentakt.ui.format

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.domain.ActivePeriod
import de.stundentakt.domain.WindowMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.DayOfWeek

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "de")
class PlanFormattingTest {
    private val resources get() = ApplicationProvider.getApplicationContext<Context>().resources

    @Test
    fun `Zusammenfassung formuliert immer, feste Stunde, gleitend, gesperrt und Mitternacht`() {
        val always = PlanFormatting.formatPlanSummary(
            resources = resources,
            appLabels = listOf("Instagram", "TikTok"),
            windowMode = WindowMode.FIXED,
            windowLengthSeconds = 3600,
            quotaSeconds = 300,
            activePeriods = emptyList(),
        )
        assertEquals("Instagram und TikTok: zusammen 5 Minuten je voller Stunde, gilt immer.", always)

        val blockedOvernight = PlanFormatting.formatPlanSummary(
            resources = resources,
            appLabels = listOf("Instagram"),
            windowMode = WindowMode.FIXED,
            windowLengthSeconds = 3600,
            quotaSeconds = 0,
            activePeriods = listOf(ActivePeriod(ActivePeriodPreset.ALL_DAYS, 22 * 60, 7 * 60)),
        )
        assertEquals("Instagram: gesperrt, Täglich 22:00–07:00 (über Mitternacht).", blockedOvernight)

        val sliding = PlanFormatting.formatPlanSummary(
            resources = resources,
            appLabels = listOf("Instagram", "TikTok", "YouTube", "Reddit"),
            windowMode = WindowMode.SLIDING,
            windowLengthSeconds = 2 * 3600,
            quotaSeconds = 60,
            activePeriods = listOf(ActivePeriod(ActivePeriodPreset.WEEKDAYS_SET, 8 * 60, 22 * 60)),
        )
        assertEquals(
            "Instagram, TikTok und 2 weitere: zusammen 1 Minute in gleitenden 2 Stunden, Mo–Fr 08:00–22:00.",
            sliding,
        )
    }

    @Test
    fun `Vorlagen werden korrekt erkannt und erzeugt`() {
        ActivePeriodPreset.entries.filter { it != ActivePeriodPreset.CUSTOM }.forEach { preset ->
            val periods = preset.toActivePeriods()
            assertEquals(preset, ActivePeriodPreset.detect(periods))
        }
        assertEquals(
            ActivePeriodPreset.CUSTOM,
            ActivePeriodPreset.detect(listOf(ActivePeriod(setOf(DayOfWeek.MONDAY), 9 * 60, 17 * 60))),
        )
    }

    @Test
    fun `Uhrzeit-Parser akzeptiert HH MM und weist ungueltige Werte ab`() {
        assertEquals(0, PlanFormatting.parseMinuteOfDay("00:00"))
        assertEquals(420, PlanFormatting.parseMinuteOfDay("7:00"))
        assertEquals(1439, PlanFormatting.parseMinuteOfDay("23:59"))
        assertEquals(null, PlanFormatting.parseMinuteOfDay("24:00"))
        assertEquals(null, PlanFormatting.parseMinuteOfDay("12:60"))
        assertEquals(null, PlanFormatting.parseMinuteOfDay("abc"))
    }

    @Test
    fun `Geltungszeitformat kennzeichnet ganztaegig und ueber Mitternacht`() {
        val fullDay = PlanFormatting.formatActivePeriod(
            resources,
            ActivePeriod(ActivePeriodPreset.WEEKDAYS_SET, 0, 0),
        )
        assertEquals("Mo–Fr ganztägig", fullDay)

        val overnight = PlanFormatting.formatActivePeriod(
            resources,
            ActivePeriod(setOf(DayOfWeek.FRIDAY), 22 * 60, 7 * 60),
        )
        assertEquals("Fr 22:00–07:00 (über Mitternacht)", overnight)
    }

    @Test
    fun `Englische Lokalisierung liefert englische Zusammenfassung`() {
        val config = android.content.res.Configuration(resources.configuration).apply {
            setLocale(java.util.Locale.ENGLISH)
        }
        val enRes = ApplicationProvider.getApplicationContext<Context>()
            .createConfigurationContext(config).resources
        val summary = PlanFormatting.formatPlanSummary(
            resources = enRes,
            appLabels = listOf("Instagram", "TikTok"),
            windowMode = WindowMode.FIXED,
            windowLengthSeconds = 3600,
            quotaSeconds = 300,
            activePeriods = emptyList(),
        )
        assertTrue(summary.contains("always active"))
        assertTrue(summary.contains("per clock hour"))
    }
}
