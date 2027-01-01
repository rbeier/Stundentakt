package de.stundentakt.enforcement.overlay

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.domain.Clock
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "de-w411dp-h915dp")
class BlockScreenRobolectricTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `Sperrbildschirm zeigt Absender, Plan und zweizeilige Verfuegbarkeit`() {
        var homeClicks = 0
        rule.setContent {
            OverlayTheme {
                BlockScreen(
                    planName = "Social Media",
                    availability = AvailabilityText.InMinutes(15),
                    onGoHome = { homeClicks++ },
                )
            }
        }

        rule.onNodeWithTag(OverlayTags.APP_LOGO).assertIsDisplayed()
        rule.onNodeWithTag(OverlayTags.APP_NAME).assertIsDisplayed()
            .assertTextEquals(rule.activity.getString(de.stundentakt.R.string.app_name))
        rule.onNodeWithTag(OverlayTags.PLAN_NAME).assertIsDisplayed().assertTextEquals("Plan: Social Media")
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals("Wieder verfügbar in", "15 Minuten")
        rule.onNodeWithTag(OverlayTags.AVAILABILITY_VALUE, useUnmergedTree = true)
            .assertIsDisplayed().assertTextEquals("15 Minuten")
        rule.onNodeWithTag(OverlayTags.GO_HOME).assertIsDisplayed().assertTextEquals("Zum Startbildschirm")

        // ENF-13, UI-52: exakt eine klickbare Fläche, keine Eingabefelder oder Schalter
        rule.onAllNodes(hasClickAction()).assertCountEquals(1)
        rule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        rule.onAllNodes(isToggleable()).assertCountEquals(0)
        rule.onAllNodesWithTag(OverlayTags.GO_HOME).assertCountEquals(1)

        rule.onNodeWithTag(OverlayTags.GO_HOME).performClick()
        assertEquals(1, homeClicks)
    }

    @Test
    @Config(qualifiers = "en-w411dp-h915dp")
    fun `englische Verfuegbarkeit verwendet Singular und Plural`() {
        val text = androidx.compose.runtime.mutableStateOf<AvailabilityText>(AvailabilityText.InMinutes(1))
        rule.setContent { OverlayTheme { BlockScreen("Social", text.value) {} } }
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals("Available again in", "1 minute")
        text.value = AvailabilityText.InMinutes(12)
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals("Available again in", "12 minutes")
        text.value = AvailabilityText.InHours(1)
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals("Available again in", "1 hour")
        text.value = AvailabilityText.InLessThanMinute
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals("Available again in", "less than a minute")
        text.value = AvailabilityText.Unknown
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals("This plan does not allow usage right now.")
    }

    @Test
    fun `gleitende Restdauer wird weiterhin aktualisiert`() {
        val clock = object : Clock {
            var mono = 1_000_000L
            override fun wallClockMillis() = 0L
            override fun monotonicMillis() = mono
            override fun zone() = ZoneId.of("UTC")
            override fun bootId() = "test"
        }
        val content = androidx.compose.runtime.mutableStateOf<BlockContent?>(
            BlockContent("Plan", Availability.SlidingAt(clock.mono + 5 * 60_000L)),
        )
        rule.setContent { OverlayTheme { LiveBlockScreen(content, clock) {} } }
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals("Wieder verfügbar in", "5 Minuten")
        clock.mono += 2 * 60_000L
        rule.mainClock.advanceTimeBy(1_100)
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals("Wieder verfügbar in", "3 Minuten")
    }

    @Test
    fun `feste Restdauer wird ebenfalls live aktualisiert`() {
        val clock = object : Clock {
            var wall = 1_766_400_000_000L
            override fun wallClockMillis() = wall
            override fun monotonicMillis() = 0L
            override fun zone() = ZoneId.of("UTC")
            override fun bootId() = "test"
        }
        val content = androidx.compose.runtime.mutableStateOf<BlockContent?>(
            BlockContent("Plan", Availability.FixedAt(clock.wall + 5 * 60_000L)),
        )
        rule.setContent { OverlayTheme { LiveBlockScreen(content, clock) {} } }
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals("Wieder verfügbar in", "5 Minuten")
        clock.wall += 2 * 60_000L
        rule.mainClock.advanceTimeBy(1_100)
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals("Wieder verfügbar in", "3 Minuten")
    }

    @Test
    @Config(qualifiers = "de-w411dp-h915dp-night")
    fun `Dunkelmodus zeigt alternative Zeitangaben als eine semantische Einheit`() {
        val text = androidx.compose.runtime.mutableStateOf<AvailabilityText>(AvailabilityText.InMinutes(1))
        rule.setContent { OverlayTheme { BlockScreen("Abends", text.value) {} } }
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals("Wieder verfügbar in", "1 Minute")
        text.value = AvailabilityText.InHours(1)
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals("Wieder verfügbar in", "1 Stunde")
        text.value = AvailabilityText.InHoursMinutes(1, 5)
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals("Wieder verfügbar in", "1 Std. 5 Min.")
        text.value = AvailabilityText.InLessThanMinute
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals("Wieder verfügbar in", "weniger als einer Minute")
        text.value = AvailabilityText.Unknown
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertTextEquals("Dieser Plan lässt gerade keine Nutzung zu.")
    }

    @Test
    @Config(qualifiers = "de-w320dp-h640dp")
    fun `Sperrbildschirm bleibt bei 200 Prozent Schriftgroesse bedienbar`() {
        var homeClicks = 0
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2.0f)) {
                OverlayTheme {
                    BlockScreen(
                        planName = "Sehr langer Planname ".repeat(6),
                        availability = AvailabilityText.InMinutes(15),
                        onGoHome = { homeClicks++ },
                    )
                }
            }
        }

        rule.onNodeWithTag(OverlayTags.PLAN_NAME).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(OverlayTags.GO_HOME).performScrollTo().performClick()
        assertEquals(1, homeClicks)
    }

    @Test
    @Config(qualifiers = "de-w640dp-h320dp-land")
    fun `Querformat mit grosser Schrift bleibt scrollbar und bedienbar`() {
        var homeClicks = 0
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2f)) {
                OverlayTheme {
                    BlockScreen("Sehr langer Planname ".repeat(5), AvailabilityText.InLessThanMinute) {
                        homeClicks++
                    }
                }
            }
        }
        rule.onNodeWithTag(OverlayTags.PLAN_NAME).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(OverlayTags.GO_HOME).performScrollTo().performClick()
        assertEquals(1, homeClicks)
    }

    @Test
    fun `Vorwarnbanner zeigt Text ohne interaktive Elemente`() {
        rule.setContent {
            OverlayTheme {
                WarningBanner(secondsLeft = 60)
            }
        }

        rule.onNodeWithTag(OverlayTags.BANNER).assertIsDisplayed().assertTextEquals("Noch 1 Minute Zeit")
        rule.onAllNodes(hasClickAction()).assertCountEquals(0)
        rule.onAllNodes(isFocusable()).assertCountEquals(0)
    }
}
