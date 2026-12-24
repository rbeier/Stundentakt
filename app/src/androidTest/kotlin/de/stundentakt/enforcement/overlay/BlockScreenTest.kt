package de.stundentakt.enforcement.overlay

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.isFocusable
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.domain.Clock
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId

/** Oberflächenschicht (ADR-0013): Inhalt des Overlays, ohne Fenster. */
@RunWith(AndroidJUnit4::class)
class BlockScreenTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun fixedTimeVariantShowsPlanNameTimeAndHomeButton() {
        var homeClicks = 0
        rule.setContent {
            OverlayTheme { BlockScreen("Abends", AvailabilityText.Today("18:05")) { homeClicks++ } }
        }
        rule.onNodeWithTag(OverlayTags.PLAN_NAME).assertTextEquals("Plan: Abends")
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals("Wieder verfügbar um", "18:05")
        rule.onNodeWithTag(OverlayTags.GO_HOME).assertIsDisplayed().assertTextEquals("Zum Startbildschirm")
        rule.onNodeWithTag(OverlayTags.GO_HOME).performClick()
        assertEquals(1, homeClicks)
    }

    @Test
    fun remainingDurationVariantShowsMinutes() {
        rule.setContent { OverlayTheme { BlockScreen("Tag", AvailabilityText.InMinutes(12)) {} } }
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals("Wieder verfügbar in", "12 Minuten")
    }

    @Test
    fun otherTextVariants() {
        val text = mutableStateOf<AvailabilityText>(AvailabilityText.InMinutes(1))
        rule.setContent { OverlayTheme { BlockScreen("P", text.value) {} } }
        fun check(variant: AvailabilityText, vararg expected: String) {
            text.value = variant
            rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals(*expected)
        }
        check(AvailabilityText.InMinutes(1), "Wieder verfügbar in", "1 Minute")
        check(AvailabilityText.InLessThanMinute, "Wieder verfügbar in", "weniger als einer Minute")
        check(AvailabilityText.InHours(2), "Wieder verfügbar in", "2 Stunden")
        check(AvailabilityText.InHoursMinutes(1, 5), "Wieder verfügbar in", "1 Std. 5 Min.")
        check(AvailabilityText.Tomorrow("00:00"), "Wieder verfügbar morgen um", "00:00")
        check(AvailabilityText.OnDate("25.12.", "06:30"), "Wieder verfügbar am 25.12. um", "06:30")
        check(AvailabilityText.Unknown, "Dieser Plan lässt gerade keine Nutzung zu.")
    }

    @Test
    fun containsNoControlThatCouldChangeAPlan() {
        // ENF-13, UI-52: genau eine bedienbare Fläche (Startbildschirm), keine Eingabefelder, Schalter.
        rule.setContent { OverlayTheme { BlockScreen("Abends", AvailabilityText.Today("18:05")) {} } }
        rule.onAllNodes(hasClickAction()).assertCountEquals(1)
        rule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        rule.onAllNodes(isToggleable()).assertCountEquals(0)
        rule.onAllNodesWithTag(OverlayTags.GO_HOME).assertCountEquals(1)
    }

    @Test
    fun longPlanNameAndLargeFontStayReachable() {
        rule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                    androidx.compose.ui.platform.LocalDensity.current.density, fontScale = 2f,
                ),
            ) { OverlayTheme { BlockScreen("Sehr langer Planname ".repeat(8), AvailabilityText.Today("18:05")) {} } }
        }
        rule.onNodeWithTag(OverlayTags.GO_HOME).performClick() // scrollbar erreichbar genug zum Klicken
    }

    @Test
    fun liveRemainingTimeCountsDownWithTheClock() {
        val clock = object : Clock {
            var mono = 1_000_000L
            override fun wallClockMillis() = 0L
            override fun monotonicMillis() = mono
            override fun zone(): ZoneId = ZoneId.of("UTC")
            override fun bootId() = "b"
        }
        val content = mutableStateOf<BlockContent?>(
            BlockContent("Tag", Availability.SlidingAt(clock.mono + 5 * 60_000L)),
        )
        rule.setContent { OverlayTheme { LiveBlockScreen(content, clock) {} } }
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals("Wieder verfügbar in", "5 Minuten")
        clock.mono += 2 * 60_000L
        rule.mainClock.advanceTimeBy(1_100)
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals("Wieder verfügbar in", "3 Minuten")
        clock.mono += 3 * 60_000L - 30_000
        rule.mainClock.advanceTimeBy(1_100)
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals("Wieder verfügbar in", "weniger als einer Minute")
    }

    @Test
    fun warningBannerTextsAndNoControls() {
        val seconds = mutableStateOf(60)
        rule.setContent { OverlayTheme { WarningBanner(seconds.value) } }
        rule.onNodeWithTag(OverlayTags.BANNER).assertTextEquals("Noch 1 Minute Zeit")
        seconds.value = 45
        rule.onNodeWithTag(OverlayTags.BANNER).assertTextEquals("Noch 45 Sekunden Zeit")
        rule.onAllNodes(hasClickAction()).assertCountEquals(0)
        rule.onAllNodes(isFocusable()).assertCountEquals(0)
    }
}
