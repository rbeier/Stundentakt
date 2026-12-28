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
import androidx.test.platform.app.InstrumentationRegistry
import de.stundentakt.R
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

    private val resources get() = InstrumentationRegistry.getInstrumentation().targetContext.resources
    private fun str(id: Int, vararg args: Any): String = resources.getString(id, *args)
    private fun plur(id: Int, quantity: Int): String = resources.getQuantityString(id, quantity, quantity)

    @Test
    fun showsPlanNameRemainingDurationAndHomeButton() {
        var homeClicks = 0
        rule.setContent {
            OverlayTheme { BlockScreen("Abends", AvailabilityText.InMinutes(15)) { homeClicks++ } }
        }
        rule.onNodeWithTag(OverlayTags.PLAN_NAME).assertTextEquals(str(R.string.overlay_plan_name, "Abends"))
        rule.onNodeWithTag(OverlayTags.AVAILABILITY)
            .assertTextEquals(str(R.string.overlay_available_in), plur(R.plurals.overlay_minutes, 15))
        rule.onNodeWithTag(OverlayTags.GO_HOME).assertIsDisplayed().assertTextEquals(str(R.string.overlay_go_home))
        rule.onNodeWithTag(OverlayTags.GO_HOME).performClick()
        assertEquals(1, homeClicks)
    }

    @Test
    fun remainingDurationVariantShowsMinutes() {
        rule.setContent { OverlayTheme { BlockScreen("Tag", AvailabilityText.InMinutes(12)) {} } }
        rule.onNodeWithTag(OverlayTags.AVAILABILITY)
            .assertTextEquals(str(R.string.overlay_available_in), plur(R.plurals.overlay_minutes, 12))
    }

    @Test
    fun otherTextVariants() {
        val text = mutableStateOf<AvailabilityText>(AvailabilityText.InMinutes(1))
        rule.setContent { OverlayTheme { BlockScreen("P", text.value) {} } }
        fun check(variant: AvailabilityText, vararg expected: String) {
            text.value = variant
            rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals(*expected)
        }
        val availableIn = str(R.string.overlay_available_in)
        check(AvailabilityText.InMinutes(1), availableIn, plur(R.plurals.overlay_minutes, 1))
        check(AvailabilityText.InLessThanMinute, availableIn, str(R.string.overlay_less_than_minute))
        check(AvailabilityText.InHours(2), availableIn, plur(R.plurals.overlay_hours, 2))
        check(AvailabilityText.InHoursMinutes(1, 5), availableIn, str(R.string.overlay_hours_minutes, 1, 5))
        check(AvailabilityText.Unknown, str(R.string.overlay_available_unknown))
    }

    @Test
    fun containsNoControlThatCouldChangeAPlan() {
        // ENF-13, UI-52: genau eine bedienbare Fläche (Startbildschirm), keine Eingabefelder, Schalter.
        rule.setContent { OverlayTheme { BlockScreen("Abends", AvailabilityText.InMinutes(15)) {} } }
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
            ) { OverlayTheme { BlockScreen("Sehr langer Planname ".repeat(8), AvailabilityText.InMinutes(15)) {} } }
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
        val availableIn = str(R.string.overlay_available_in)
        rule.setContent { OverlayTheme { LiveBlockScreen(content, clock) {} } }
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals(availableIn, plur(R.plurals.overlay_minutes, 5))
        clock.mono += 2 * 60_000L
        rule.mainClock.advanceTimeBy(1_100)
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals(availableIn, plur(R.plurals.overlay_minutes, 3))
        clock.mono += 3 * 60_000L - 30_000
        rule.mainClock.advanceTimeBy(1_100)
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals(availableIn, str(R.string.overlay_less_than_minute))
    }

    @Test
    fun warningBannerTextsAndNoControls() {
        val seconds = mutableStateOf(60)
        rule.setContent { OverlayTheme { WarningBanner(seconds.value) } }
        rule.onNodeWithTag(OverlayTags.BANNER).assertTextEquals(plur(R.plurals.overlay_warning_minutes, 1))
        seconds.value = 45
        rule.onNodeWithTag(OverlayTags.BANNER).assertTextEquals(plur(R.plurals.overlay_warning_seconds, 45))
        rule.onAllNodes(hasClickAction()).assertCountEquals(0)
        rule.onAllNodes(isFocusable()).assertCountEquals(0)
    }
}
