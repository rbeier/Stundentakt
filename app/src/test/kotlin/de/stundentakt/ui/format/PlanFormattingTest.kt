package de.stundentakt.ui.format

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.domain.ActivePeriod
import de.stundentakt.domain.PlanValidator
import de.stundentakt.domain.WindowMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.util.Locale

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "de")
class PlanFormattingTest {
    private val resources get() = ApplicationProvider.getApplicationContext<Context>().resources

    private fun englishResources() = ApplicationProvider.getApplicationContext<Context>()
        .createConfigurationContext(
            Configuration(resources.configuration).apply { setLocale(Locale.ENGLISH) },
        ).resources

    @Test
    fun `Zusammenfassung formuliert immer, feste Stunde, gleitend, gesperrt und Mitternacht`() {
        val alwaysParts = PlanFormatting.formatPlanSummaryParts(
            resources = resources,
            appLabels = listOf("Instagram", "TikTok"),
            windowMode = WindowMode.FIXED,
            windowLengthSeconds = 3600,
            quotaSeconds = 300,
            activePeriods = emptyList(),
        )
        assertEquals("Instagram und TikTok: zusammen ", alwaysParts.prefix)
        assertEquals("5 Minuten je voller Stunde", alwaysParts.highlightedRule)
        assertEquals(". Der Plan gilt immer.", alwaysParts.suffix)
        assertEquals(
            "Instagram und TikTok: zusammen 5 Minuten je voller Stunde. Der Plan gilt immer.",
            alwaysParts.fullText,
        )

        val blockedOvernight = PlanFormatting.formatPlanSummary(
            resources = resources,
            appLabels = listOf("Instagram"),
            windowMode = WindowMode.FIXED,
            windowLengthSeconds = 3600,
            quotaSeconds = 0,
            activePeriods = listOf(ActivePeriod(ActivePeriodPreset.ALL_DAYS, 22 * 60, 7 * 60)),
        )
        assertEquals("Instagram: gesperrt. Täglich 22:00–07:00 (über Mitternacht).", blockedOvernight)

        val sliding = PlanFormatting.formatPlanSummary(
            resources = resources,
            appLabels = listOf("Instagram", "TikTok", "YouTube", "Reddit"),
            windowMode = WindowMode.SLIDING,
            windowLengthSeconds = 2 * 3600,
            quotaSeconds = 60,
            activePeriods = listOf(ActivePeriod(ActivePeriodPreset.WEEKDAYS_SET, 8 * 60, 22 * 60)),
        )
        assertEquals(
            "Instagram, TikTok und 2 weitere: zusammen 1 Minute in den letzten 2 Stunden. Mo–Fr 08:00–22:00.",
            sliding,
        )
    }

    @Test
    fun `Zusammenfassung unterscheidet einzelne App, mehrere Zeitraeume und weitere Fensterlaengen`() {
        val singleAppSlidingHour = PlanFormatting.formatPlanSummaryParts(
            resources = resources,
            appLabels = listOf("Instagram"),
            windowMode = WindowMode.SLIDING,
            windowLengthSeconds = 3600,
            quotaSeconds = 900,
            activePeriods = listOf(
                ActivePeriod(ActivePeriodPreset.WEEKDAYS_SET, 7 * 60, 20 * 60),
                ActivePeriod(ActivePeriodPreset.WEEKEND_SET, 0, 0),
            ),
        )
        assertEquals("Instagram: ", singleAppSlidingHour.prefix)
        assertEquals("15 Minuten in der letzten Stunde", singleAppSlidingHour.highlightedRule)
        assertEquals(". Mo–Fr 07:00–20:00 · Sa–So ganztägig.", singleAppSlidingHour.suffix)

        val dailyFixed = PlanFormatting.formatPlanSummary(
            resources = resources,
            appLabels = listOf("YouTube"),
            windowMode = WindowMode.FIXED,
            windowLengthSeconds = 24 * 3600,
            quotaSeconds = 1800,
            activePeriods = emptyList(),
        )
        assertEquals("YouTube: 30 Minuten pro Tag. Der Plan gilt immer.", dailyFixed)
    }

    @Test
    fun `Fenstermodus-Hinweise passen zu Modus und Laenge auf Deutsch und Englisch`() {
        val enRes = englishResources()

        assertEquals(
            "Das Limit wird jede Viertelstunde zurückgesetzt.",
            PlanFormatting.formatWindowModeHint(resources, WindowMode.FIXED, 15 * 60),
        )
        assertEquals(
            "Das Limit wird jede halbe Stunde zurückgesetzt.",
            PlanFormatting.formatWindowModeHint(resources, WindowMode.FIXED, 30 * 60),
        )
        assertEquals(
            "Das Limit wird zur vollen Stunde zurückgesetzt.",
            PlanFormatting.formatWindowModeHint(resources, WindowMode.FIXED, 3600),
        )
        assertEquals(
            "Das Limit wird alle 2 Stunden ab Mitternacht zurückgesetzt.",
            PlanFormatting.formatWindowModeHint(resources, WindowMode.FIXED, 2 * 3600),
        )
        assertEquals(
            "Das Limit wird um Mitternacht zurückgesetzt.",
            PlanFormatting.formatWindowModeHint(resources, WindowMode.FIXED, 24 * 3600),
        )
        assertEquals(
            "Es zählt immer die Nutzung der letzten Stunde.",
            PlanFormatting.formatWindowModeHint(resources, WindowMode.SLIDING, 3600),
        )
        assertEquals(
            "Es zählt immer die Nutzung der letzten 30 Minuten.",
            PlanFormatting.formatWindowModeHint(resources, WindowMode.SLIDING, 30 * 60),
        )
        assertEquals(
            "Es zählt immer die Nutzung der letzten 24 Stunden.",
            PlanFormatting.formatWindowModeHint(resources, WindowMode.SLIDING, 24 * 3600),
        )

        assertEquals(
            "The limit resets on the hour.",
            PlanFormatting.formatWindowModeHint(enRes, WindowMode.FIXED, 3600),
        )
        assertEquals(
            "The limit resets every 3 hours from midnight.",
            PlanFormatting.formatWindowModeHint(enRes, WindowMode.FIXED, 3 * 3600),
        )
        assertEquals(
            "Always counts usage from the last hour.",
            PlanFormatting.formatWindowModeHint(enRes, WindowMode.SLIDING, 3600),
        )
        assertEquals(
            "Always counts usage from the last 15 minutes.",
            PlanFormatting.formatWindowModeHint(enRes, WindowMode.SLIDING, 15 * 60),
        )

        // Kein abstraktes "N" bei keiner Kombination.
        for (res in listOf(resources, enRes)) {
            for (mode in WindowMode.entries) {
                for (seconds in PlanValidator.ALLOWED_WINDOW_LENGTHS_SECONDS) {
                    val hint = PlanFormatting.formatWindowModeHint(res, mode, seconds)
                    assertTrue(hint.isNotBlank())
                    assertFalse("Hinweis darf keine Variable N enthalten: $hint", hint.contains(" N "))
                }
            }
        }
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
        val enRes = englishResources()
        val parts = PlanFormatting.formatPlanSummaryParts(
            resources = enRes,
            appLabels = listOf("Instagram", "TikTok"),
            windowMode = WindowMode.FIXED,
            windowLengthSeconds = 3600,
            quotaSeconds = 300,
            activePeriods = emptyList(),
        )
        assertEquals("Instagram and TikTok: together ", parts.prefix)
        assertEquals("5 minutes per clock hour", parts.highlightedRule)
        assertEquals(". The plan is always active.", parts.suffix)
        assertTrue(parts.fullText.contains("always active"))
        assertTrue(parts.fullText.contains("per clock hour"))

        val slidingEn = PlanFormatting.formatPlanSummary(
            resources = enRes,
            appLabels = listOf("Instagram"),
            windowMode = WindowMode.SLIDING,
            windowLengthSeconds = 3600,
            quotaSeconds = 60,
            activePeriods = listOf(ActivePeriod(ActivePeriodPreset.ALL_DAYS, 22 * 60, 7 * 60)),
        )
        assertEquals("Instagram: 1 minute in the last hour. Daily 22:00–07:00 (overnight).", slidingEn)
    }
}
